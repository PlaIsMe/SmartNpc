package com.pla.smart_npc.client.gui.config;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class StringListScreen extends OceanScreen {
    private final List<String> values = new ArrayList<>();
    private final Component help;
    private final Consumer<List<String>> apply;

    StringListScreen(Screen parent, Component title, Component help, List<?> entries, Consumer<List<String>> apply) {
        super(parent, title);
        this.help = help;
        this.apply = apply;
        entries.forEach(value -> values.add(value.toString()));
    }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < values.size(); i++) {
            int index = i;
            var field = input(left, 0, right - left - 35, title, 512, values.get(i), text -> values.set(index, text));
            field.setTooltip(Tooltip.create(help));
            row(field, i * 24 + 1);
            row(new Action(right - 30, 0, 22, 20, Component.literal("−"), () -> {
                values.remove(index);
                rebuildWidgets();
            }).hint(tr("remove")), i * 24);
        }
        button(left, height - 25, 74, tr("add_entry"), () -> {
            values.add("");
            rebuildWidgets();
            scrollTo(maxScroll());
        }).hint(help);
        button(right - 141, height - 25, 65, CommonComponents.GUI_CANCEL, this::onClose);
        button(right - 72, height - 25, 72, tr("apply"), () -> {
            apply.accept(values.stream().map(String::strip).filter(s -> !s.isEmpty()).toList());
            onClose();
        }).primary();
    }

    @Override
    void drawPage(GuiGraphics g, int mouseX, int mouseY) {
        if (values.isEmpty()) g.drawWordWrap(font, help, left, top + 6, right - left, MUTED);
    }
}
