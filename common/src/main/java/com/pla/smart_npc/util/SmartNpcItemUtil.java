package com.pla.smart_npc.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.core.Holder;
import com.pla.smart_npc.platform.NpcPlatform;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

/** Item-category helpers for item types that became data-driven in recent Minecraft versions. */
public final class SmartNpcItemUtil {
    private SmartNpcItemUtil() {
    }

    private static double attribute(ItemStack stack, Holder<Attribute> attribute, double base, EquipmentSlot slot) {
        double value = base;
        for (var entry : NpcPlatform.itemAttributes(stack).modifiers()) {
            if (!entry.attribute().equals(attribute) || !entry.slot().test(slot)) continue;
            double amount = entry.modifier().amount();
            value += switch (entry.modifier().operation()) {
                case ADD_VALUE -> amount;
                case ADD_MULTIPLIED_BASE -> amount * base;
                case ADD_MULTIPLIED_TOTAL -> amount * value;
            };
        }
        return value;
    }

    public static double attackDamage(ItemStack stack) {
        return attribute(stack, Attributes.ATTACK_DAMAGE, 0.0D, EquipmentSlot.MAINHAND);
    }

    public static double armorScore(ItemStack stack) {
        return armor(stack) * 3.0D + toughness(stack) * 1.5D;
    }

    public static double armor(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null) {
            return 0.0D;
        }
        EquipmentSlot slot = equippable.slot();
        return attribute(stack, Attributes.ARMOR, 0.0D, slot);
    }

    public static double toughness(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        if (equippable == null) {
            return 0.0D;
        }
        return attribute(stack, Attributes.ARMOR_TOUGHNESS, 0.0D, equippable.slot());
    }

    public static boolean isArmor(ItemStack stack) {
        return armorScore(stack) > 0.0D;
    }
}
