package com.pla.smart_npc.client.gui.config;

import com.mojang.authlib.Agent;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.GameProfileRepository;
import com.mojang.authlib.ProfileLookupCallback;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pla.smart_npc.SmartNpc;
import com.pla.smart_npc.client.compat.ysm.YsmRendererFactory;
import com.pla.smart_npc.client.renderer.FakePlayerTextureUtils;
import com.pla.smart_npc.client.renderer.LocalSkinTextures;
import com.pla.smart_npc.compat.YesSteveModelCompat;
import com.pla.smart_npc.compat.ysm.YsmBaseModels;
import com.pla.smart_npc.compat.ysm.YsmModelFileIndex;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.config.LocalNpcSkin;
import com.pla.smart_npc.init.SmartNpcModEntities;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/** Shared by the grid and its editor. No world insertion, name reservation or gameplay ticks. */
public final class NpcPreviews {
    private static Consumer<PlayerNpcEntity> idleAnimator;

    public static void registerIdleAnimator(Consumer<PlayerNpcEntity> animator) {
        idleAnimator = animator;
    }

    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private final Minecraft client = Minecraft.getInstance();
    private final GameProfileRepository profiles = new YggdrasilAuthenticationService(client.getProxy()).createProfileRepository();
    private final Map<String, Preview> cache = new LinkedHashMap<>(64, 0.75F, true);
    private final long started = Util.getMillis();
    private int pending;
    private PlayerModel<PlayerNpcEntity> wide, slim;
    private Map<String, String> textures = Map.of(), filenames = Map.of();
    private long refreshAt;
    private boolean registryFailed;

    private static final class Preview {
        final long created = Util.getMillis();
        GameProfile profile;
        ResourceLocation texture;
        PreviewNpc npc;
        boolean requested;
        boolean resolved;
        boolean hasSkin;
        boolean failed;

