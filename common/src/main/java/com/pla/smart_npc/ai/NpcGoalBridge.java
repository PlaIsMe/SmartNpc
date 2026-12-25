package com.pla.smart_npc.ai;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.ai.ResourceAi;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

/** Short, session-owned requests; existing work goals keep all their normal safety checks. */
public final class NpcGoalBridge {
    public record Order(AiAction.Type type, UUID player, String item, int targetCount, int issuedAt, int expiresAt) {
        public boolean work() { return type == AiAction.Type.GATHER_ITEM || type == AiAction.Type.MINE_RESOURCE; }
        public boolean stone() { return "minecraft:stone".equals(item) || "minecraft:cobblestone".equals(item); }
    }
    private NpcGoalBridge() {}
    public static Order order(PlayerNpcEntity npc) {
        AiChatService service = AiChatService.get(npc.getServer());
        return service == null ? null : service.order(npc.getUUID());
    }
    public static boolean hasWork(PlayerNpcEntity npc) {
        Order order = order(npc);
        return order != null && order.work();
    }
    public static boolean pausesWork(PlayerNpcEntity npc) {
        Order order = order(npc);
        return order != null && order.type() == AiAction.Type.STOP_CURRENT_GOAL;
    }
    public static boolean blocksFollowing(PlayerNpcEntity npc) { return order(npc) != null; }
    public static boolean needsOre(PlayerNpcEntity npc) {
        Order order = order(npc);
        return order != null && order.type() == AiAction.Type.MINE_RESOURCE && !order.stone() && count(npc, order.item()) < order.targetCount();
    }
    public static boolean needsStone(PlayerNpcEntity npc) {
        Order order = order(npc);
        return order != null && order.stone() && workCount(npc, order.item()) < order.targetCount();
    }
    public static boolean acceptsStone(PlayerNpcEntity npc, BlockState state) {
        Order order = order(npc);
        return order == null || !order.stone() || state.is(net.minecraft.world.level.block.Blocks.STONE)
                || state.is(net.minecraft.world.level.block.Blocks.COBBLESTONE);
    }
    static int workCount(PlayerNpcEntity npc, String item) {
        // Normal pickaxes drop cobblestone. Silk Touch can return stone itself.
        return count(npc, item) + ("minecraft:stone".equals(item) ? count(npc, "minecraft:cobblestone") : 0);
    }
    public static boolean needsLogs(PlayerNpcEntity npc) {
        Order order = order(npc);
        return order != null && order.type() == AiAction.Type.GATHER_ITEM && count(npc, order.item()) < order.targetCount();
    }
    public static boolean acceptsLog(PlayerNpcEntity npc, BlockState state) {
        Order order = order(npc);
        return order == null || order.type() != AiAction.Type.GATHER_ITEM
                || BuiltInRegistries.ITEM.getKey(state.getBlock().asItem()).toString().equals(order.item());
    }
    public static boolean acceptsOre(PlayerNpcEntity npc, BlockState state) {
        Order order = order(npc);
        if (order == null || order.type() != AiAction.Type.MINE_RESOURCE) return true;
        String ore = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        String resource = order.item().substring("minecraft:".length()).replace("raw_", "");
        return ore.equals(resource + "_ore") || ore.equals("deepslate_" + resource + "_ore");
    }
    public static int count(PlayerNpcEntity npc, String item) {
        int result = 0;
        for (int slot = 0; slot < npc.getInventory().getContainerSize(); slot++) {
            ItemStack stack = npc.getInventory().getItem(slot);
            if (BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals(item)) result += stack.getCount();
        }
        return result;
    }
    /** Namespaced selectors are exact; bare words match registry paths, including modded items. */
    public static List<String> giftCandidates(PlayerNpcEntity npc, AiAction action, AiConfig config) {
        List<String> candidates = new ArrayList<>();
        String query = action.item();
        if (query == null || !query.matches("(?:[a-z0-9_.-]+:)?[a-z0-9_./-]+") || action.count() < 0 || action.count() > config.maxGiftCount) return candidates;
        for (int slot = 0; slot < npc.getInventory().getContainerSize(); slot++) {
            ItemStack stack = npc.getInventory().getItem(slot);
            if (stack.isEmpty()) continue;
            Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            String item = id.toString();
            if (query.contains(":") ? !item.equals(query) : !id.getPath().contains(query)) continue;
            if (!(config.giftItems.contains("*") || config.giftItems.contains(item)) || candidates.contains(item)) continue;
            if (count(npc, item) >= Math.max(1, action.count())) candidates.add(item);
        }
        return candidates;
    }
    /** Resolve a request to one exact carried ID before travel or transfer. */
    static AiAction resolveGift(PlayerNpcEntity npc, AiAction request, AiConfig config) {
        String key = request.item();
        if (request.count() < 1 || request.count() > config.maxGiftCount) return null;
        boolean wood = key.equals("wood");
        boolean food = key.equals("food");
        boolean blocks = key.matches("(?:building_)?blocks?|building_stuff");
        if (wood || food || blocks || key.matches("items?|anything|something|stuff")) {
            List<String> eligible = new ArrayList<>();
            for (int slot = 0; slot < npc.getInventory().getContainerSize(); slot++) {
                ItemStack stack = npc.getInventory().getItem(slot);
                if (stack.isEmpty()) continue;
                if (wood && !stack.is(ItemTags.LOGS) && !stack.is(ItemTags.PLANKS)) continue;
                if (food && !stack.has(DataComponents.FOOD)) continue;
                if (blocks && (!(stack.getItem() instanceof BlockItem block)
                        || !block.getBlock().defaultBlockState().isSolidRender())) continue;
                String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                if (!eligible.contains(id) && (config.giftItems.contains("*") || config.giftItems.contains(id))
                        && count(npc, id) >= request.count()) eligible.add(id);
            }
            if (eligible.isEmpty()) return null;
            return new AiAction(request.type(), "PLAYER", eligible.get(npc.getRandom().nextInt(eligible.size())), request.count());
        }
        List<String> forms = new ArrayList<>();
        forms.add(key);
        if (key.endsWith("s")) forms.add(key.substring(0, key.length() - 1));
        if (key.endsWith("es")) forms.add(key.substring(0, key.length() - 2));
        if (key.endsWith("ies")) forms.add(key.substring(0, key.length() - 3) + "y");
        for (String form : forms) {
            AiAction query = new AiAction(request.type(), "PLAYER", form, request.count());
            for (String candidate : giftCandidates(npc, query, config)) {
                if (candidate.equals(form) || candidate.endsWith(":" + form))
                    return new AiAction(request.type(), "PLAYER", candidate, request.count());
            }
        }
        for (String form : forms) {
            // Never turn "diamonds" into a diamond sword or "iron" into iron armor.
            if (!form.matches("log|plank|sapling|wool|sword|axe|pickaxe|shovel|hoe|helmet|boots|chestplate|leggings|wood")) continue;
            AiAction query = new AiAction(request.type(), "PLAYER", form, request.count());
            List<String> matches = giftCandidates(npc, query, config).stream().filter(id -> id.endsWith("_" + form) || id.endsWith("_" + form + "s")).toList();
            if (matches.size() == 1 || !matches.isEmpty() && form.matches("log|plank")) return new AiAction(request.type(), "PLAYER", matches.get(0), request.count());
        }
        return null;
    }

