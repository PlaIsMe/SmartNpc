package com.pla.smart_npc.client.gui.config;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

abstract class OceanScreen extends Screen {
    static final int TEXT = 0xFFE5FAFF, MUTED = 0xFFA0C8D6, CYAN = 0xFF62F1ED, ERROR = 0xFFFF9FAD;
    static final int PANEL = 0xFF102F41, EDGE = 0xFF245366;
    final Screen parent;
    int left, right, top, bottom, contentHeight;
    private final List<Row> rows = new ArrayList<>();
    private double scroll, target;
    private long previousFrame;
    private boolean draggingBar;
    float ease;

    private record Row(AbstractWidget widget, int offset) {}

    OceanScreen(Screen parent, Component title) {
        super(title);
        this.parent = parent;
    }

    static Component tr(String key, Object... args) {
        return Component.translatable("smart_npc.config." + key, args);
    }

    @Override
    protected void init() {
        left = Math.max(8, (width - 660) / 2);
        right = width - left;
        top = 32;
        bottom = height - 34;
        rows.clear();
        contentHeight = 0;
        draggingBar = false;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    Action button(int x, int y, int w, Component label, Runnable action) {
        return addRenderableWidget(new Action(x, y, w, 20, label, action));
    }

    EditBox input(int x, int y, int w, Component label, int limit, String value, Consumer<String> update) {
        EditBox field = new EditBox(font, x, y, w, 18, label);
        field.setMaxLength(Math.max(limit, value.length()));
        field.setValue(value);
        field.setTextColor(TEXT);
        field.setTooltipDelay(350);
        field.setResponder(update);
        return field;
    }

    <T extends AbstractWidget> T row(T widget, int offset) {
        rows.add(new Row(widget, offset));
        contentHeight = Math.max(contentHeight, offset + widget.getHeight());
        return addWidget(widget);
    }

    void clearRows() {
        for (Row row : rows) removeWidget(row.widget);
        rows.clear();
        contentHeight = 0;
        scrollTo(0);
    }

    int maxScroll() {
        return Math.max(0, contentHeight - (bottom - top));
    }

    int scrollOffset() {
        return (int) Math.round(scroll);
    }

    void scrollTo(int value) {
        scroll = target = Mth.clamp(value, 0, maxScroll());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double amount) {
        target = Mth.clamp(target - amount * 36, 0, maxScroll());
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && maxScroll() > 0 && x >= right - 5 && x < right + 3 && y >= top && y < bottom) {
            draggingBar = true;
            moveBar(y);
            return true;
        }
        // A partially visible row must never catch clicks in the toolbar or footer.
        if (y < top || y >= bottom) {
            for (Row row : rows) row.widget.visible = false;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!draggingBar) return super.mouseDragged(x, y, button, dx, dy);
        moveBar(y);
        return true;
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        draggingBar = false;
        return super.mouseReleased(x, y, button);
    }

    private int thumbHeight() {
        int view = bottom - top;
        return Math.max(14, view * view / Math.max(1, contentHeight));
    }

    private void moveBar(double y) {
        scrollTo((int) ((y - top - thumbHeight() / 2.0) * maxScroll() / Math.max(1, bottom - top - thumbHeight())));
    }

    @Override
    public void tick() {
        for (var child : children()) {
            if (child instanceof EditBox field && field.visible) field.tick();
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        long now = Util.getMillis();
        ease = (float) (1 - Math.exp(-Math.max(0, now - previousFrame) / 72.0));
        previousFrame = now;
        target = Mth.clamp(target, 0, maxScroll());
        scroll = Mth.lerp(ease, Math.min(scroll, maxScroll()), target);
        g.fillGradient(0, 0, width, height, 0xFF071728, 0xFF093548);
        g.fill(left, 10, left + 3, 22, CYAN);
        g.drawString(font, title, left + 9, 12, TEXT);
        g.fill(left, bottom + 5, right, bottom + 6, EDGE);
        drawPage(g, mouseX, mouseY);
        g.enableScissor(left, top, right, bottom);
        int my = mouseY >= top && mouseY < bottom ? mouseY : -10000;
        for (Row row : rows) {
            AbstractWidget widget = row.widget;
            int y = top + row.offset - (int) Math.round(scroll);
            widget.setY(y);
            widget.visible = y < bottom && y + widget.getHeight() > top;
            if (widget.visible) widget.render(g, mouseX, my, partialTick);
        }
        g.disableScissor();
        if (maxScroll() > 0) {
            int size = thumbHeight();
            int y = top + (int) ((bottom - top - size) * scroll / maxScroll());
            g.fill(right - 3, top, right, bottom, PANEL);
            g.fill(right - 3, y, right, y + size, CYAN);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    void drawPage(GuiGraphics g, int mouseX, int mouseY) {}

    String fit(String text, int width) {
        return font.width(text) <= width ? text : font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))) + "…";
    }

    void centered(GuiGraphics g, String text, int x, int y, int w, int color) {
        String line = fit(text, w);
        g.drawString(font, line, x + (w - font.width(line)) / 2, y, color, false);
    }

    class Action extends Button {
        boolean selected;
        float hover;

        Action(int x, int y, int w, int h, Component label, Runnable action) {
            super(x, y, w, h, label, ignored -> action.run(), DEFAULT_NARRATION);
        }

        Action primary() {
            selected = true;
            return this;
        }

        Action hint(Component text) {
            setTooltip(Tooltip.create(text));
            setTooltipDelay(300);
            return this;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
            hover = Mth.lerp(ease, hover, active && isHoveredOrFocused() ? 1 : 0);
            int x = getX(), y = getY();
            int border = selected || hover > 0.15F ? CYAN : EDGE;
            g.fill(x + 1, y, x + width - 1, y + height, border);
            g.fill(x, y + 1, x + width, y + height - 1, border);
            g.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1,
                    selected ? 0xFF146170 : PANEL, selected ? 0xFF134657 : 0xFF0D2638);
            g.fill(x + 1, y + 1, x + width - 1, y + height - 1, ((int) (hover * 45) << 24) | 0x45EAEF);
            content(g, x, y, mx, my);
        }

        void content(GuiGraphics g, int x, int y, int mx, int my) {
            centered(g, getMessage().getString(), x, y + (height - 8) / 2, width, !active ? MUTED : selected ? CYAN : TEXT);
        }
    }
}
