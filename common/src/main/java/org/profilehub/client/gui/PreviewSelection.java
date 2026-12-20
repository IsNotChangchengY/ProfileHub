package org.profilehub.client.gui;

import org.profilehub.importer.Comparison;
import org.profilehub.importer.DiffStatus;
import org.profilehub.importer.OptionDiff;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 一份只读快照对应一份界面状态。显示位置会随折叠变化，来源序号不会。 */
final class PreviewSelection {
    record Row(String category, int index) {
        boolean heading() {
            return index < 0;
        }
    }

    record Counts(int selected, int changed, int same, int skipped) {
        int kept() {
            return changed - selected;
        }

        boolean all() {
            return changed > 0 && selected == changed;
        }
    }

    private final List<OptionDiff> differences;
    private final Map<String, List<Integer>> groups = new LinkedHashMap<>();
    private final Set<Integer> selected = new HashSet<>();
    private final Set<String> folded = new HashSet<>();
    private final List<Row> rows = new ArrayList<>();
    private final Map<String, Counts> groupCounts = new LinkedHashMap<>();
    private Counts totals;
    private boolean differencesOnly;
    private int cursor;

    PreviewSelection(Comparison comparison) {
        differences = comparison.differences();
        for (int i = 0; i < differences.size(); i++) {
            groups.computeIfAbsent(differences.get(i).category(), ignored -> new ArrayList<>()).add(i);
        }
        recommend();
        differencesOnly = comparison.hasChanges() && totals.same() > 0;
        rebuild();
    }

    OptionDiff diff(Row row) {
        return differences.get(row.index());
    }

    boolean selected(Row row) {
        return selected.contains(row.index());
    }

    List<OptionDiff> selectedItems() {
        return selected.stream().sorted().map(differences::get).toList();
    }

    Counts counts() {
        return totals;
    }

    Counts counts(String category) {
        return groupCounts.get(category);
    }

    // 只在更改选择时计数，绘制和筛选都不需要重新遍历整份配置。
    private void recount() {
        int changed = 0;
        int same = 0;
        for (var entry : groups.entrySet()) {
            Counts counts = count(entry.getValue());
            groupCounts.put(entry.getKey(), counts);
            changed += counts.changed();
            same += counts.same();
        }
        totals = new Counts(selected.size(), changed, same, differences.size() - changed - same);
    }

    private Counts count(List<Integer> group) {
        int chosen = 0;
        int changed = 0;
        int same = 0;
        for (int index : group) {
            if (selected.contains(index)) {
                chosen++;
            }
            DiffStatus status = differences.get(index).status();
            if (status == DiffStatus.CHANGED) {
                changed++;
            } else if (status == DiffStatus.UNCHANGED) {
                same++;
            }
        }
        return new Counts(chosen, changed, same, group.size() - changed - same);
    }

    void clear() {
        selected.clear();
        recount();
    }

    void recommend() {
        selected.clear();
        for (int i = 0; i < differences.size(); i++) {
            if (differences.get(i).defaultSelected()) {
                selected.add(i);
            }
        }
        recount();
    }

    void selectAll() {
        groups.values().forEach(this::selectChanged);
        recount();
    }

    private void selectChanged(List<Integer> indices) {
        for (int index : indices) {
            if (differences.get(index).status() == DiffStatus.CHANGED) {
                selected.add(index);
            }
        }
    }

    void toggle(Row row) {
        if (row.heading()) {
            var group = groups.get(row.category());
            if (counts(row.category()).all()) {
                group.forEach(selected::remove);
            } else {
                selectChanged(group);
            }
        } else if (diff(row).status() == DiffStatus.CHANGED && !selected.remove(row.index())) {
            selected.add(row.index());
        }
        recount();
    }

    boolean differencesOnly() {
        return differencesOnly;
    }

    void toggleFilter() {
        differencesOnly = !differencesOnly;
        rebuild();
    }

    boolean folded(String category) {
        return folded.contains(category);
    }

    void toggleFold(String category) {
        if (!folded.remove(category)) {
            folded.add(category);
        }
        rebuild();
    }

    private void rebuild() {
        Row focus = rows.isEmpty() ? null : rows.get(cursor);
        rows.clear();
        groups.forEach((category, indices) -> {
            rows.add(new Row(category, -1));
            if (!folded(category)) {
                for (int index : indices) {
                    if (!differencesOnly || differences.get(index).status() != DiffStatus.UNCHANGED) {
                        rows.add(new Row(category, index));
                    }
                }
            }
        });
        if (focus != null) {
            int position = rows.indexOf(focus);
            focus(position >= 0 ? position : rows.indexOf(new Row(focus.category(), -1)));
        }
    }

    int size() {
        return rows.size();
    }

    Row row(int position) {
        return rows.get(position);
    }

    int cursor() {
        return cursor;
    }

    void focus(int position) {
        cursor = Math.clamp(position, 0, Math.max(0, size() - 1));
    }
}
