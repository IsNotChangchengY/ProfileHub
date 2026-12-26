package org.profilehub.client.gui;

import com.google.gson.JsonObject;
import net.minecraft.client.gui.GuiGraphics;
import org.profilehub.client.ProfileHubClient;
import org.profilehub.parser.OptionsParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class SubMenu extends ProfileScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger(SubMenu.class);
    private static final int TOP = 32;
    private static final int BOTTOM = 56;

    private record Line(String text, boolean heading) {}

    private final String name;
    private final List<Line> lines = new ArrayList<>();
    private int offset;
    private String error = "";
    private String sourceHash;

    SubMenu(ProfileMenu menu, String name) {
        super(menu, "配置详情");
        this.name = name;
    }

    @Override
    protected void init() {
        sourceHash = null;
        lines.clear();
        error = "";
        var load = button("全量加载", width / 2 - 139, height - 32, 90,
                () -> minecraft.setScreen(new RestartConfirmScreen(this)));
        var delete = button("删除配置", width / 2 - 45, height - 32, 90,
                () -> minecraft.setScreen(new DeleteConfirmScreen(this, name, sourceHash)));
        button("返回", width / 2 + 49, height - 32, 90, this::onClose);
        try {
            sourceHash = ProfileHubClient.profiles().sourceHash(name);
            var profile = ProfileHubClient.profiles().load(name);
            addCategory("视频设置", profile.video);
            addCategory("音频设置", profile.audio);
            addCategory("语言", profile.language);
            addCategory("辅助功能", profile.accessibility);
            addCategory("Sodium", profile.sodium);
            addCategory("Sodium Extra", profile.sodiumExtra);
            addCategory("Mod Menu", profile.modmenu);
        } catch (IOException e) {
            LOGGER.error("Failed to read profile: {}", name, e);
            error = "无法读取配置，请检查 JSON 文件。";
        }
        delete.active = sourceHash != null;
        load.active = !lines.isEmpty();
        offset = Math.min(offset, maxOffset());
    }

    private void addCategory(String label, JsonObject entries) {
        addCategory(label, entries.asMap());
    }

    private void addCategory(String label, Map<String, ?> entries) {
        if (entries.isEmpty()) {
            return;
        }
        lines.add(new Line(label, true));
        entries.forEach((key, value) -> lines.add(new Line(key + ": " + value, false)));
    }

    // 确认后才写入，并立即退出，避免原版选项菜单用旧的内存值覆盖导入结果。
    void applyAndExit() {
        var profiles = ProfileHubClient.profiles();
        try {
            profiles.apply(profiles.load(name));
        } catch (IOException e) {
            LOGGER.error("Failed to apply profile: {}", name, e);
            minecraft.setScreen(this);
            error = "加载失败，请检查配置文件和写入权限。";
            return;
        }
        minecraft.stop();
    }

    private int visibleLines() {
        return Math.max(1, (height - TOP - BOTTOM - 12) / (font.lineHeight + 3));
    }

    private int maxOffset() {
        return Math.max(0, lines.size() - visibleLines());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (maxOffset() == 0 || vertical == 0) {
            return false;
        }
        offset = Math.clamp(offset - (int) Math.signum(vertical), 0, maxOffset());
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, fit("旧版全量加载 · " + name, width - 24), width / 2, 12, 0xFFFFFFFF);
        graphics.fill(12, TOP, width - 12, height - BOTTOM, 0x78000000);
        graphics.renderOutline(12, TOP, width - 24, height - TOP - BOTTOM, 0xFFAAAAAA);
        if (lines.isEmpty() && error.isEmpty()) {
            graphics.drawCenteredString(font, "配置中没有可显示的设置。", width / 2, height / 2, 0xFFDDDDDD);
        }
        int end = Math.min(offset + visibleLines(), lines.size());
        for (int i = offset; i < end; i++) {
            Line line = lines.get(i);
            int x = line.heading() ? 20 : 28;
            int y = TOP + 7 + (i - offset) * (font.lineHeight + 3);
            graphics.drawString(font, fit(line.text(), width - x - 20), x, y,
                    line.heading() ? 0xFFFFCC66 : 0xFFFFFFFF);
        }
        if (!error.isEmpty()) {
            graphics.drawCenteredString(font, error, width / 2, height - 49, 0xFFFF7777);
        } else if (maxOffset() > 0) {
            graphics.drawCenteredString(font, "滚轮浏览  " + (offset + 1) + "–" + end + " / " + lines.size(),
                    width / 2, height - 49, 0xFFDDDDDD);
        }
    }
}
