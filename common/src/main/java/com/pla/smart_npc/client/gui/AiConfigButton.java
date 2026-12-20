package com.pla.smart_npc.client.gui;

import com.pla.smart_npc.SmartNpc;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.LockIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;

public final class AiConfigButton extends Button {
    private static final int SIZE = 20;
    private static final int GAP = 6;
    private static final ResourceLocation LOGO = ResourceLocation.fromNamespaceAndPath(SmartNpc.MODID, "textures/gui/smart_npc_logo.png");
    private static final Component LABEL = Component.translatable("smart_npc.ai.settings");

    private AiConfigButton(Screen parent) {
        super(0, 0, SIZE, SIZE, LABEL, button -> Minecraft.getInstance().setScreen(AiSetupClient.screen(parent)), DEFAULT_NARRATION);
        setTooltip(Tooltip.create(LABEL));
    }

    @Nullable
    public static AiConfigButton create(Screen screen) {
        if (!(screen instanceof OptionsScreen)) {
            return null;
        }
        if (screen.children().stream().anyMatch(AiConfigButton.class::isInstance)) {
            return null;
        }
        AiConfigButton button = new AiConfigButton(screen);
        button.updatePosition(screen);
        return button;
    }

    public void updatePosition(Screen screen) {
        var widgets = screen.children().stream()
                .filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                .filter(widget -> widget != this && widget.visible).toList();
        // Outside a local world the right-hand Options button takes the lock's place.
        AbstractWidget anchor = widgets.stream().filter(LockIconButton.class::isInstance).findFirst()
                .orElseGet(() -> widgets.stream()
                        .filter(widget -> widget.getX() >= screen.width / 2 && widget.getWidth() >= 100)
                        .min(Comparator.comparingInt(AbstractWidget::getY)).orElse(null));
        int x = anchor == null ? screen.width / 2 + 155 + GAP : anchor.getX() + anchor.getWidth() + GAP;
        int y = anchor == null ? screen.height / 6 - 12 : anchor.getY();
        if (x + SIZE > screen.width || overlaps(widgets, x, y)) {
            // High GUI scales can fill the row. Use the spacer immediately below it.
            x = Math.min(x - GAP, screen.width - 4) - SIZE;
            y += SIZE + 4;
        }
        setPosition(x, y);
    }

    private static boolean overlaps(Iterable<AbstractWidget> widgets, int x, int y) {
        for (AbstractWidget widget : widgets) {
            if (x < widget.getX() + widget.getWidth() && x + SIZE > widget.getX()
                    && y < widget.getY() + widget.getHeight() && y + SIZE > widget.getY()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void renderString(GuiGraphics graphics, Font font, int color) {
        // AbstractButton has already drawn the vanilla background. Sample the logo into its inset.
        graphics.blit(RenderType::guiTextured, LOGO, getX() + 2, getY() + 2, 60.0F, 60.0F, 16, 16, 280, 280, 400, 400);
    }
}
