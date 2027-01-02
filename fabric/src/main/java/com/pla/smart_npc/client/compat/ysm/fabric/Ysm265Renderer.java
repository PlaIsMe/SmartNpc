package com.pla.smart_npc.client.compat.ysm.fabric;

import com.elfmcys.yesstevemodel.ooO0OOoo0o0OoO00oOO0o0o0;
import com.elfmcys.yesstevemodel.Oo0OOOo00Oo00000o0oOoOoo;
import com.elfmcys.yesstevemodel.O0OO00OO0ooo0OO00OOoO0O0;
import com.mojang.blaze3d.vertex.PoseStack;
import com.pla.smart_npc.client.compat.YesSteveModelClientCompat;
import com.pla.smart_npc.client.compat.NpcDisplayPlayer;
import com.pla.smart_npc.compat.ysm.YsmBaseModels;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.player.Player;
import com.elfmcys.yesstevemodel.Oo0O0ooOo0O00o0OO0OO0O00;
import com.elfmcys.yesstevemodel.O0Oo000000o0OO0OOoooOoo0;
import com.elfmcys.yesstevemodel.OOOOo00O0OOOOooO0o00OooO;
import java.util.Optional;

import java.util.Map;
import java.util.HashMap;
import java.util.WeakHashMap;

/** Pinned to the released 2.6.5 Fabric 1.20.1 JAR; obfuscated symbols are its actual API. */
public final class Ysm265Renderer implements YesSteveModelClientCompat.Renderer {
    private final DisplayRenderer renderer;
    private final Map<PlayerNpcEntity, DisplayState> displays = new WeakHashMap<>();

    /** Model ID and default texture from the same synchronized registry used by render(). */
    static Map<String, String> previewTextures() {
        Map<String, String> textures = new HashMap<>();
        Oo0OOOo00Oo00000o0oOoOoo.OoooO000OO0OoO0o0o0ooooO().forEach((id, model) -> {
            var rig = model.OoOo0OooO0OOO0Oo00000o00();
            if (rig != null && rig.O00oOOOo0ooOoo0o00o00OoO() != null) textures.put(id, rig.O00oOOOo0ooOoo0o00o00OoO());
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
        var serverModel = Oo0OOOo00Oo00000o0oOoOoo.OoOo0OooO0OOO0Oo00000o00(modelId).orElse(null);
        if (serverModel == null) {
            return false;
        }
        String texture = npc.getYsmModelTexture();
        if (!modelId.equals(npc.getYsmModelId())) {
            var rig = serverModel.OoOo0OooO0OOO0Oo00000o00();
            if (rig == null || rig.O00oOOOo0ooOoo0o00o00OoO() == null) return false;
            texture = rig.O00oOOOo0ooOoo0o00o00OoO();
        }
        DisplayState display = this.displays.computeIfAbsent(npc, DisplayState::new);
        display.player.copyFrom(npc);
        if (!display.model.equals(modelId) || !display.texture.equals(texture)) {
            display.model = modelId;
            display.texture = texture;
            display.animation.OoOo0OooO0OOO0Oo00000o00(display.model, display.texture);
        }
        display.animation.OO0OO0oOO0oOoOo0o0ooOo0o();
        // The YSM loader may still be preparing native resources. Its default-model fallback
        // must never be mistaken for the server's selected model.
        if (display.animation.OoOOo0OOoooO00o00o0ooO0o() != serverModel
                || display.animation.OoooO000OO0OoO0o0o0ooooO(partialTick) == null) {
            return false;
        }
        if (display.emoteSequence != npc.getYsmEmoteSequence() || !display.emote.equals(npc.getYsmEmote())) {
            display.animation.oOOOO0O0OOoo000O0ooo0OOO();
            display.emote = npc.getYsmEmote();
            display.emoteSequence = npc.getYsmEmoteSequence();
            if (!display.emote.isEmpty()) {
                display.animation.OO0OOo0o0oOOOOoOO00O0o0O(display.emote);
            }
        }
        // Call the animatable overload: the proxy is never added to the level or player list.
        // The animatable overload otherwise uses the rig's bundled example texture.
        var skin = YsmBaseModels.isBaseModel(display.model) ? display.player.getSkinTextureLocation() : null;
        this.renderer.OoOo0OooO0OOO0Oo00000o00(display.animation, skin, yaw, partialTick, poseStack, buffers, light);
        return true;
    }

    private static final class DisplayRenderer extends O0OO00OO0ooo0OO00OOoO0O0 {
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
        private final ooO0OOoo0o0OoO00oOO0o0o0 animation;
        private String model = "";
        private String texture = "";
        private String emote = "";
        private int emoteSequence = -1;

        private DisplayState(PlayerNpcEntity npc) {
            this.player = new DisplayPlayer(npc);
            this.animation = new ooO0OOoo0o0OoO00oOO0o0o0(this.player);
            this.player.animation = this.animation;
        }
    }

    private static final class DisplayPlayer extends NpcDisplayPlayer implements OOOOo00O0OOOOooO0o00OooO {
        private ooO0OOoo0o0OoO00oOO0o0o0 animation;

        private DisplayPlayer(PlayerNpcEntity npc) {
            super(npc);
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T> Optional<T> OoOo0OooO0OOO0Oo00000o00(Oo0O0ooOo0O00o0OO0OO0O00<T> capability) {
            // The display proxy exposes only YSM's player-animation attachment.
            if (capability == O0Oo000000o0OO0OOoooOoo0.OoOo0OooO0OOO0Oo00000o00 && this.animation != null) {
                return Optional.of((T) this.animation);
            }
            return Optional.empty();
        }
    }
}
