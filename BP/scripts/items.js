import { ItemStack, ItemTypes, world } from "@minecraft/server";
import { inv, config, pick, roll, short, trait, pose, now } from "./core.js";
import { equipment } from "./data/equipment.js";
import { supplies } from "./data/supplies.js";

export function slots(c, match = (_id) => true) {
  const out = [];
  for (let i = 0; i < c.size; i++) {
    const item = c.getItem(i);
    if (item && match(short(item))) out.push({ i, item, id: short(item) });
  }
  return out;
}
const matches = (id) => (typeof id === "string" ? (x) => x === id : id);
export const count = (c, id) => slots(c, matches(id)).reduce((n, x) => n + x.item.amount, 0);
export function take(c, id, n = 1) {
  const found = slots(c, matches(id));
  if (found.reduce((total, x) => total + x.item.amount, 0) < n) return false;
  for (const { item, i } of found) {
    const used = Math.min(item.amount, n);
    if (item.amount === used) c.setItem(i);
    else {
      item.amount -= used;
      c.setItem(i, item);
    }
    n -= used;
    if (!n) return true;
  }
  return false;
}
export function give(e, id, n = 1, drop = true) {
  const c = inv(e);
  while (n > 0) {
    const item = new ItemStack("minecraft:" + id);
    item.amount = Math.min(n, item.maxAmount);
    n -= item.amount;
    const left = c.addItem(item);
    if (left && drop) e.dimension.spawnItem(left, e.location);
  }
}
export function wear(c, id) {
  const tool = slots(c, matches(id))[0];
  if (!tool) return;
  const d = tool.item.getComponent("durability");
  if (!d) return;
  if (d.damage + 1 >= d.maxDurability) c.setItem(tool.i);
  else {
    d.damage++;
    c.setItem(tool.i, tool.item);
  }
}
export function transfer(from, to, filter = (_id) => true) {
  for (const { i, item, id } of slots(from, filter)) {
    const amount = item.amount;
    const left = to.addItem(item);
    const moved = amount - (left?.amount ?? 0);
    if (!moved) continue;
    from.setItem(i, left);
    return { id, moved };
  }
}
export function pickup(e, drop) {
  const item = drop.getComponent("item")?.itemStack;
  if (!item || !drop.isValid) return false;
  const before = item.amount,
    pos = drop.location;
  const left = inv(e).addItem(item);
  if (left?.amount === before) return false;
  drop.remove();
  if (left) e.dimension.spawnItem(left, pos);
  return true;
}
const tiers = ["EASY", "MEDIUM", "HARD"];
export function seed(e, s) {
  const c = inv(e),
    level = config.tier < 0 ? Number(world.getDynamicProperty("smart:tier") || 0) : config.tier;
  function select(x) {
    if (
      !x ||
      tiers.indexOf(x.min_difficulty) > level ||
      (x.max_difficulty && tiers.indexOf(x.max_difficulty) < level) ||
      (x.interest && !trait(s, x.interest))
    )
      return;
    if (Math.random() >= (x.chance ?? 1)) return select(x.fallback);
    return x;
  }
  function grant(x) {
    if (x.entries) {
      const list = x.entries.map(select).filter(Boolean);
      let n = Math.min(list.length, roll(x.min_picks ?? list.length, x.max_picks ?? list.length));
      while (n-- > 0) grant(list.splice(roll(0, list.length - 1), 1)[0]);
    } else {
      const id = x.id;
      if (ItemTypes.get("minecraft:" + id) && !(x.unique && count(c, id)))
        give(e, id, roll(x.min_count ?? 1, x.max_count ?? 1), false);
    }
  }
  for (const entry of supplies) {
    const x = select(entry);
    if (x) grant(x);
  }
  for (const [slot, entries] of Object.entries(equipment)) {
    const chance =
      slot === "MAINHAND" ? [0.15, 0.65, 0.95] : slot === "OFFHAND" ? [0.03, 0.35, 1] : [0.08, 0.45, 0.95];
    if (Math.random() > chance[level]) continue;
    const kit = pick(entries.filter((x) => select(x) && ItemTypes.get("minecraft:" + x.id)));
    if (kit) give(e, kit.id, 1, false);
  }
  if (trait(s, "FISHING")) give(e, "string", Math.max(0, 3 - count(c, "string")), false);
  for (const { i, item } of slots(c)) {
    const d = item.getComponent("durability");
    if (d) {
      d.damage = roll(0, Math.floor(d.maxDurability * 0.65));
      c.setItem(i, item);
    }
  }
}
const ranks = ["leather", "wooden", "golden", "chainmail", "stone", "copper", "iron", "diamond", "netherite"];
export const rank = (id) => ranks.indexOf(id?.split("_")[0]);
export function best(c, pattern) {
  return slots(c, (id) => pattern.test(id)).sort((a, b) => rank(b.id) - rank(a.id))[0]?.id;
}
export const weapon = (c) => best(c, /_(sword|axe|spear)$/);
export const wood = (id) => /_(log|wood|stem)$/.test(id);
export const plank = (id) => id.endsWith("_planks");
export const rock = (id) => ["cobblestone", "cobbled_deepslate", "stone", "deepslate"].includes(id);
export const support = (id) => rock(id) || id === "dirt" || plank(id);
export const food = (id) =>
  /^(bread|apple|golden_apple|enchanted_golden_apple|cooked_\w+|baked_potato|carrot|beetroot|melon_slice)$/.test(
    id,
  );

