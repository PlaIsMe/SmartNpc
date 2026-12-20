package com.pla.smart_npc.entity.ai;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/** The item handles the ray, contact cooldown, damage and animations. The NPC chooses when to use it. */
public final class SpearCombatAi {
    private SpearCombatAi() {}

    public static boolean isSpear(ItemStack stack) {
        return stack.is(ItemTags.SPEARS) && stack.has(DataComponents.KINETIC_WEAPON);
    }

    public static boolean using(PlayerNpcEntity npc, InteractionHand hand) {
        return npc.isUsingItem() && npc.getUsedItemHand() == hand && isSpear(npc.getUseItem());
    }

    public static void prime(PlayerNpcEntity npc, InteractionHand hand) {
        KineticWeapon weapon = npc.getItemInHand(hand).get(DataComponents.KINETIC_WEAPON);
        if (weapon == null || npc.isUsingItem()) return;
        npc.startUsingItem(hand);
        weapon.makeSound(npc);
    }

    public static AttackRange playerRange(AttackRange range) {
        // AttackRange otherwise halves both ends of a spear's reach for non-players.
        return new AttackRange(range.minReach(), range.maxReach(), range.minCreativeReach(), range.maxCreativeReach(), range.hitboxMargin(), 1.0F);
    }

    public static void aim(PlayerNpcEntity npc, LivingEntity target) {
        Vec3 delta = target.getBoundingBox().getCenter().subtract(npc.getEyePosition());
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        npc.setYHeadRot(yaw);
        npc.setYRot(yaw);
        npc.setXRot((float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())));
    }

    public static boolean stab(PlayerNpcEntity npc, EquipmentSlot slot, LivingEntity victim, float damage,
                               boolean hurt, boolean knockback, boolean dismount) {
        if (!(npc.level() instanceof ServerLevel level)) return false;
        ItemStack spear = npc.getItemBySlot(slot);
        if (npc.isUsingItem() && npc.getUsedItemHand().asEquipmentSlot() == slot) {
            // KineticWeapon already computed the material-specific damage. Recheck
            // its conditions at player speed thresholds (ordinary mobs use 0.2).
            KineticWeapon charge = spear.get(DataComponents.KINETIC_WEAPON);
            int elapsed = npc.getTicksUsingItem() - charge.delayTicks();
            double speed = npc.getLookAngle().dot(KineticWeapon.getMotion(npc));
            double closing = Math.max(0, speed - npc.getLookAngle().dot(KineticWeapon.getMotion(victim)));
            hurt &= charge.damageConditions().filter(c -> c.test(elapsed, speed, closing, 1)).isPresent();
            knockback &= charge.knockbackConditions().filter(c -> c.test(elapsed, speed, closing, 1)).isPresent();
            dismount &= charge.dismountConditions().filter(c -> c.test(elapsed, speed, closing, 1)).isPresent();
        }

        var source = spear.getDamageSource(npc);
        Vec3 before = victim.getDeltaMovement();
        float modifiedDamage = EnchantmentHelper.modifyDamage(level, spear, victim, source, damage);
        boolean damaged = hurt && victim.hurtServer(level, source, modifiedDamage);
        if (knockback) npc.applySpearKnockback(victim, source, before, modifiedDamage);
        boolean dismounted = dismount && victim.isPassenger() && !victim.is(EntityTypeTags.CANNOT_BE_DISMOUNTED_BY_ITEM_USAGE);
        if (dismounted) victim.stopRiding();
        if (!damaged && !knockback && !dismounted) return false;
        npc.setLastHurtMob(victim);
        // LivingEntity uses the main hand here, which would trigger Wind Burst
        // on the spear hit. Player.itemAttackInteraction passes the actual stack.
        boolean wear = spear.hurtEnemy(victim, npc);
        if (damaged) EnchantmentHelper.doPostAttackEffectsWithItemSource(level, victim, source, spear);
        var weapon = spear.get(DataComponents.WEAPON);
        if (wear && weapon != null) spear.hurtAndBreak(weapon.itemDamagePerAttack(), npc, slot);
        return true;
    }

    /** Return the next allowed attack tick, shared with other main-hand weapons. */
    public static int tick(PlayerNpcEntity npc, LivingEntity target, CombatMovementAi movement, int nextAttack) {
        ItemStack spear = npc.getMainHandItem();
        KineticWeapon charge = spear.get(DataComponents.KINETIC_WEAPON);
        double distance = npc.distanceTo(target);
        boolean visible = npc.getSensing().hasLineOfSight(target);
        if (using(npc, InteractionHand.MAIN_HAND)) {
            if (!visible || distance > 15 || distance < 2.2 || npc.wasRecentlyStabbed(target, charge.contactCooldownTicks())
                    || npc.getTicksUsingItem() >= charge.computeDamageUseDuration()) {
                npc.stopUsingItem();
                nextAttack = npc.tickCount + charge.contactCooldownTicks();
            }
        } else if (visible && distance >= 5 && distance <= 12 && npc.tickCount >= nextAttack) {
            prime(npc, InteractionHand.MAIN_HAND);
        }

        if (using(npc, InteractionHand.MAIN_HAND)) {
            npc.setCurrentAiDetail("charging spear");
            movement.tick(target, 2.0D, 1.0D, true);
            return nextAttack;
        }
        if (!visible || distance > 4.5) {
            movement.tick(target, 3.0D, 1.0D, true);
            return nextAttack;
        }

        // Keep closing against a runner. Holding four blocks here would deny
        // wind-charge launches and let the target outrun the next jab.
        Vec3 separation = target.position().subtract(npc.position()).multiply(1, 0, 1);
        boolean fleeing = separation.dot(target.getKnownSpeed()) > 0.1;
        if (fleeing && distance > 2.75) movement.tick(target, 2.5D, 1.0D, true);
        else movement.stop();
        aim(npc, target);
        // Make room for the tip without stepping off a ledge or into fluid.
        if (distance < (fleeing ? 2.3 : 3.5) && npc.onGround() && !npc.onClimbable() && npc.level() instanceof ServerLevel level) {
            Vec3 away = separation.normalize().scale(-1);
            if (PathNavigationAi.canStandAt(level, BlockPos.containing(npc.position().add(away)))) {
                npc.getMoveControl().strafe(-1, 0);
            }
        }
        var jab = spear.get(DataComponents.PIERCING_WEAPON);
        if (jab != null && npc.tickCount >= nextAttack && npc.getAttackRangeWith(spear).isInRange(npc, target.getBoundingBox(), 0)) {
            npc.setCurrentAiDetail("spear jab");
            nextAttack = npc.tickCount + VanillaMeleeAttackAi.weaponAttackIntervalTicks(spear);
            jab.attack(npc, EquipmentSlot.MAINHAND);
        }
        return nextAttack;
    }
}
