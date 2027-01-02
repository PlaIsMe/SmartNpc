package com.pla.smart_npc.compat.epicfight;

import com.pla.smart_npc.client.gui.config.NpcPreviews;
import com.pla.smart_npc.init.SmartNpcModEntities;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import yesman.epicfight.api.client.forgeevent.PatchedRenderersEvent;
import yesman.epicfight.api.client.model.Meshes;
import yesman.epicfight.client.renderer.patched.entity.PHumanoidRenderer;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

public class EpicFightSmartNpcPatchedRenderer {
    @SubscribeEvent
    public static void onPatchedRenderer(PatchedRenderersEvent.Add add) {
        // A roster preview isn't in the level tick list. Advance only the idle animation.
        NpcPreviews.registerIdleAnimator(npc -> {
            LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(npc, LivingEntityPatch.class);
            if (patch != null && patch.getAnimator() != null) patch.getAnimator().tick();
        });
        add.addPatchedEntityRenderer(SmartNpcModEntities.PLAYER_NPC.get(),
                (entitytype) -> (new PHumanoidRenderer<>(Meshes.BIPED, add.getContext(), entitytype))
                        .initLayerLast(add.getContext(), entitytype));
    }
}
