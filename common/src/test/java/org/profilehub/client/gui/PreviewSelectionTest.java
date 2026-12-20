package org.profilehub.client.gui;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.profilehub.file.ProfileFiles;
import org.profilehub.importer.Comparison;
import org.profilehub.importer.DiffStatus;
import org.profilehub.importer.ImportEnvironment;
import org.profilehub.importer.OptionDiff;
import org.profilehub.importer.SkipReason;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PreviewSelectionTest {
    @TempDir Path temp;

    private static final ImportEnvironment ENVIRONMENT = new ImportEnvironment(
            "1.21.5", "fabric", Set.of(), 32, 16, Map.of("lang", Set.of("en_us", "zh_cn")));

    private PreviewSelection preview(String json, String options) throws IOException {
        Files.writeString(temp.resolve("preview.json"), json);
        Files.writeString(temp.resolve("options.txt"), options);
        Comparison comparison = new ProfileFiles(temp, temp).compare("preview", ENVIRONMENT);
        assertNull(comparison.error());
        return new PreviewSelection(comparison);
    }

    private static List<String> selectedKeys(PreviewSelection state) {
        return state.selectedItems().stream().map(diff -> diff.path().getFirst()).toList();
    }

    @Test
    void minimalScenarioSelectsOnlyEligibleChangesAndNeverWrites() throws IOException {
        String json = """
                {"video":{"renderDistance":"24","enableVsync":"true"},"audio":{"soundCategory_music":"0.1"},
                 "language":{"lang":"zh_cn"},"accessibility":{"mouseSensitivity":"0.35"},
                 "modmenu":{"compact_list":true}}
                """;
        String options = "lang:en_us\r\nmouseSensitivity:0.5\nsoundCategory_music:1.0\rrenderDistance:8\n"
                + "key_key.jump:key.keyboard.j\nresourcePacks:[]\nlastServer:localhost:25565";
        var state = preview(json, options);
        var defaults = List.of("soundCategory_music", "lang", "mouseSensitivity");
        assertEquals(defaults, selectedKeys(state));
        assertEquals(new PreviewSelection.Counts(3, 4, 0, 2), state.counts());
        assertEquals(1, state.counts().kept());
        state.toggle(state.row(2)); // 缺键
        state.toggle(state.row(state.size() - 2)); // 无可选项的分类
        state.toggle(state.row(state.size() - 1)); // 未安装
        assertEquals(defaults, selectedKeys(state));
        assertFalse(state.counts("modmenu").all());
        state.selectAll();
        assertEquals(List.of("renderDistance", "soundCategory_music", "lang", "mouseSensitivity"), selectedKeys(state));
        String review = PreviewText.review(state.selectedItems());
        assertTrue(review.contains("8 → 24"));
        assertTrue(review.contains("100% → 10%"));
        assertFalse(review.contains("compact_list"));
        assertFalse(review.contains("垂直同步"));
        state.clear();
        assertEquals(0, state.counts().selected());
        assertEquals(4, state.counts().kept());
        assertTrue(state.selectedItems().isEmpty());
        state.recommend();
        assertEquals(defaults, selectedKeys(state));
        assertEquals(json, Files.readString(temp.resolve("preview.json")));
        assertEquals(options, Files.readString(temp.resolve("options.txt")));
        try (var paths = Files.list(temp)) {
            assertEquals(2, paths.count());
        }
    }

    @Test
    void categorySelectionCyclesThroughPartialAllAndNoneWithoutChangingOtherGroups() throws IOException {
        var state = preview("""
                {"audio":{"soundCategory_music":"0.25","directionalAudio":"true","showSubtitles":"true"},
                 "language":{"lang":"zh_cn"}}
                """, "soundCategory_music:1\ndirectionalAudio:false\nshowSubtitles:false\nlang:en_us");
        var audio = state.row(0);
        assertTrue(state.counts("audio").all());
        state.toggle(state.row(1));
        assertEquals(new PreviewSelection.Counts(1, 2, 0, 1), state.counts("audio"));
        state.toggle(audio);
        assertTrue(state.counts("audio").all());
        state.toggle(audio);
        assertEquals(List.of("lang"), selectedKeys(state));
        state.toggleFold("audio");
        state.toggle(audio);
        assertEquals(3, state.counts().selected());
        state.clear();
        state.toggleFold("audio");
        assertTrue(state.selectedItems().isEmpty());
    }

    @Test
    void filteringAndFoldingPreserveSelectionAndAnchorFocusByOccurrence() throws IOException {
        var state = preview("""
                {"video":{"fov":"0.50","gamma":"0.4","gamma":"0.6","renderDistance":"12"},
                 "language":{"lang":"zh_cn"}}
                """, "fov:0.5\ngamma:0.5\nrenderDistance:8\nlang:en_us");
        assertTrue(state.differencesOnly());
        assertEquals(new PreviewSelection.Counts(1, 2, 1, 2), state.counts());
        assertEquals(List.of("gamma"), state.diff(state.row(1)).path());
        assertEquals(List.of("gamma"), state.diff(state.row(2)).path());
        assertNotEquals(state.row(1), state.row(2));
        state.focus(3);
        var distance = state.row(3);
        state.toggle(distance);
        state.toggleFilter();
        assertEquals(distance, state.row(state.cursor()));
        assertEquals(DiffStatus.UNCHANGED, state.diff(state.row(1)).status());
        state.toggle(state.row(1));
        state.toggleFold("video");
        assertTrue(state.row(state.cursor()).heading());
        state.toggleFilter();
        state.toggleFold("video");
        assertEquals(List.of("renderDistance", "lang"), selectedKeys(state));
        state.recommend();
        assertEquals(List.of("lang"), selectedKeys(state));
    }

    @Test
    void focusStaysOnTheSameOccurrenceWhenAnEarlierGroupCollapses() throws IOException {
        var state = preview("""
                {"video":{"renderDistance":"24","enableVsync":"false"},
                 "language":{"lang":"zh_cn"},"modmenu":{"compact_list":true}}
                """, "renderDistance:8\nenableVsync:true\nlang:en_us");
        state.focus(100);
        var last = state.row(state.cursor());
        state.toggleFold("video");
        assertEquals(state.size() - 1, state.cursor());
        assertEquals(last, state.row(state.cursor()));
        state.toggleFold("video");
        assertEquals(last, state.row(state.cursor()));
        state.focus(-1);
        assertEquals(0, state.cursor());
        assertEquals(List.of("lang"), selectedKeys(state));
    }

    @Test
    void errorsSameAndUnsupportedOnlyNeverBecomeSelectable() throws IOException {
        for (var error : Comparison.FileError.values()) {
            var state = new PreviewSelection(Comparison.failed(error));
            assertFalse(PreviewText.error(error).isBlank());
            state.selectAll();
            assertEquals(0, state.size());
            assertTrue(state.selectedItems().isEmpty());
        }
        for (String json : List.of("{\"language\":{\"lang\":\"en_us\"}}", "{\"video\":{\"unknown\":1}}")) {
            var state = preview(json, "lang:en_us");
            assertEquals(2, state.size());
            assertFalse(state.differencesOnly());
            state.toggle(state.row(0));
            state.toggle(state.row(1));
            state.selectAll();
            assertEquals(0, state.counts().changed());
            assertTrue(state.selectedItems().isEmpty());
        }
    }

    @Test
    void fullDetailsKeepLongValuesTypesAndBothConflictingTargets() throws IOException {
        String large = "中文设备".repeat(500);
        var state = preview("{\"audio\":{\"soundDevice\":\"" + large + "\",\"soundCategory_music\":0.1}}",
                "soundDevice:\"A\"\nsoundDevice:\"B\"\nsoundCategory_music:1");
        OptionDiff device = state.diff(state.row(1));
        String details = PreviewText.details(device);
        assertTrue(details.contains(large));
        assertTrue(details.contains("soundDevice"));
        assertTrue(details.contains("A") && details.contains("B"));
        assertTrue(details.contains(PreviewText.reason(SkipReason.DUPLICATE_TARGET)));
        assertTrue(PreviewText.details(state.diff(state.row(2))).endsWith("0.1"));
        for (SkipReason reason : SkipReason.values()) {
            assertFalse(PreviewText.reason(reason).isBlank());
        }
    }

    @Test
    void misplacedAndUnknownKeysAreNeverShownAsTrustedVanillaSettings() throws IOException {
        var state = preview("""
                {"video":{"lang":"zh_cn"},"other":{"gamma":"0.6"}}
                """, "lang:en_us\ngamma:0.5");
        assertEquals(2, state.counts().skipped());
        for (int i = 0; i < state.size(); i++) {
            var row = state.row(i);
            if (!row.heading()) {
                var diff = state.diff(row);
                assertEquals(diff.path().getFirst(), PreviewText.name(diff));
                assertTrue(PreviewText.change(diff).contains(PreviewText.reason(diff.skipReason())));
            }
        }
    }

    @Test
    void volumePercentageDoesNotReplaceRawValuesInTheSnapshot() throws IOException {
        var state = preview("{\"audio\":{\"soundCategory_music\":\"0.100\"}}", "soundCategory_music:1.0");
        OptionDiff music = state.selectedItems().getFirst();
        assertEquals("音乐音量", PreviewText.name(music));
        assertEquals("100%", PreviewText.value(music, music.currentValue()));
        assertEquals("10%", PreviewText.value(music, music.profileValue()));
        assertTrue(PreviewText.details(music).contains("\"0.100\""));
    }
}
