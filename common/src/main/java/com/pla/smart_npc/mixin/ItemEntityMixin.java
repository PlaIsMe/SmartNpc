package com.pla.smart_npc.mixin;

import com.pla.smart_npc.ai.GiftDrop;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.UUID;

@Mixin(ItemEntity.class)
public abstract class ItemEntityMixin implements GiftDrop {
    @Shadow private UUID target;

    @Override
    public UUID smartNpc$giftTarget() {
        ItemEntity item = (ItemEntity) (Object) this;
        return item.entityTags().contains(TAG) ? target : null;
    }

    // Uncollected gifts become ordinary loot after five seconds, including across chunk saves.
    @Inject(method = "tick", at = @At("HEAD"))
    private void smartNpc$releaseGift(CallbackInfo ci) {
        ItemEntity item = (ItemEntity) (Object) this;
        if (item.getAge() >= 100 && item.removeTag(TAG)) item.setTarget(null);
    }
}
