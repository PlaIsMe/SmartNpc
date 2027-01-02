package com.pla.smart_npc.client.gui.config;

import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.gui.AiSetupClient;
import com.pla.smart_npc.config.SmartNpcClientConfig;
import com.pla.smart_npc.config.SmartNpcCompatConfig;
import com.pla.smart_npc.config.SmartNpcConfig;
import com.pla.smart_npc.config.SmartNpcNamesConfig;
import com.pla.smart_npc.config.SmartNpcNamesConfig.NameEntry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SmartNpcConfigScreen extends OceanScreen {
    private final List<String> original = SmartNpcNamesConfig.getPlayerNpcNameEntries();
    private final List<NameEntry> entries = new ArrayList<>();
    private final NpcPreviews previews = new NpcPreviews();
    private String filter = "";
    private boolean changed;
    private Component error;
    private int matches;

    public SmartNpcConfigScreen(Screen parent) {
        super(parent, tr("title"));
        for (String raw : original) SmartNpcNamesConfig.parseNameEntry(raw).ifPresent(entries::add);
    }

    @Override
    protected void init() {
        super.init();
        top = 83;
        int w = (right - left - 12) / 4;
        button(left, 29, w, tr("common"), () -> minecraft.setScreen(new SpecScreen(this, "common", SmartNpcConfig.SPEC)));
        button(left + w + 4, 29, w, tr("compat"), () -> minecraft.setScreen(new SpecScreen(this, "compat", SmartNpcCompatConfig.SPEC)));
        button(left + 2 * (w + 4), 29, w, tr("client"), () -> minecraft.setScreen(new SpecScreen(this, "client", SmartNpcClientConfig.SPEC)));
        button(left + 3 * (w + 4), 29, w, tr("ai"), () -> minecraft.setScreen(AiSetupClient.screen(this)));

        EditBox search = input(left + 70, 56, right - left - 151, tr("search"), 64, filter, value -> {
            filter = value;
            clearRows();
            grid();
        });
        search.setHint(tr("search"));
        addRenderableWidget(search);
        button(right - 76, 55, 76, tr("add"), () -> edit(-1)).primary();
        button(right - 143, height - 25, 65, CommonComponents.GUI_CANCEL, this::onClose);
        button(right - 74, height - 25, 74, changed ? tr("save") : CommonComponents.GUI_DONE, this::save).primary();
        grid();
    }

    private void grid() {
        int columns = Math.max(1, (right - left - 4) / 86);
        int stride = (right - left - 4) / columns;
        String query = filter.strip().toLowerCase(Locale.ROOT);
        matches = 0;
        for (int i = 0; i < entries.size(); i++) {
            NameEntry entry = entries.get(i);
            String name = entry.displayName() == null ? entry.skinName() : entry.displayName();
            if (!name.toLowerCase(Locale.ROOT).contains(query) && !entry.skinName().toLowerCase(Locale.ROOT).contains(query)) continue;
            int index = i;
            int x = left + matches % columns * stride;
            Action card = new Action(x, 0, stride - 5, 92, Component.literal(name), () -> edit(index)) {
                @Override
                void content(GuiGraphics g, int x, int y, int mx, int my) {
                    int mid = x + getWidth() / 2;
                    g.fill(mid - 16, y + 62, mid + 16, y + 64, 0x80338D9C);
                    previews.draw(g, entry.skinName(), entry.ysmModelFileName(), entry.localSkin(), mid, y + 63, 55, hover);
                    int available = getWidth() - 6;
                    float scale = Math.max(0.78F, Math.min(1, (float) available / Math.max(1, font.width(name))));
                    g.pose().pushPose();
                    g.pose().translate(x + 3, y + 68, 0);
                    g.pose().scale(scale, scale, 1);
                    centered(g, name, 0, 0, (int) (available / scale), TEXT);
                    g.pose().popPose();
                    String jobs = entry.interests().stream().filter(interest -> interest.isJob()).findFirst().orElseThrow().displayName();
                    long extra = entry.interests().stream().filter(interest -> interest.isJob()).count() - 1;
                    centered(g, jobs + (extra > 0 ? " +" + extra : ""), x + 3, y + 80, getWidth() - 6, CYAN);
                }
            };
            card.hint(Component.literal(name + "  @" + entry.skinName() + (entry.ysmModelFileName() == null ? "" : "\nYSM · " + entry.ysmModelFileName())));
            row(card, matches / columns * 97);
            matches++;
        }
    }

    @Override
    void drawPage(GuiGraphics g, int mouseX, int mouseY) {
        Component scope = tr(minecraft.getConnection() != null && !minecraft.hasSingleplayerServer() ? "local" : "scope");
        g.drawString(font, scope, right - font.width(scope), 12, MUTED);
        g.drawString(font, tr("names", matches), left, 61, CYAN);
        if (matches == 0) centered(g, tr(entries.isEmpty() ? "empty" : "none").getString(), left, top + 26, right - left, MUTED);
        Component status = error != null ? error : tr(changed ? "pending" : "edit_hint");
        g.drawString(font, fit(status.getString(), right - left - 150), left, height - 19, error != null ? ERROR : MUTED);
    }

    private void edit(int index) {
        minecraft.setScreen(new NpcEditorScreen(this, previews, index < 0 ? null : entries.get(index),
                skin -> {
                    for (int i = 0; i < entries.size(); i++) {
                        if (i != index && entries.get(i).skinName().equalsIgnoreCase(skin)) return true;
                    }
                    return false;
                }, entry -> {
                    if (entry == null) entries.remove(index);
                    else if (index < 0) entries.add(0, entry);
                    else entries.set(index, entry);
                    if (index < 0 || !filter.isEmpty()) {
                        filter = "";
                        scrollTo(0);
                    }
                    changed = true;
                    minecraft.setScreen(this);
                }));
    }

    @Override
    public void onClose() {
        if (!changed) super.onClose();
        else minecraft.setScreen(new ConfirmScreen(ok -> minecraft.setScreen(ok ? parent : this), tr("discard"), tr("pending")));
    }

    private void save() {
        if (changed) {
            if (!original.equals(SmartNpcNamesConfig.getPlayerNpcNameEntries())) {
                error = tr("stale");
                return;
            }
            try {
                SmartNpcNamesConfig.saveRoster(entries);
            } catch (RuntimeException failure) {
                SmartNpc.LOGGER.error("Could not save the NPC roster", failure);
                error = tr("failed");
                return;
            }
        }
        super.onClose();
    }
}