    private record Portion(int slot, ItemStack stack) {}

    /** A gift leaves storage only when the world accepts every drop. Pickup is ordinary contact pickup. */
    public static boolean give(PlayerNpcEntity npc, LivingEntity recipient, AiAction action, AiConfig config) {
        if (!(npc.level() instanceof ServerLevel level) || action.type() != AiAction.Type.GIVE_ITEM
                || !config.actionsEnabled || !config.giftsEnabled || !AiActionGuard.safe(npc)
                || !(recipient instanceof ServerPlayer || recipient instanceof PlayerNpcEntity && config.npcConversations)
                || recipient == npc || recipient.level() != level || !recipient.isAlive() || recipient.isSpectator()
                || npc.distanceToSqr(recipient) > 16 || !npc.hasLineOfSight(recipient)) return false;
        List<String> candidates = giftCandidates(npc, action, config);
        if (candidates.isEmpty()) return false;
        String item = candidates.get(npc.getRandom().nextInt(candidates.size()));
        int remaining = action.count() == 0 ? 1 + npc.getRandom().nextInt(Math.min(config.maxGiftCount, count(npc, item))) : action.count();
        var inventory = npc.getInventory();
        List<Portion> portions = new ArrayList<>();
        for (int slot = 0; slot < inventory.getContainerSize() && remaining > 0; slot++) {
            ItemStack source = inventory.getItem(slot);
            if (source.isEmpty() || !BuiltInRegistries.ITEM.getKey(source.getItem()).toString().equals(item)) continue;
            int amount = Math.min(remaining, source.getCount());
            portions.add(new Portion(slot, source.copyWithCount(amount)));
            remaining -= amount;
        }
        if (remaining != 0) return false;

        // Aim for the requester's feet after ~10 ticks of gravity and horizontal drag.
        Vec3 origin = npc.getEyePosition().add(0, -0.3, 0);
        Vec3 delta = recipient.position().subtract(origin);
        Vec3 velocity = new Vec3(delta.x / 9.15, (delta.y + 2.15) / 9.15, delta.z / 9.15);
        List<ItemEntity> drops = new ArrayList<>();
        for (Portion portion : portions) {
            ItemEntity drop = new ItemEntity(level, origin.x, origin.y, origin.z, portion.stack().copy());
            drop.setDeltaMovement(velocity);
            drop.setThrower(npc);
            drop.setTarget(recipient.getUUID());
            drop.addTag(GiftDrop.TAG);
            drop.setPickUpDelay(10);
            if (!level.addFreshEntity(drop)) {
                drops.forEach(ItemEntity::discard);
                return false;
            }
            drops.add(drop);
        }
        // Other mods may run callbacks during addFreshEntity.
        for (Portion portion : portions) {
            ItemStack source = inventory.getItem(portion.slot());
            if (source.getCount() < portion.stack().getCount() || !ItemStack.isSameItemSameComponents(source, portion.stack())) {
                drops.forEach(ItemEntity::discard);
                return false;
            }
        }
        for (Portion portion : portions) inventory.removeItem(portion.slot(), portion.stack().getCount());
        ResourceAi.invalidate(npc);
        npc.getLookControl().setLookAt(recipient, 60, 60);
        npc.swing(InteractionHand.MAIN_HAND, npc.getMainHandItem().getInteractAnimation(), true);
        return true;
    }
}
