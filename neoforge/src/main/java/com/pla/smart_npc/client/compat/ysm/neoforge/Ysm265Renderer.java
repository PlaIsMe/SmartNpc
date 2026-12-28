package com.pla.smart_npc.client.compat.ysm.neoforge;

import com.elfmcys.yesstevemodel.OoooO0OO0000O00oo0Oo00OO;
import com.elfmcys.yesstevemodel.oo0o0Oooo0OOO00OOo0OO000;
import com.elfmcys.yesstevemodel.Oo00o00OOooooO0OooooOooO;
import com.elfmcys.yesstevemodel.OOoOoO0o0o0o000OO0o0ooo0;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.compat.epicysm.EpicFightYsmPose;
import dev.architectury.platform.Platform;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.client.compat.YesSteveModelClientCompat;
import com.pla.smart_npc.client.compat.NpcDisplayPlayer;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.WeakHashMap;

/** Pinned to the released 2.6.5 NeoForge 1.21.1 JAR; obfuscated symbols are its actual API. */
public final class Ysm265Renderer implements YesSteveModelClientCompat.Renderer {
    private final DisplayRenderer renderer;
    private final Map<PlayerNpcEntity, DisplayState> displays = new WeakHashMap<>();

    public Ysm265Renderer(EntityRendererProvider.Context context) {
        this.renderer = new DisplayRenderer(context);
    }

    @Override
    public boolean render(PlayerNpcEntity npc, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        // This is YSM's connection-synchronized cache. Never read its separate local-model registry.
        var serverModel = oo0o0Oooo0OOO00OOo0OO000.oOo0OO0O0o000OO0O000oo0o(npc.getYsmModelId()).orElse(null);
        if (serverModel == null) {
            return false;
        }
        DisplayState display = this.displays.computeIfAbsent(npc, DisplayState::new);
        display.player.copyFrom(npc);
        if (!display.model.equals(npc.getYsmModelId()) || !display.texture.equals(npc.getYsmModelTexture())) {
            display.model = npc.getYsmModelId();
            display.texture = npc.getYsmModelTexture();
            display.animation.oOo0OO0O0o000OO0O000oo0o(display.model, display.texture);
        }
        display.animation.O0oo0O0O0O0oO0oooOOo00o0();
        // The YSM loader may still be preparing native resources. Its default-model fallback
        // must never be mistaken for the server's selected model.
        if (display.animation.oo0o0Oooo0OOO00OOo0OO000() != serverModel
                || display.animation.oOoo00O0o0oO0o0oO00OO0O0(partialTick) == null) {
            return false;
        }
        if (display.emoteSequence != npc.getYsmEmoteSequence() || !display.emote.equals(npc.getYsmEmote())) {
            display.animation.o00oO00o0Oo0oO0OoOO00OOO();
            display.emote = npc.getYsmEmote();
            display.emoteSequence = npc.getYsmEmoteSequence();
            if (!display.emote.isEmpty()) {
                display.animation.OoooO0OO0000O00oo0Oo00OO(display.emote);
            }
        }
        // Call the animatable overload: the proxy is never added to the level or player list.
        this.renderer.display = display;
        this.renderer.npc = npc;
        try {
            this.renderer.oOo0OO0O0o000OO0O000oo0o(display.animation, yaw, partialTick, poseStack, buffers, light);
        } finally {
            try {
                if (display.poseBridge != null) {
                    display.poseBridge.restore();
                }
            } finally {
                this.renderer.display = null;
                this.renderer.npc = null;
            }
        }
        return true;
    }

    /** Keeps Epic Fight classes out of YSM-only field and method signatures. */
    public interface PoseBridge {
        void apply(PlayerNpcEntity npc, OoooO0OO0000O00oo0Oo00OO animation, PoseStack poses, float partialTick);
        void restore();
    }

    private static final class DisplayRenderer extends Oo00o00OOooooO0OooooOooO {
        private DisplayState display;
        private PlayerNpcEntity npc;

        private DisplayRenderer(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public boolean shouldShowName(Player player) {
            return false; // FakePlayerRenderer keeps the NPC's real name and inspector rules.
        }

        @Override
        public void oOo0OO0O0o000OO0O000oo0o(OOoOoO0o0o0o000OO0o0ooo0 animation, PoseStack poses, float partialTick, MultiBufferSource buffers, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
            super.oOo0OO0O0o000OO0O000oo0o(animation, poses, partialTick, buffers, consumer, light, overlay, red, green, blue, alpha);
            // YSM has finished interpolating its frame here; bones have not yet been
            // consumed by the body or held-item layers. No buffer interception is needed.
            if (this.display == null || this.display.poseFailed || !Platform.isModLoaded("epicfight")) {
                return;
            }
            try {
                if (this.display.poseBridge == null) {
                    this.display.poseBridge = new EpicFightYsmPose();
                }
                this.display.poseBridge.apply(this.npc, this.display.animation, poses, partialTick);
            } catch (LinkageError | RuntimeException error) {
                if (this.display.poseBridge != null) {
                    this.display.poseBridge.restore();
                    this.display.poseBridge = null;
                }
                this.display.poseFailed = true;
                SmartNpc.LOGGER.warn("Smart NPC could not apply its Epic Fight pose to a YSM display; retaining YSM animation for this NPC.", error);
            }
        }
    }

    private static final class DisplayState {
        private final NpcDisplayPlayer player;
        private final OoooO0OO0000O00oo0Oo00OO animation;
        private String model = "";
        private String texture = "";
        private String emote = "";
        private int emoteSequence = -1;
        private PoseBridge poseBridge;
        private boolean poseFailed;

        private DisplayState(PlayerNpcEntity npc) {
            this.player = new NpcDisplayPlayer(npc);
            this.animation = new OoooO0OO0000O00oo0Oo00OO(this.player);
            // YSM resolves player animation through this attachment in the NeoForge release.
            this.player.setData(OoooO0OO0000O00oo0Oo00OO.oOo0OO0O0o000OO0O000oo0o, this.animation);
        }
    }
}
