package com.pla.smart_npc.entity.ai;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/** Applies the vanilla mace item hooks around a successful NPC smash. */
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

        var source = mace.getDamageSource(npc, () -> npc.damageSources().mobAttack(npc));
        float base = (float) npc.getAttributeValue(Attributes.ATTACK_DAMAGE);
        float damage = EnchantmentHelper.modifyDamage(level, mace, target, source, base)
                + mace.getItem().getAttackDamageBonus(target, base, source);
        npc.triggerMainHandAttackAnimation();
        npc.swing(InteractionHand.MAIN_HAND, true);
        if (!target.hurtServer(level, source, damage)) return false;

        mace.hurtEnemy(target, npc);
        // Wind Burst tests fall distance here, before postHurtEnemy resets it and wears the mace.
        EnchantmentHelper.doPostAttackEffects(level, target, source);
        mace.postHurtEnemy(target, npc);
        npc.setLastHurtMob(target);
        npc.markCombatProgress();
        return true;
    }

}
