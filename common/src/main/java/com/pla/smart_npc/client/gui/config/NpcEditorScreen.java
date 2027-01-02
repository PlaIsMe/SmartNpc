package com.pla.smart_npc.client.gui.config;

import com.pla.smart_npc.clazz.PlayerNpcInterest;
import com.pla.smart_npc.config.LocalNpcSkin;
import com.pla.smart_npc.config.SmartNpcNamesConfig.NameEntry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

final class NpcEditorScreen extends OceanScreen {
    private final NpcPreviews previews;
    private final NameEntry original;
    private final Predicate<String> taken;
    private final Consumer<NameEntry> apply;
    private final Set<PlayerNpcInterest> interests = new LinkedHashSet<>();
    private String skin, display, model;
    private LocalNpcSkin localSkin;
    private int pane;
    private int traitsOffset;
    private float turn;
    private Action done;

    NpcEditorScreen(Screen parent, NpcPreviews previews, NameEntry original, Predicate<String> taken, Consumer<NameEntry> apply) {
        super(parent, tr(original == null ? "new" : "edit"));
        this.previews = previews;
        this.original = original;
        this.taken = taken;
        this.apply = apply;
        skin = original == null ? "" : original.skinName();
        display = original == null || original.displayName() == null ? "" : original.displayName();
        model = original == null || original.ysmModelFileName() == null ? "" : original.ysmModelFileName();
        localSkin = original == null ? null : original.localSkin();
        if (original != null) interests.addAll(original.interests());
        else interests.add(PlayerNpcInterest.EXPLORING);
    }

    @Override
    protected void init() {
        super.init();
        pane = Math.min(200, (right - left) * 2 / 5);
        var username = addRenderableWidget(input(left, bottom - 85, pane, tr("skin"), 16, skin, s -> skin = s));
        username.setTooltip(Tooltip.create(tr("skin_hint")));
        if (original == null) setInitialFocus(username);
        addRenderableWidget(input(left, bottom - 52, pane, tr("display"), 64, display, s -> display = s)).setHint(tr("optional"));
        var file = addRenderableWidget(input(left, bottom - 19, pane, tr("model"), 255, model, s -> model = s));
        file.setHint(tr("optional"));
        file.setTooltip(Tooltip.create(tr("model_hint")));
        Component skinHint = localSkin == null ? tr("local_skin_hint") : tr("local_skin_selected", localSkin.filename());
        button(right - 116, 6, 116, tr(localSkin == null ? "local_skin" : "skin_is_local"),
                () -> minecraft.setScreen(new LocalSkinScreen(this, previews, skin, localSkin, selected -> localSkin = selected))).hint(skinHint);
        int start = left + pane + 12;
        int space = right - 6 - start;
        int columns = Math.max(1, space / 111);
        int step = space / columns;
        int offset = 16;
        for (boolean jobs : new boolean[]{true, false}) {
            if (!jobs) traitsOffset = offset - 14;
            int i = 0;
            for (PlayerNpcInterest interest : PlayerNpcInterest.values()) {
                if (interest.isJob() != jobs) continue;
                int x = start + i % columns * step;
                Action choice = new Action(x, 0, step - 3, 20, Component.literal(interest.displayName()), () -> {
                    if (!interests.remove(interest)) interests.add(interest);
                }) {
                    @Override
                    protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
                        selected = interests.contains(interest);
                        super.renderWidget(g, mx, my, partialTick);
                    }

                    @Override
                    void content(GuiGraphics g, int x, int y, int mx, int my) {
                        g.drawString(font, selected ? "✓" : "+", x + 6, y + 6, selected ? CYAN : MUTED, false);
                        g.drawString(font, getMessage(), x + 19, y + 6, selected ? CYAN : TEXT, false);
                    }
                };
                choice.hint(tr("hint." + interest.name().toLowerCase(Locale.ROOT)));
                row(choice, offset + i++ / columns * 24);
            }
            offset += ((i + columns - 1) / columns) * 24 + 17;
        }
        if (original != null) {
            button(left, height - 25, 65, tr("remove"), () -> minecraft.setScreen(new ConfirmScreen(
                    ok -> { if (ok) apply.accept(null); else minecraft.setScreen(this); },
                    tr("remove_name", original.skinName()), tr("remove_hint"))));
        }
        button(right - 141, height - 25, 65, CommonComponents.GUI_CANCEL, this::onClose);
        done = button(right - 72, height - 25, 72, tr("apply"), this::accept).primary();
    }

    private Component problem() {
        if (!skin.matches("[A-Za-z0-9_]{1,16}")) return tr("skin_hint");
        if (taken.test(skin)) return tr("duplicate");
        if (display.contains("|") || model.contains("|")) return tr("pipe");
        if (interests.stream().noneMatch(PlayerNpcInterest::isJob)) return tr("job_required");
        return null;
    }

    private String filename() {
        String name = model.trim();
        if (name.toLowerCase(Locale.ROOT).endsWith(".ysm") && (original == null || !name.equals(original.ysmModelFileName()))) {
            name = name.substring(0, name.length() - 4).trim();
        }
        return name.isEmpty() ? null : name;
    }

    private void accept() {
        if (problem() == null) {
            apply.accept(new NameEntry(skin, display.isBlank() ? null : display.trim(), List.copyOf(interests), filename(), localSkin));
        }
    }

    @Override
    void drawPage(GuiGraphics g, int mouseX, int mouseY) {
        Component issue = problem();
        done.active = issue == null;
        Component header = issue == null ? tr("select") : issue;
        g.drawString(font, fit(header.getString(), right - left - font.width(title) - 142),
                left + 20 + font.width(title), 12, issue == null ? MUTED : ERROR);
        g.fillGradient(left, top, left + pane, bottom - 100, PANEL, 0xFF15536A);
        float target = Math.max(0, Math.min(1, (mouseX - left) / (float) pane));
        turn += (target - turn) * ease;
        previews.draw(g, skin, filename(), localSkin, left + pane / 2, bottom - 104, Math.min(pane, bottom - top - 109), turn);
        g.drawString(font, tr("skin"), left, bottom - 96, MUTED);
        g.drawString(font, tr("display"), left, bottom - 63, MUTED);
        g.drawString(font, tr("model"), left, bottom - 30, MUTED);
        int x = left + pane + 12;
        int statusX = original == null ? left : left + 70;
        g.drawString(font, fit(previews.status(skin, filename(), localSkin).getString(), right - statusX - 145), statusX, height - 19, MUTED);
        g.enableScissor(x, top, right, bottom);
        g.drawString(font, tr("jobs"), x, top + 2 - scrollOffset(), CYAN);
        g.drawString(font, tr("traits"), x, top + traitsOffset - scrollOffset(), CYAN);
        g.disableScissor();
    }
}
