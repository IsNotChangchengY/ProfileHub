package org.profilehub.client.gui;

import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.profilehub.client.ProfileHubClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;

public final class ProfileMenu extends ProfileScreen {
    private static final Logger LOGGER = LoggerFactory.getLogger(ProfileMenu.class);
    private static final int TOP = 54;
    private static final int GAP = 4;

    private final boolean legacy;
    private EditBox nameField;
    private int page;
    private int pages;
    private String savedName;
    private boolean empty;
    private String message = "";
    private boolean failed;

    public ProfileMenu(Screen titleScreen) {
        this(titleScreen, false);
    }

    private ProfileMenu(Screen parent, boolean legacy) {
        super(parent, legacy ? "旧版全量加载" : "ProfileHub");
        this.legacy = legacy;
    }

    @Override
    protected void init() {
        if (!legacy) {
            addSaveControls();
            addImportControls();
            if ("1.21.5".equals(SharedConstants.getCurrentVersion().getName())) {
                button("旧版加载…", width - 94, 3, 82, () -> minecraft.setScreen(new ProfileMenu(this, true)))
                        .setTooltip(Tooltip.create(Component.literal("独立的全量加载入口，不使用智能导入的选择。")));
            }
        }
        button("← 返回", 12, height - 30, 64, this::onClose);
        addProfiles();
    }

    private void addImportControls() {
        button("上次结果…", 12, 3, 82, () -> showLastImport(false));
        var undo = button("撤销上次导入…", width / 2 - 50, height - 30, 100, () -> showLastImport(true));
        undo.active = ProfileHubClient.profiles().lastImport(ClientCapabilities.capture(minecraft)).plan() != null;
        undo.setTooltip(Tooltip.create(Component.literal(undo.active ? "核对本实例的恢复备份。"
                : "暂无可用的恢复备份，请查看「上次结果」。")));
    }

    private void showLastImport(boolean undo) {
        var last = ProfileHubClient.profiles().lastImport(ClientCapabilities.capture(minecraft));
        if (undo && last.plan() != null) {
            minecraft.setScreen(new RestoreConfirmScreen(this, last, false));
        } else {
            minecraft.setScreen(new PreviewTextScreen(this, "本实例的上次导入结果", last.summary()));
        }
    }

    private void addSaveControls() {
        var hint = Component.literal("配置名称");
        nameField = new EditBox(font, 12, 26, width - 142, 20, nameField, hint);
        nameField.setHint(hint);
        addRenderableWidget(nameField);
        var save = button("保存当前配置", width - 124, 26, 112, this::save);
        save.active = !nameField.getValue().isBlank();
        nameField.setResponder(value -> save.active = !value.isBlank());
    }

    private void addProfiles() {
        List<String> names;
        try {
            names = ProfileHubClient.profiles().listNames();
        } catch (IOException e) {
            LOGGER.error("Failed to list profiles", e);
            message = "无法读取配置目录";
            failed = true;
            names = List.of();
        }
        empty = names.isEmpty();
        int columns = Math.max(1, (width - 32) / 92);
        int rows = Math.max(1, (height - TOP - 62) / 24);
        int pageSize = columns * rows;
        pages = Math.max(1, Math.ceilDiv(names.size(), pageSize));
        if (savedName != null) {
            page = Math.max(0, names.indexOf(savedName)) / pageSize;
            savedName = null;
        }
        page = Math.min(page, pages - 1);
        int cellWidth = (width - 32) / columns;
        int first = page * pageSize;
        for (int index = first; index < Math.min(first + pageSize, names.size()); index++) {
            String name = names.get(index);
            int x = 18 + (index - first) % columns * cellWidth;
            int y = TOP + 6 + (index - first) / columns * 24;
            String label = fit(name, cellWidth - GAP - 10);
            var open = button(label, x, y, cellWidth - GAP, () -> open(name));
            if (!label.equals(name)) {
                open.setTooltip(Tooltip.create(Component.literal(name)));
            }
        }
        if (pages > 1) {
            button("←", width - 100, height - 30, 20, () -> changePage(-1)).active = page > 0;
            button("→", width - 32, height - 30, 20, () -> changePage(1)).active = page + 1 < pages;
        }
    }

    private void open(String name) {
        message = "";
        failed = false;
        var pending = ProfileHubClient.profiles().pendingImport();
        if (pending.isPresent()) {
            minecraft.setScreen(new PreviewTextScreen(this, "请检查上次导入", pending.get()));
            return;
        }
        minecraft.setScreen(legacy ? new SubMenu(this, name) : new ImportPreviewScreen(this, name));
    }

    private void changePage(int delta) {
        page += delta;
        rebuildWidgets();
    }

    private void save() {
        String name = nameField.getValue().strip();
        try {
            ProfileHubClient.profiles().save(name);
            savedName = name;
            message = "已保存「" + name + "」";
            failed = false;
            nameField.setValue("");
            rebuildWidgets();
        } catch (IOException e) {
            LOGGER.error("Failed to save profile", e);
            message = "保存失败，请检查名称和文件";
            failed = true;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, title, width / 2, 9, 0xFFFFFFFF);
        if (legacy) {
            graphics.drawCenteredString(font, "请选择要全量加载的配置。此处不使用预览勾选。", width / 2, 32, 0xFFFFCC88);
        }
        graphics.renderOutline(12, TOP, width - 24, height - TOP - 54, 0xFFAAAAAA);
        if (empty && !failed) {
            graphics.drawCenteredString(font, legacy ? "还没有可加载的配置。" : "还没有配置，输入名称即可保存。",
                    width / 2, height / 2, 0xFFDDDDDD);
        }
        if (pages > 1) {
            graphics.drawCenteredString(font, (page + 1) + "/" + pages, width - 56, height - 24, 0xFFFFFFFF);
        }
        graphics.drawCenteredString(font, fit(message, width - 24), width / 2, height - 47,
                failed ? 0xFFFF7777 : 0xFF99FF99);
    }
}
