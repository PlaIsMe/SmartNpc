package com.pla.smart_npc.client.compat.ysm.forge;

import com.elfmcys.yesstevemodel.O0OooOo0oOOoOoOoOooO000o;
import com.elfmcys.yesstevemodel.o0OOO0o0o0OOo000oO00o00O;
import com.elfmcys.yesstevemodel.o0OooO00ooo0OO000O0OoOoO;
import com.elfmcys.yesstevemodel.o0ooO0o0ooo000OOO0o0oo0o;
import com.elfmcys.yesstevemodel.oo0OooOO0oOoOoOoo00oO000;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.compat.epicysm.EpicFightYsmPose;
import com.pla.smart_npc.client.compat.YesSteveModelClientCompat;
import com.pla.smart_npc.client.compat.NpcDisplayPlayer;
import com.pla.smart_npc.compat.ysm.YsmBaseModels;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import dev.architectury.platform.Platform;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.HashMap;
import java.util.WeakHashMap;

/** Pinned to the released 2.6.5 Forge 1.20.1 JAR; obfuscated symbols are its actual API. */
public final class Ysm265Renderer implements YesSteveModelClientCompat.Renderer {
    private final DisplayRenderer renderer;
    private final Map<PlayerNpcEntity, DisplayState> displays = new WeakHashMap<>();

    /** Model ID and default texture from the same synchronized registry used by render(). */
    static Map<String, String> previewTextures() {
        Map<String, String> textures = new HashMap<>();
        o0OooO00ooo0OO000O0OoOoO.o0OOooo0o0OO00OoOOOo0o0O().forEach((id, model) -> {
            var rig = model.Oo0Oo0o00O00Oo0OOoOOoooo();
            if (rig != null && rig.Oo00o0OooOOo0ooOoo0oO0o0() != null) textures.put(id, rig.Oo00o0OooOOo0ooOoo0oO0o0());
        });
        return textures;
    }

    public Ysm265Renderer(EntityRendererProvider.Context context) {
        this.renderer = new DisplayRenderer(context);
    }

    @Override
    public boolean render(PlayerNpcEntity npc, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        // This is YSM's connection-synchronized cache. Never read its separate local-model registry.
        String modelId = YesSteveModelClientCompat.displayModelId(npc);
        var serverModel = o0OooO00ooo0OO000O0OoOoO.Oo0Oo0o00O00Oo0OOoOOoooo(modelId).orElse(null);
        if (serverModel == null) {
            return false;
        }
        String texture = npc.getYsmModelTexture();
        if (!modelId.equals(npc.getYsmModelId())) {
            var rig = serverModel.Oo0Oo0o00O00Oo0OOoOOoooo();
            if (rig == null || rig.Oo00o0OooOOo0ooOoo0oO0o0() == null) return false;
            texture = rig.Oo00o0OooOOo0ooOoo0oO0o0();
        }
        DisplayState display = this.displays.computeIfAbsent(npc, DisplayState::new);
        display.player.copyFrom(npc);
        if (!display.model.equals(modelId) || !display.texture.equals(texture)) {
            display.model = modelId;
            display.texture = texture;
            display.animation.Oo0Oo0o00O00Oo0OOoOOoooo(display.model, display.texture);
        }
        display.animation.oOo0o0000OOOO0OooooO00oo();
        // The YSM loader may still be preparing native resources. Its default-model fallback
        // must never be mistaken for the server's selected model.
        if (display.animation.O0ooooOO0oOo000O0Oo00OOO() != serverModel
                || display.animation.o0OOooo0o0OO00OoOOOo0o0O(partialTick) == null) {
            return false;
        }
        if (display.emoteSequence != npc.getYsmEmoteSequence() || !display.emote.equals(npc.getYsmEmote())) {
            display.animation.oo00O0OoO0o00000O0o000oo();
            display.emote = npc.getYsmEmote();
            display.emoteSequence = npc.getYsmEmoteSequence();
            if (!display.emote.isEmpty()) {
                display.animation.oo0OoO00oOoo000O0000o0oo(display.emote);
            }
        }
        // Call the animatable overload: the proxy is never added to the level or player list.
        this.renderer.display = display;
        this.renderer.npc = npc;
        try {
            // The animatable overload otherwise uses the rig's bundled example texture.
            var skin = YsmBaseModels.isBaseModel(display.model) ? display.player.getSkinTextureLocation() : null;
            this.renderer.Oo0Oo0o00O00Oo0OOoOOoooo(display.animation, skin, yaw, partialTick, poseStack, buffers, light);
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
        void apply(PlayerNpcEntity npc, o0OOO0o0o0OOo000oO00o00O animation, PoseStack poses, float partialTick);
        void restore();
    }

    private static final class DisplayRenderer extends o0ooO0o0ooo000OOO0o0oo0o {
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
        public void Oo0Oo0o00O00Oo0OOoOOoooo(oo0OooOO0oOoOoOoo00oO000 animation, PoseStack poses, float partialTick, MultiBufferSource buffers, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
            super.Oo0Oo0o00O00Oo0OOoOOoooo(animation, poses, partialTick, buffers, consumer, light, overlay, red, green, blue, alpha);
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
        private final DisplayPlayer player;
        private final o0OOO0o0o0OOo000oO00o00O animation;
        private String model = "";
        private String texture = "";
        private String emote = "";
        private int emoteSequence = -1;
        private PoseBridge poseBridge;
        private boolean poseFailed;

        private DisplayState(PlayerNpcEntity npc) {
            this.player = new DisplayPlayer(npc);
            this.animation = new o0OOO0o0o0OOo000oO00o00O(this.player);
            this.player.animation = LazyOptional.of(() -> this.animation);
        }
    }

    private static final class DisplayPlayer extends NpcDisplayPlayer {
        private LazyOptional<o0OOO0o0o0OOo000oO00o00O> animation = LazyOptional.empty();

        private DisplayPlayer(PlayerNpcEntity npc) {
            super(npc);
        }

        @Override
        public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> capability, @Nullable Direction side) {
            // A display proxy must not acquire another mod's player combat renderer. Expose
            // only YSM's animation capability; it has no gameplay or inventory ownership.
            if (capability == O0OooOo0oOOoOoOoOooO000o.Oo0Oo0o00O00Oo0OOoOOoooo && this.animation != null) {
                return this.animation.cast();
            }
            return LazyOptional.empty();
        }
    }
}
