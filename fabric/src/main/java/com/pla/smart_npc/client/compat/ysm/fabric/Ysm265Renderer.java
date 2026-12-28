package com.pla.smart_npc.client.compat.ysm.fabric;

import com.elfmcys.yesstevemodel.oo0ooOoOO00ooO0OoOOoOoOo;
import com.elfmcys.yesstevemodel.O0o00oo000oo0OO0OoO0oo0o;
import com.elfmcys.yesstevemodel.o0oO0Oo00oOo00OOo00ooo0o;
import com.elfmcys.yesstevemodel.o00oo00oo0o0OOOO0OoO0OO0;
import com.elfmcys.yesstevemodel.oOOoOOOoooOoo0000oooo0Oo;
import com.elfmcys.yesstevemodel.O0O00O0000OoOooO0OO00Ooo;
import java.util.Optional;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.client.compat.YesSteveModelClientCompat;
import com.pla.smart_npc.client.compat.NpcDisplayPlayer;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/** Pinned to the released 2.6.5 Fabric 1.21.1 JAR; obfuscated symbols are its actual API. */
public final class Ysm265Renderer implements YesSteveModelClientCompat.Renderer {
    private final DisplayRenderer renderer;
    private final Map<PlayerNpcEntity, DisplayState> displays = new WeakHashMap<>();

    public Ysm265Renderer(EntityRendererProvider.Context context) {
        this.renderer = new DisplayRenderer(context);
    }

    @Override
    public boolean render(PlayerNpcEntity npc, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        // This is YSM's connection-synchronized cache. Never read its separate local-model registry.
        var serverModel = O0o00oo000oo0OO0OoO0oo0o.OO0ooo0OooOoO0OoO0ooOO0o(npc.getYsmModelId()).orElse(null);
        if (serverModel == null) {
            return false;
        }
        DisplayState display = this.displays.computeIfAbsent(npc, DisplayState::new);
        display.player.copyFrom(npc);
        if (!display.model.equals(npc.getYsmModelId()) || !display.texture.equals(npc.getYsmModelTexture())) {
            display.model = npc.getYsmModelId();
            display.texture = npc.getYsmModelTexture();
            display.animation.OO0ooo0OooOoO0OoO0ooOO0o(display.model, display.texture);
        }
        display.animation.Oo0Oooo0000o000Oo0OOooo0();
        // The YSM loader may still be preparing native resources. Its default-model fallback
        // must never be mistaken for the server's selected model.
        if (display.animation.OoOo0oOOo0o0o0ooOOoooooO() != serverModel
                || display.animation.Ooo0OOOOO00O0Oo0oo0OOOo0(partialTick) == null) {
            return false;
        }
        if (display.emoteSequence != npc.getYsmEmoteSequence() || !display.emote.equals(npc.getYsmEmote())) {
            display.animation.OOO0oO0O0OOO0Oo00OO0Ooo0();
            display.emote = npc.getYsmEmote();
            display.emoteSequence = npc.getYsmEmoteSequence();
            if (!display.emote.isEmpty()) {
                display.animation.oOoO0OOO000OooO0OoooOOO0(display.emote);
            }
        }
        // Call the animatable overload: the proxy is never added to the level or player list.
        this.renderer.OO0ooo0OooOoO0OoO0ooOO0o(display.animation, yaw, partialTick, poseStack, buffers, light);
        return true;
    }

    private static final class DisplayRenderer extends o0oO0Oo00oOo00OOo00ooo0o {
        private DisplayRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public boolean shouldShowName(Player player) {
            return false; // FakePlayerRenderer keeps the NPC's real name and inspector rules.
        }
    }

    private static final class DisplayState {
        private final DisplayPlayer player;
        private final oo0ooOoOO00ooO0OoOOoOoOo animation;
        private String model = "";
        private String texture = "";
        private String emote = "";
        private int emoteSequence = -1;

        private DisplayState(PlayerNpcEntity npc) {
            this.player = new DisplayPlayer(npc);
            this.animation = new oo0ooOoOO00ooO0OoOOoOoOo(this.player);
            // Expose the YSM animation capability on this display-only player.
            this.player.animation = this.animation;
        }
    }

    private static final class DisplayPlayer extends NpcDisplayPlayer implements o00oo00oo0o0OOOO0OoO0OO0 {
        private oo0ooOoOO00ooO0OoOOoOoOo animation;

        private DisplayPlayer(PlayerNpcEntity npc) {
            super(npc);
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> Optional<T> OO0ooo0OooOoO0OoO0ooOO0o(oOOoOOOoooOoo0000oooo0Oo<T> capability) {
            if (capability == O0O00O0000OoOooO0OO00Ooo.OO0ooo0OooOoO0OoO0ooOO0o && this.animation != null) {
                return Optional.of((T) this.animation);
            }
            return Optional.empty();
        }
    }
}
