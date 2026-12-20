package com.pla.smart_npc.entity.ai;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/** The player attack path invokes item hooks that Mob.doHurtTarget skips in 1.21.1. */
public final class MaceCombatAi {
    private MaceCombatAi() {}

    public static boolean throwCharge(ServerLevel level, PlayerNpcEntity npc) {
        ItemStack held = npc.getMainHandItem();
        if (!held.is(Items.WIND_CHARGE) || !npc.onGround()) return false;
        WindCharge charge = new WindCharge(level, npc.getX(), npc.getEyeY(), npc.getZ(), Vec3.ZERO);
        charge.setOwner(npc);
        charge.shootFromRotation(npc, 90, npc.getYRot(), 0, 1.5F, 1);
        if (!level.addFreshEntity(charge)) return false;
        held.shrink(1);
        npc.swing(InteractionHand.MAIN_HAND, true);
        level.playSound(null, npc.getX(), npc.getY(), npc.getZ(), SoundEvents.WIND_CHARGE_THROW,
                npc.getSoundSource(), 0.5F, 0.4F / (npc.getRandom().nextFloat() * 0.4F + 0.8F));
        return true;
    }

    public static boolean smash(ServerLevel level, PlayerNpcEntity npc, LivingEntity target) {
        ItemStack mace = npc.getMainHandItem();
        if (!mace.is(Items.MACE) || !MaceItem.canSmashAttack(npc) || npc.getDeltaMovement().y >= 0
                || npc.distanceToSqr(target) > 9 || !npc.hasLineOfSight(target) || !npc.getElytraFlight().validEnemy(target)) {
            return false;
        }

        var source = npc.damageSources().mobAttack(npc);
        float base = (float) npc.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float damage = EnchantmentHelper.modifyDamage(level, mace, target, source, base)
                + mace.getItem().getAttackDamageBonus(target, base, source);
        npc.triggerMainHandAttackAnimation();
        npc.swing(InteractionHand.MAIN_HAND, true);
        if (!target.hurt(source, damage)) return false;

        // MaceItem.hurtEnemy only arrests the fall and produces the shockwave for ServerPlayer.
        npc.setDeltaMovement(npc.getDeltaMovement().with(Direction.Axis.Y, 0.01));
        impact(level, npc, target);
        // Wind Burst tests fall distance here, before postHurtEnemy resets it and wears the mace.
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        mace.getItem().postHurtEnemy(mace, target, npc);
        npc.setLastHurtMob(target);
        npc.markCombatProgress();
        return true;
    }

    private static void impact(ServerLevel level, PlayerNpcEntity npc, LivingEntity target) {
        boolean heavy = npc.fallDistance > 5;
        var sound = !target.onGround() ? SoundEvents.MACE_SMASH_AIR
                : heavy ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND;
        level.playSound(null, npc.blockPosition(), sound, npc.getSoundSource(), 1, 1);
        level.levelEvent(2013, target.getOnPos(), 750);
        for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(3.5))) {
            if (other == npc || other == target || other.isSpectator() || npc.isAlliedTo(other)
                    || other instanceof TamableAnimal pet && pet.isOwnedBy(npc)
                    || other instanceof ArmorStand stand && stand.isMarker()) continue;
            Vec3 away = other.position().subtract(target.position());
            double power = (3.5 - away.length()) * (heavy ? 1.4 : 0.7) * (1 - other.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            if (power <= 0) continue;
            Vec3 push = away.normalize().scale(power);
            other.push(push.x, 0.7, push.z);
            if (other instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }
    }
}
