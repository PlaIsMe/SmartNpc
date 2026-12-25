package com.pla.smart_npc.entity.ai;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/** Exchanges whole stacks so even a full pack has a place for the displaced equipment. */
public final class InventoryEquipmentSwap {
    private final EquipmentSlot slot;
    private Item item;
    private int index = -1;
    private ItemStack displaced = ItemStack.EMPTY;

    public InventoryEquipmentSwap(EquipmentSlot slot, Item item) {
        this.slot = slot;
        this.item = item;
    }

    public boolean displaced(ItemStack stack) {
        return index >= 0 && displaced == stack;
    }

    public boolean active() {
        return index >= 0;
    }

    public boolean equip(PlayerNpcEntity npc, Predicate<ItemStack> usable) {
        if (usable.test(npc.getItemBySlot(slot))) return true;
        if (index >= 0) return false;
        for (int i = 0; i < npc.getInventory().getContainerSize(); i++) {
            ItemStack stack = npc.getInventory().getItem(i);
            if (stack.is(item) && usable.test(stack)) {
                index = i;
                displaced = npc.getItemBySlot(slot);
                exchange(npc);
                return true;
            }
        }
        return false;
    }

    private void exchange(PlayerNpcEntity npc) {
        ItemStack stored = npc.getInventory().getItem(index);
        ItemStack equipped = npc.getItemBySlot(slot);
        if (slot == EquipmentSlot.OFFHAND && !equipped.isEmpty()
                && ItemStack.isSameItemSameComponents(npc.getOffWeaponItem(), equipped)) {
            npc.setOffWeaponItem(ItemStack.EMPTY);
        }
        npc.getInventory().setItem(index, equipped);
        if (slot == EquipmentSlot.MAINHAND) npc.setMainHandItemForAi(stored);
        else npc.setItemSlot(slot, stored);
    }

    /** Keep the original hand reserved while the held armor trades places with the chest slot. */
    public boolean exchangeWithChest(PlayerNpcEntity npc) {
        if (slot != EquipmentSlot.MAINHAND || index < 0 || npc.getMainHandItem().getItem() != item) return false;
        ItemStack chest = npc.getItemBySlot(EquipmentSlot.CHEST);
        npc.setItemSlot(EquipmentSlot.CHEST, npc.getMainHandItem());
        npc.setMainHandItemForAi(chest);
        item = chest.getItem();
        return true;
    }

    public void restore(PlayerNpcEntity npc) {
        if (index < 0) return;
        ItemStack current = npc.getItemBySlot(slot);
        // Another action may have spent the item, replaced the equipment or reused the slot.
        if ((current.isEmpty() || current.is(item)) && npc.getInventory().getItem(index) == displaced) {
            exchange(npc);
        }
        index = -1;
        displaced = ItemStack.EMPTY;
    }

    public void save(PlayerNpcEntity npc, ValueOutput tag, String key) {
        // A main-hand spear may be temporarily in the offhand during a mace dive.
        // The nested swap is unwound first on reload.
        if (index >= 0 && (npc.getInventory().getItem(index) == displaced
                || slot == EquipmentSlot.MAINHAND && !displaced.isEmpty() && npc.getOffhandItem() == displaced)) {
            tag.store(key, ItemStack.OPTIONAL_CODEC, displaced);
        }
    }

    public void load(PlayerNpcEntity npc, ValueInput tag, String key) {
        index = -1;
        displaced = ItemStack.EMPTY;
        if (!com.pla.smart_npc.util.SmartNpcNbt.contains(tag, key)) return;
        // SimpleContainer.fromTag compacts and merges stacks. The saved item is only a
        // comparison key. Always restore from a real slot, never from this snapshot.
        ItemStack expected = tag.read(key, ItemStack.OPTIONAL_CODEC).orElse(null);
        if (expected == null) return;
        for (int i = 0; i < npc.getInventory().getContainerSize(); i++) {
            ItemStack actual = npc.getInventory().getItem(i);
            if (ItemStack.matches(expected, actual)) {
                index = i;
                displaced = actual;
                break;
            }
        }
    }
}
