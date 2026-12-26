package org.profilehub.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.profilehub.client.ProfileHubClient;
import org.profilehub.importer.Comparison;
import org.profilehub.importer.OptionDiff;

/** 预览和选择保持只读，确认页独立执行计划。旧版加载由配置列表单独进入，不接收这里的任何选择。 */
final class ImportPreviewScreen extends ProfileScreen {
    private final String name;
    private Comparison comparison;
    private PreviewSelection selection;
    private PreviewList list;
    private Button filter;
    private Button review;
    private String summary;

    ImportPreviewScreen(ProfileMenu menu, String name) {
        super(menu, "智能导入");
        this.name = name;
    }

    @Override
    protected void init() {
        // resize 和从详情、删除确认或勾选清单返回都会重建控件，不能重新比较或重置勾选。
        if (comparison == null) {
            comparison = ProfileHubClient.profiles().compare(name, ClientCapabilities.capture(minecraft));
            selection = new PreviewSelection(comparison);
        }
        int section = Math.min(78, (width - 16) / 4);
        int left = (width - section * 4) / 2;
        boolean changes = comparison.hasChanges();
        button("推荐选择", left, 32, section - 3, () -> {
            selection.recommend();
            refresh();
        }).active = changes;
        button("全部选择", left + section, 32, section - 3, () -> {
            selection.selectAll();
            refresh();
        }).active = changes;
        button("全部取消", left + section * 2, 32, section - 3, () -> {
            selection.clear();
            refresh();
        }).active = changes;
        filter = button("", left + section * 3, 32, section, () -> {
            selection.toggleFilter();
            list.rebuild();
            refresh();
        });
        filter.active = selection.counts().same() > 0;
        if (list == null) {
            list = new PreviewList(minecraft, width, height - 106, 58, selection, this::details, this::refresh);
        } else {
            list.updateSizeAndPosition(width, height - 106, 58);
        }
        addRenderableWidget(list);
        button("返回", width / 2 - 154, height - 26, 96, this::onClose);
        review = button("", width / 2 - 54, height - 26, 108, this::review);
        review.setTooltip(Tooltip.create(Component.literal("核对所选项目，确认应用后将退出游戏。")));
        button("删除配置…", width / 2 + 58, height - 26, 96,
                () -> minecraft.setScreen(new DeleteConfirmScreen(this, name, comparison.sourceHash())))
                .active = comparison.sourceHash() != null;
        refresh();
    }

    @Override
    protected void repositionElements() {
        int focus = children().indexOf(getFocused());
        super.repositionElements();
        if (focus >= 0 && focus < children().size()) {
            setFocused(children().get(focus));
            if (getFocused() == list && minecraft.getLastInputType().isKeyboard()) {
                list.setFocused(list.getSelected());
            }
        }
    }

    private void refresh() {
        list.syncCheckboxes();
        var counts = selection.counts();
        filter.setMessage(Component.literal(selection.differencesOnly() ? "显示全部" : "仅显示差异"));
        review.active = counts.selected() > 0;
        review.setMessage(Component.literal("应用 " + counts.selected() + " 项…"));
        summary = "已选 " + counts.selected() + "   保留 " + counts.kept() + "   相同 " + counts.same()
                + "   跳过 " + counts.skipped();
        if (counts.changed() == 0) {
            summary = "无可选项    " + summary;
        }
    }

    private void details(OptionDiff diff) {
        minecraft.setScreen(new PreviewTextScreen(this, "设置详情", PreviewText.details(diff)));
    }

    ImportPreviewScreen refreshed() {
        return new ImportPreviewScreen((ProfileMenu) parent, name);
    }

    private void review() {
        var selected = selection.selectedItems();
        if (!selected.isEmpty()) {
            minecraft.setScreen(new ImportConfirmScreen(this, name, comparison, selected));
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, fit("智能导入 · " + name, width - 24), width / 2, 6, 0xFFFFFFFF);
        String source = "来源版本 " + comparison.sourceVersion().orElse("未知") + "    当前值 → 配置值";
        g.drawCenteredString(font, source, width / 2, 18, 0xFFA0A0A0);
        if (comparison.error() != null) {
            g.drawCenteredString(font, PreviewText.error(comparison.error()), width / 2, height / 2, 0xFFFF5555);
        } else {
            g.drawCenteredString(font, summary, width / 2, height - 41, 0xFFFFFFFF);
        }
    }
}
