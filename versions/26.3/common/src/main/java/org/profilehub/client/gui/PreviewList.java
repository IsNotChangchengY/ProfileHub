package org.profilehub.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.profilehub.importer.DiffStatus;
import org.profilehub.importer.OptionDiff;

import java.time.Duration;
import java.util.function.Consumer;

/** 和原版按键绑定页共用列表背景、裁剪、滚动条和焦点导航。 */
final class PreviewList extends ObjectSelectionList<PreviewList.Entry> {
    private static final int DETAIL_WIDTH = 46;
    private final PreviewSelection state;
    private final Font font;
    private final Consumer<OptionDiff> details;
    private final Runnable refresh;

    PreviewList(Minecraft client, int width, int height, int top, PreviewSelection state,
                Consumer<OptionDiff> details, Runnable refresh) {
        super(client, width, height, top, 22);
        this.state = state;
        font = client.font;
        this.details = details;
        this.refresh = refresh;
        rebuild();
    }

    @Override
    public int getRowWidth() {
        return Math.min(310, width - 36);
    }

    void syncCheckboxes() {
        for (Entry entry : children()) {
            entry.syncCheckbox();
        }
    }

    void rebuild() {
        boolean focused = isFocused();
        clearEntries();
        for (int i = 0; i < state.size(); i++) {
            addEntry(new Entry(i));
        }
        refreshScrollAmount();
        if (state.size() > 0) {
            Entry entry = children().get(state.cursor());
            setSelected(entry);
            if (focused) {
                setFocused(entry);
            }
        }
    }

    @Override
    public void setSelected(Entry entry) {
        super.setSelected(entry);
        if (entry != null) {
            state.focus(entry.index);
        }
    }

    private void fold(String category) {
        state.toggleFold(category);
        rebuild();
    }

