package com.pla.smart_npc.ai;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;

import java.util.UUID;

/** Vanilla checks the target on player touch. NPCs also collect through several mob pickup paths. */
public interface GiftDrop {
    String TAG = "smart_npc:gift";
    UUID smartNpc$giftTarget();

    static boolean reservedForOther(ItemEntity item, Entity collector) {
        UUID target = ((GiftDrop) item).smartNpc$giftTarget();
        return target != null && !target.equals(collector.getUUID());
    }
}