        Preview(String skin) {
            profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID(skin), skin);
            texture = DefaultPlayerSkin.getDefaultSkin(profile.getId());
        }
    }

    Component status(String skin, String model, LocalNpcSkin localSkin) {
        if (localSkin != null && LocalSkinTextures.texture(localSkin) == null) {
            return OceanScreen.tr(LocalSkinTextures.isLoading(localSkin) ? "local_skin_loading" : "local_skin_unavailable");
        }
        if (!USERNAME.matcher(skin).matches()) return Component.empty();
        Preview preview = cache.get(skin.toLowerCase(Locale.ROOT));
        if (preview == null) return Component.empty();
        if (localSkin == null && !preview.resolved) return OceanScreen.tr("loading");
        if (model != null) {
            if (client.level == null) return OceanScreen.tr("world_needed");
            if (preview.npc == null || !preview.npc.isYsmActive() || YsmBaseModels.isBaseModel(preview.npc.getYsmModelId())) {
                return OceanScreen.tr("missing_model");
            }
        }
        return localSkin != null || preview.hasSkin ? Component.empty() : OceanScreen.tr("fallback");
    }

    void draw(GuiGraphics g, String skin, String model, LocalNpcSkin localSkin, int x, int feet, int height, float hover) {
        if (height < 8) return;
        long now = Util.getMillis();
        boolean valid = USERNAME.matcher(skin).matches();
        String key = valid ? skin.toLowerCase(Locale.ROOT) : "";
        Preview preview = cache.computeIfAbsent(key, ignored -> new Preview(valid ? skin : "Steve"));
        if (cache.size() > 128) cache.remove(cache.keySet().iterator().next());
        ResourceLocation localTexture = LocalSkinTextures.texture(localSkin);
        if (localTexture == null && valid && !preview.requested && pending < 3 && now - preview.created >= 350) {
            request(preview, skin);
        }
        float ticks = (now - started) / 50.0F + Math.floorMod(key.hashCode(), 80);
        float yaw = 22.0F - 36.0F * hover;
        boolean narrow = localTexture != null ? localSkin.slim()
                : FakePlayerTextureUtils.getPlayerSkinType(preview.profile) == FakePlayerTextureUtils.SkinType.SLIM;
        float scale = height / 2.0F;
        g.flush();
        PoseStack poses = new PoseStack();
        poses.last().pose().set(g.pose().last().pose());
        poses.last().normal().set(g.pose().last().normal());
        poses.translate(x, feet, 80);
        poses.mulPoseMatrix(new Matrix4f().scaling(scale, scale, -scale));
        poses.mulPose(Axis.ZP.rotationDegrees(180));
        Lighting.setupForEntityInInventory();
        try {
            if (client.level != null && !preview.failed) {
                try {
                    renderNpc(g, poses, preview, model, localSkin, narrow, yaw, ticks, now);
                    return;
                } catch (RuntimeException | LinkageError error) {
                    preview.failed = true;
                    SmartNpc.LOGGER.warn("Falling back to the skin preview for {}", skin, error);
                }
            }
            renderSkin(g, poses, localTexture != null ? localTexture : preview.texture, narrow, yaw, ticks);
        } finally {
            g.flush();
            Lighting.setupFor3DItems();
        }
    }

    private void request(Preview preview, String skin) {
        preview.requested = true;
        pending++;
        CompletableFuture.supplyAsync(() -> {
            class Lookup implements ProfileLookupCallback {
                GameProfile result;
                public void onProfileLookupSucceeded(GameProfile profile) { result = profile; }
                public void onProfileLookupFailed(GameProfile profile, Exception error) {
                    SmartNpc.LOGGER.debug("No preview profile for {}", skin, error);
                }
            }
            Lookup lookup = new Lookup();
            profiles.findProfilesByNames(new String[]{skin}, Agent.MINECRAFT, lookup);
            return lookup.result == null ? null : client.getMinecraftSessionService().fillProfileProperties(lookup.result, false);
        }, Util.ioPool()).whenCompleteAsync((profile, error) -> {
            pending--;
            preview.resolved = true;
            if (error != null) SmartNpc.LOGGER.debug("Skin lookup failed for {}", skin, error);
            if (profile == null || !profile.isComplete()) return;
            var manager = client.getSkinManager();
            var texture = manager.getInsecureSkinInformation(profile).get(MinecraftProfileTexture.Type.SKIN);
            preview.profile = profile;
            preview.hasSkin = texture != null;
            preview.texture = texture == null ? DefaultPlayerSkin.getDefaultSkin(profile.getId())
                    : manager.registerTexture(texture, MinecraftProfileTexture.Type.SKIN);
            if (preview.npc != null) preview.npc.setProfile(profile);
        }, client);
    }

    private void renderNpc(GuiGraphics g, PoseStack poses, Preview preview, String model, LocalNpcSkin localSkin, boolean narrow, float yaw, float ticks, long now) {
        if (preview.npc == null || preview.npc.level() != client.level) {
            preview.npc = new PreviewNpc(client.level);
            preview.npc.setCustomNameVisible(false);
            preview.npc.setProfile(preview.profile);
            preview.npc.setOnGround(true);
        }
        preview.npc.skin = localSkin;
        PlayerNpcEntity npc = preview.npc;
        int previousTick = npc.tickCount;
        npc.tickCount = (int) ticks;
        npc.yBodyRotO = npc.yBodyRot = npc.yRotO = 180 + yaw;
        npc.setYRot(180 + yaw);
        npc.yHeadRotO = npc.yHeadRot = 180 + yaw * 0.6F;
        chooseModel(npc, model, narrow, now);
        if (idleAnimator != null && previousTick != npc.tickCount) {
            try {
                idleAnimator.accept(npc);
            } catch (RuntimeException | LinkageError error) {
                SmartNpc.LOGGER.warn("Could not advance the optional NPC preview animation", error);
                idleAnimator = null;
            }
        }
        PoseStack isolated = new PoseStack();
        isolated.last().pose().set(poses.last().pose());
        isolated.last().normal().set(poses.last().normal());
        client.getEntityRenderDispatcher().getRenderer(npc).render(npc, npc.getYRot(), ticks - npc.tickCount, isolated, g.bufferSource(), LightTexture.FULL_BRIGHT);
    }

    private void chooseModel(PlayerNpcEntity npc, String model, boolean narrow, long now) {
        if (now >= refreshAt && !registryFailed) {
            refreshAt = now + 1500;
            try {
                textures = YesSteveModelCompat.isEnabled() ? YsmRendererFactory.previewTextures() : Map.of();
                filenames = YsmModelFileIndex.build(textures.keySet());
            } catch (LinkageError | RuntimeException error) {
                registryFailed = true;
                textures = Map.of();
                SmartNpc.LOGGER.warn("YSM preview models unavailable", error);
            }
        }
        String base = narrow ? YsmBaseModels.ALEX : YsmBaseModels.STEVE;
        String id = model == null ? base : filenames.get(model);
        if (id == null || id.isBlank()) id = base;
        String texture = textures.get(id);
        if (texture != null) npc.setYsmModel(id, texture);
        if (npc.isYsmActive() != (texture != null)) npc.setYsmActive(texture != null);
    }

    private static final class PreviewNpc extends PlayerNpcEntity {
        private LocalNpcSkin skin;

        PreviewNpc(ClientLevel level) {
            super(SmartNpcModEntities.PLAYER_NPC.get(), level);
        }

        @Override
        public LocalNpcSkin getLocalSkin() {
            return skin;
        }
    }

    /** No ClientLevel or synchronized model registry exists on the title screen. */
    private void renderSkin(GuiGraphics g, PoseStack poses, ResourceLocation texture, boolean narrow, float yaw, float ticks) {
        if (wide == null) {
            wide = new PlayerModel<>(client.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
            slim = new PlayerModel<>(client.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
        }
        PlayerModel<PlayerNpcEntity> player = narrow ? slim : wide;
        player.young = false;
        player.head.yRot = -yaw * 0.007F;
        player.hat.copyFrom(player.head);
        player.leftArm.resetPose();
        player.rightArm.resetPose();
        AnimationUtils.bobArms(player.rightArm, player.leftArm, ticks);
        player.leftSleeve.copyFrom(player.leftArm);
        player.rightSleeve.copyFrom(player.rightArm);
        poses.mulPose(Axis.YP.rotationDegrees(-yaw));
        poses.scale(-1, -1, 1);
        poses.translate(0, -1.5, 0);
        player.renderToBuffer(poses, g.bufferSource().getBuffer(RenderType.entityTranslucent(texture)),
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
    }
}