// Equipment on Bedrock mobs is a visual mirror. The 27 slots own every stack.
export function dress(e, s, forced = false) {
  const c = inv(e);
  const equipped = (s.gear ??= {});
  const show = (slot, id) => {
    id = id || "air";
    if (equipped[slot] === id || !/^[a-z0-9_]+$/.test(id)) return;
    if (e.runCommand("replaceitem entity @s slot." + slot + " 0 " + id).successCount) equipped[slot] = id;
  };
  if (forced || !(s.nextGear > now()) || (s.weapon && !count(c, s.weapon))) {
    for (const [slot, part] of Object.entries({
      head: "helmet",
      chest: "chestplate",
      legs: "leggings",
      feet: "boots",
    }))
      show("armor." + slot, slot === "chest" && s.pose === 11 ? "elytra" : best(c, new RegExp("_" + part + "$")));
    show("weapon.offhand", count(c, "shield") ? "shield" : undefined);
    s.weapon = weapon(c);
    s.nextGear = now() + 40;
  }
  show("weapon.mainhand", s.hand && count(c, s.hand) ? s.hand : s.weapon);
}
export function craft(e, s, id, n, cost) {
  const c = inv(e);
  if (cost.some(([item, num]) => count(c, item) < num)) return false;
  for (const [item, num] of cost) take(c, item, num);
  give(e, id, n);
  s.nextGear = 0;
  return pose(e, s, "Crafting " + id, 2);
}
export function makeGear(e, s) {
  const c = inv(e);
  if (count(c, plank) < 8 && count(c, wood) > (s.job === "BUILDING" && s.need !== "wood" ? 1 : 0))
    return craft(e, s, "oak_planks", 4, [[wood, 1]]);
  if (count(c, "stick") < 4 && count(c, plank) >= 2) return craft(e, s, "stick", 4, [[plank, 2]]);
  if (!count(c, "crafting_table") && !s.table && count(c, plank) >= 4)
    return craft(e, s, "crafting_table", 1, [[plank, 4]]);
  if (!s.table && !count(c, "crafting_table")) return false;
  if (
    s.job === "FISHING" &&
    !count(c, "fishing_rod") &&
    craft(e, s, "fishing_rod", 1, [
      ["stick", 3],
      ["string", 2],
    ])
  )
    return true;
  for (const [tool, qty, sticks] of [
    ["pickaxe", 3, 2],
    ["axe", 3, 2],
    ["sword", 2, 1],
    ["hoe", 2, 2],
  ]) {
    if ((tool === "hoe" && s.job !== "FARMING") || (tool === "sword" && trait(s, "CAUTIOUS"))) continue;
    const old = best(c, new RegExp("_" + tool + "$"));
    for (const [tier, material] of [
      ["iron", "iron_ingot"],
      ["stone", rock],
      ["wooden", plank],
    ]) {
      if (
        rank(old) < rank(tier) &&
        craft(e, s, tier + "_" + tool, 1, [
          [material, qty],
          ["stick", sticks],
        ])
      )
        return true;
    }
  }
  if (s.need === "wool" && !count(c, "shears") && craft(e, s, "shears", 1, [["iron_ingot", 2]])) return true;
  if (
    !count(c, "shield") &&
    craft(e, s, "shield", 1, [
      [plank, 6],
      ["iron_ingot", 1],
    ])
  )
    return true;
  if (
    count(c, "torch") < 4 &&
    craft(e, s, "torch", 4, [
      ["coal", 1],
      ["stick", 1],
    ])
  )
    return true;
  if (s.job === "FARMING" && craft(e, s, "bread", 1, [["wheat", 3]])) return true;
  if (!count(c, "furnace") && !s.furnace && craft(e, s, "furnace", 1, [[rock, 8]])) return true;
  if (!count(c, "chest") && !s.chest && craft(e, s, "chest", 1, [[plank, 8]])) return true;
  if (
    count(c, "oak_boat") < Math.max(s.boats || 0, trait(s, "HUNT_MONSTERS") ? 1 : 0) &&
    (s.job === "EXPLORING" || s.job === "FISHING" || trait(s, "HUNT_MONSTERS"))
  )
    return craft(e, s, "oak_boat", 1, [[plank, 5]]);
  return false;
}
