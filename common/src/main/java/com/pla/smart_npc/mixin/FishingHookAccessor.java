package com.pla.smart_npc.mixin;

import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Only used on a display player's unspawned hook. */
@Mixin(FishingHook.class)
public interface FishingHookAccessor {
    @Accessor("biting")
    void smartNpc$setBiting(boolean biting);
}