    private void navigate(int index) {
        // 原版仅对方向键和 Tab 跟随焦点。鼠标点击后直接按 End 等键也需要滚到目标行。
        minecraft.setLastInputType(InputType.KEYBOARD_ARROW);
        setFocused(children().get(Math.clamp(index, 0, state.size() - 1)));
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double x = event.x();
        double y = event.y();
        Entry entry = getEntryAtPosition(x, y);
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || entry == null || !isMouseOver(x, y)) {
            return super.mouseClicked(event, doubleClick);
        }
        // 折叠会重建行，先定位到来源项，避免事件返回后焦点指向已移除的旧行。
        setFocused(entry);
        if (entry.row.heading() && (entry.box == null || !entry.box.isMouseOver(x, y))) {
            playDownSound(minecraft.getSoundManager());
            fold(entry.row.category());
        } else if (!entry.row.heading() && (entry.box == null || x >= getRowRight() - DETAIL_WIDTH - 4)) {
            entry.info.playDownSound(minecraft.getSoundManager());
            entry.info.onPress(event);
        } else {
            entry.toggle();
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (getSelected() == null) {
            return super.keyPressed(event);
        }
        Entry entry = getSelected();
        String category = entry.row.category();
        int page = Math.max(1, getHeight() / defaultEntryHeight);
        switch (key) {
            case InputConstants.KEY_HOME -> navigate(0);
            case InputConstants.KEY_END -> navigate(state.size() - 1);
            case InputConstants.KEY_PAGEUP -> navigate(entry.index - page);
            case InputConstants.KEY_PAGEDOWN -> navigate(entry.index + page);
            case InputConstants.KEY_LEFT, InputConstants.KEY_RIGHT -> {
                if (state.folded(category) == (key == InputConstants.KEY_RIGHT)) {
                    fold(category);
                }
            }
            case InputConstants.KEY_SPACE -> entry.toggle();
            case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
                if (entry.row.heading()) {
                    fold(category);
                } else {
                    entry.info.onPress(event);
                }
            }
            default -> { return super.keyPressed(event); }
        }
        return true;
    }

    final class Entry extends ObjectSelectionList.Entry<Entry> {
        private final int index;
        private final PreviewSelection.Row row;
        private Checkbox box;
        private final Button info;

        Entry(int index) {
            this.index = index;
            row = state.row(index);
            syncCheckbox();
            if (row.heading()) {
                info = null;
            } else {
                OptionDiff diff = state.diff(row);
                String text = PreviewText.details(diff);
                if (font.width(text) > 480) {
                    text = font.plainSubstrByWidth(text, 300) + "…\n查看详情可读全文";
                }
                info = Button.builder(Component.literal("详情…"), ignored -> details.accept(diff))
                        .size(DETAIL_WIDTH, 20).tooltip(Tooltip.create(Component.literal(text))).build();
                info.setTooltipDelay(Duration.ofMillis(450));
            }
        }

        private boolean checked() {
            return row.heading() ? state.counts(row.category()).all() : state.selected(row);
        }

        private boolean selectable() {
            return row.heading() ? state.counts(row.category()).changed() > 0
                    : state.diff(row).status() == DiffStatus.CHANGED;
        }

        private void syncCheckbox() {
            // 单项分类展开时只显示字段自身的复选框。折叠后仍可在标题处选择整组。
            if (!selectable() || (row.heading() && !state.folded(row.category())
                    && state.counts(row.category()).changed() == 1)) {
                return;
            }
            if (box == null || box.selected() != checked()) {
                box = Checkbox.builder(Component.empty(), font).selected(checked()).build();
            }
        }

        private void toggle() {
            if (selectable()) {
                playDownSound(minecraft.getSoundManager());
                state.toggle(row);
                refresh.run();
            }
        }

        @Override
        public Component getNarration() {
            String label = row.heading() ? heading() : PreviewText.details(state.diff(row));
            return Component.literal(label + (!selectable() ? "" : checked() ? "，已选择" : "，未选择"));
        }

        private String heading() {
            var counts = state.counts(row.category());
            String progress = counts.changed() == 0 ? "" : "  " + counts.selected() + "/" + counts.changed();
            if (counts.same() > 0) {
                progress += "  相同 " + counts.same();
            }
            if (counts.skipped() > 0) {
                progress += "  跳过 " + counts.skipped();
            }
            return (state.folded(row.category()) ? "▶ " : "▼ ") + PreviewText.category(row.category()) + progress;
        }

        private String fit(String label, int maxWidth) {
            return font.width(label) <= maxWidth ? label : font.plainSubstrByWidth(label, maxWidth - font.width("…")) + "…";
        }

        @Override
        public void extractContent(GuiGraphicsExtractor g, int mouseX, int mouseY, boolean hovered, float delta) {
            int x = getContentX();
            int y = getContentY();
            int width = getContentWidth();
            String heading = row.heading() ? fit(heading(), width - 52) : "";
            int left = row.heading() ? (PreviewList.this.getWidth() - font.width(heading)) / 2 - 21 : x;
            if (box != null) {
                box.setPosition(left, y + 1);
                box.extractRenderState(g, mouseX, mouseY, delta);
            }
            if (row.heading()) {
                if (box != null && !checked() && state.counts(row.category()).selected() > 0) {
                    g.centeredText(font, "−", left + Checkbox.getBoxSize(font) / 2, y + 6, 0xFFFFFFFF);
                }
                g.centeredText(font, heading, PreviewList.this.getWidth() / 2, y + 6, 0xFFFFFFFF);
                return;
            }
            OptionDiff diff = state.diff(row);
            int right = x + width - DETAIL_WIDTH - 4;
            int middle = x + width / 2;
            int color = box == null ? 0xFFA0A0A0 : 0xFFFFFFFF;
            g.text(font, fit(PreviewText.name(diff), middle - left - 26), left + 21, y + 6, color);
            g.text(font, fit(PreviewText.change(diff), right - middle - 5), middle, y + 6, color);
            info.setPosition(right, y);
            info.extractRenderState(g, mouseX, mouseY, delta);
        }
    }
}
