package com.pla.smart_npc.client.gui;

import com.pla.smart_npc.config.SmartNpcClientConfig;
import com.pla.smart_npc.util.ChatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.Deque;

public final class NpcDialogueOverlay {
    private static final int MAX_MESSAGES = 4;
    private static final int FADE_IN_MILLIS = 180;
    private static final int FADE_OUT_MILLIS = 1300;
    private static final Deque<Component> WAITING = new ArrayDeque<>();
    private static final Deque<Line> VISIBLE = new ArrayDeque<>();

    private record Line(Component message, long startsAt, long expiresAt) {
        int alpha(long now) {
            float fadeIn = (float) (now - startsAt) / FADE_IN_MILLIS;
            float fadeOut = (float) (expiresAt - now) / FADE_OUT_MILLIS;
            return Math.round(255 * Mth.clamp(Math.min(fadeIn, fadeOut), 0.0F, 1.0F));
        }
    }

    private NpcDialogueOverlay() {}

    public static boolean receive(Component message) {
        if (!SmartNpcClientConfig.NPC_CHAT_DIALOGUE_MODE.get()
                || !(message.getContents() instanceof TranslatableContents contents)
                || !ChatUtil.NPC_SPEECH_KEY.equals(contents.getKey())) {
            return false;
        }
        if (WAITING.size() == MAX_MESSAGES) {
            WAITING.removeFirst();
        }
        WAITING.addLast(message);
        return true;
    }

    public static void clear() {
        WAITING.clear();
        VISIBLE.clear();
    }

    public static void extract(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!SmartNpcClientConfig.NPC_CHAT_DIALOGUE_MODE.get() || minecraft.level == null) {
            clear();
            return;
        }
        if (minecraft.gui.screen() != null || minecraft.gui.overlay() != null) {
            return;
        }
        if (VISIBLE.isEmpty() && WAITING.isEmpty()) {
            return;
        }
        long now = Util.getMillis();
        VISIBLE.removeIf(line -> line.expiresAt() <= now);
        while (!WAITING.isEmpty()) {
            Component message = WAITING.removeFirst();
            int length = Math.min(message.getString().length(), 110);
            long duration = Mth.clamp(1600 + length * 45, 2500, 6500);
            if (VISIBLE.size() == MAX_MESSAGES) {
                VISIBLE.removeFirst();
            }
            VISIBLE.addLast(new Line(message, now, now + duration + FADE_IN_MILLIS + FADE_OUT_MILLIS));
        }
        var font = minecraft.font;
        graphics.nextStratum();
        int screenWidth = graphics.guiWidth();
        int screenHeight = graphics.guiHeight();
        int maxWidth = Math.max(1, Math.min(420, screenWidth * 4 / 5));
        int lineHeight = font.lineHeight + 2;
        int centerX = screenWidth / 2;
        int panelBottom = screenHeight - (minecraft.gui.hud.isHidden() ? 23 : 52);
        int topLimit = Math.min(screenHeight / 3, panelBottom - lineHeight - 5);
        for (var messages = VISIBLE.descendingIterator(); messages.hasNext();) {
            Line line = messages.next();
            var wrapped = font.split(line.message(), maxWidth);
            int lineCount = Math.min(wrapped.size(), (panelBottom - topLimit - 4) / lineHeight);
            if (lineCount <= 0) {
                break;
            }
            int startY = panelBottom - lineCount * lineHeight;
            int alpha = line.alpha(now);
            if (alpha > 3) {
                int panelWidth = wrapped.stream().limit(lineCount).mapToInt(font::width).max().orElse(0);
                int backdrop = (alpha * 208 / 255) << 24;
                graphics.fill(centerX - panelWidth / 2 - 6, startY - 4, centerX + (panelWidth + 1) / 2 + 6, panelBottom + 2, backdrop);
                for (int i = 0; i < lineCount; i++) {
                    graphics.centeredText(font, wrapped.get(i), centerX, startY + i * lineHeight, alpha << 24 | 0xFFFFFF);
                }
            }
            panelBottom = startY - 8;
        }
    }
}
