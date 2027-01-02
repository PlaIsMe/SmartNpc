package com.pla.smart_npc.client.gui.config;

import com.pla.smart_npc.client.renderer.LocalSkinTextures;
import com.pla.smart_npc.config.LocalNpcSkin;
import com.pla.smart_npc.config.SmartNpcConfigFiles;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

final class LocalSkinScreen extends OceanScreen {
    private final NpcPreviews previews;
    private final String username;
    private final Consumer<LocalNpcSkin> apply;
    private List<String> files = List.of();
    private String selectedFile;
    private boolean slim;
    private boolean scanning;
    private boolean scanned;
    private Component error;
    private int previewLeft;
    private Action useSkin;

    LocalSkinScreen(Screen parent, NpcPreviews previews, String username, LocalNpcSkin current, Consumer<LocalNpcSkin> apply) {
        super(parent, tr("local_skin"));
        this.previews = previews;
        this.username = username;
        this.apply = apply;
        selectedFile = current == null ? null : current.filename();
        slim = current != null && current.slim();
    }

    @Override
    protected void init() {
        super.init();
        top = 61;
        previewLeft = left + (right - left) * 3 / 5 + 7;
        int listWidth = previewLeft - left - 13;
        int previewWidth = right - previewLeft;
        button(left, 33, (listWidth - 5) / 2, tr("skin_folder"), this::openFolder).hint(tr("skin_folder_hint"));
        button(left + (listWidth - 5) / 2 + 5, 33, listWidth / 2, tr("refresh"), this::refresh);
        button(previewLeft, 33, previewWidth, tr(slim ? "skin_slim" : "skin_classic"), () -> {
            slim = !slim;
            rebuildWidgets();
        }).hint(tr("skin_arms_hint"));
        for (int i = 0; i < files.size(); i++) {
            String filename = files.get(i);
            Action item = new Action(left, 0, listWidth, 22, Component.literal(filename), () -> selectedFile = filename) {
                @Override
                protected void renderWidget(GuiGraphics g, int mx, int my, float partialTick) {
                    selected = filename.equals(selectedFile);
                    super.renderWidget(g, mx, my, partialTick);
                }
            };
            row(item.hint(Component.literal(filename)), i * 26);
        }
        button(left, height - 25, 106, tr("skin_account"), () -> choose(null));
        button(right - 145, height - 25, 68, CommonComponents.GUI_CANCEL, this::onClose);
        useSkin = button(right - 73, height - 25, 73, tr("use_skin"), () -> {
            LocalNpcSkin skin = selection();
            if (LocalSkinTextures.texture(skin) != null) choose(skin);
        }).primary();
        if (!scanned) refresh();
    }

    private LocalNpcSkin selection() {
        return selectedFile == null ? null : new LocalNpcSkin(selectedFile, slim);
    }

    private void choose(LocalNpcSkin skin) {
        apply.accept(skin);
        onClose();
    }

    private void refresh() {
        if (scanning) return;
        scanning = true;
        error = null;
        Minecraft client = minecraft;
        Path directory = SmartNpcConfigFiles.localSkinsDirectory();
        CompletableFuture.supplyAsync(() -> {
            try (var paths = Files.list(Files.createDirectories(directory))) {
                return paths.filter(path -> LocalNpcSkin.isValidFilename(path.getFileName().toString()))
                        .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                        .map(path -> path.getFileName().toString())
                        .sorted(String.CASE_INSENSITIVE_ORDER)
                        .toList();
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }, Util.ioPool()).whenCompleteAsync((names, failure) -> {
            scanning = false;
            scanned = true;
            if (failure == null) files = names;
            else error = tr("skin_folder_failed");
            if (client.screen == this) rebuildWidgets();
        }, client);
    }

    private void openFolder() {
        Minecraft client = minecraft;
        Path directory = SmartNpcConfigFiles.localSkinsDirectory();
        CompletableFuture.runAsync(() -> {
            try {
                Util.getPlatform().openFile(Files.createDirectories(directory).toFile());
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }, Util.ioPool()).exceptionallyAsync(failure -> {
            error = tr("skin_folder_failed");
            return null;
        }, client);
    }

    @Override
    void drawPage(GuiGraphics g, int mouseX, int mouseY) {
        LocalNpcSkin skin = selection();
        useSkin.active = LocalSkinTextures.texture(skin) != null;
        if (scanning || error != null || files.isEmpty()) {
            Component message = error != null ? error : tr(scanning ? "skin_scanning" : "skin_empty");
            g.drawWordWrap(font, message, left + 3, top + 5, previewLeft - left - 17, error == null ? MUTED : ERROR);
        }
        int panelBottom = bottom - 18;
        g.fillGradient(previewLeft, top, right, panelBottom, PANEL, 0xFF15536A);
        float hover = mouseX >= previewLeft && mouseX < right && mouseY >= top && mouseY < panelBottom ? 1 : 0;
        previews.draw(g, username, null, skin, (previewLeft + right) / 2, panelBottom - 4,
                Math.min(right - previewLeft, panelBottom - top - 10), hover);
        Component status = skin == null ? tr("skin_account") : previews.status(username, null, skin);
        centered(g, status.getString(), previewLeft, bottom - 12, right - previewLeft, MUTED);
    }
}
