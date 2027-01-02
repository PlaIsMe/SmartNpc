import { ItemStack } from "@minecraft/server";
import {
  add,
  block,
  center,
  config,
  day,
  dist,
  face,
  floor,
  get,
  ground,
  inv,
  now,
  pick,
  pose,
  roll,
  set,
  short,
  soft,
  trait,
  tell,
  type,
  visible,
  NPC,
} from "./core.js";
import {
  best,
  count,
  food,
  give,
  makeGear,
  pickup,
  plank,
  rank,
  rock,
  slots,
  take,
  transfer,
  wear,
  wood,
} from "./items.js";
import { claim, cleanup, move, protectedAt, scan, sides, stand } from "./motion.js";
import { build, farm } from "./land.js";
import { clearCracks, showCracks, stopDig } from "./mining.js";

const logs = ["oak", "birch", "spruce", "jungle", "dark_oak", "acacia", "mangrove", "cherry"].map(
  (x) => x + "_log",
);
const ores = ["coal", "copper", "iron", "gold"].flatMap((x) => [x + "_ore", "deepslate_" + x + "_ore"]);
const trash = (id) =>
  ["rotten_flesh", "poisonous_potato", "spider_eye", "bowl", "lily_pad", "tripwire_hook"].includes(id);
const smelt = {
  raw_iron: "iron_ingot",
  raw_copper: "copper_ingot",
  raw_gold: "gold_ingot",
  sand: "glass",
  beef: "cooked_beef",
  chicken: "cooked_chicken",
  porkchop: "cooked_porkchop",
  cod: "cooked_cod",
  salmon: "cooked_salmon",
  mutton: "cooked_mutton",
  potato: "baked_potato",
};
export const weather = { thunder: false };
export function interrupt(s) {
  if (s.cast) {
    get(s.cast.id)?.remove();
    delete s.cast;
  }
  stopDig(s);
}
function harvestable(id, tool) {
  if (wood(id) || ["dirt", "sand", "short_grass", "grass_block"].includes(id)) return true;
  return !!tool && rank(tool) >= (id.includes("gold_ore") ? 6 : /copper_ore|iron_ore/.test(id) ? 4 : 1);
}
function safe(e, p) {
  if (protectedAt(e, p)) return false;
  const d = e.dimension;
  for (const [x, z] of sides) if (/water|lava/.test(type(d, add(p, x, 0, z)))) return false;
  if (/water|lava|sand|gravel/.test(type(d, add(p, 0, 1)))) return false;
  return !d
    .getEntities({ location: center(add(p, 0, 1)), maxDistance: 0.85 })
    .some((a) => a.getComponent("health"));
}
export function gather(e, s, goal) {
  if (config.noGrief) {
    stopDig(s);
    return false;
  }
  if (!s.dig && s.search?.[goal] > now()) return false;
  const d = e.dimension,
    c = inv(e),
    tool = best(c, /_pickaxe$/);
  if (!s.dig) {
    const ids = {
      wood: logs,
      stone: ["stone", "deepslate"],
      dirt: ["dirt", "grass_block"],
      seeds: ["short_grass"],
      glass_pane: ["sand"],
      ore: ores,
      torch: ores.filter((x) => x.includes("coal")),
    }[goal];
    if (!ids) return false;
    const search = (s.search ??= {});
    let p = scan(e, ids, 10, 3, 5, (q) => {
      const id = type(d, q);
      return (
        q.y >= Math.floor(e.location.y) - 1 &&
        harvestable(id, tool) &&
        safe(e, q) &&
        (!wood(id) ||
          logs.includes(type(d, add(q, 0, 1))) ||
          type(d, add(q, 0, 1))?.endsWith("_leaves") ||
          (s.tree && dist(q, s.tree) < 2))
      );
    });
    if (!p && goal === "stone" && tool && (s.prospect || 0) < 5) {
      const base = floor(e.location);
      for (const [x, z] of sides) {
        const q = add(base, x, -1, z);
        if (
          ["dirt", "grass_block", "stone", "deepslate"].includes(type(d, q)) &&
          ground(type(d, add(q, 0, -1))) &&
          safe(e, q)
        ) {
          p = q;
          s.prospect = (s.prospect || 0) + 1;
          break;
        }
      }
    }
    if (!p) {
      search[goal] = now() + 60;
      return false;
    }
    s.dig = { ...p, id: type(d, p), goal, start: now() };
  }
  const q = s.dig,
    id = q.id;
  if (type(d, q) !== id || !safe(e, q) || !harvestable(id, tool) || now() - q.start > 230 || s.stuck > 18) {
    (s.search ??= {})[q.goal] = now() + 35;
    stopDig(s);
    s.stuck = 0;
    return false;
  }
  const target = add(center(q), 0, 0.5);
  if (dist(e.getHeadLocation(), target) > 4.6 || (!visible(e, target) && dist(e.getHeadLocation(), target) > 2.1)) {
    clearCracks(e.id);
    delete q.end;
    return move(e, s, center(q), "Approaching " + id);
  }
  const held = wood(id) ? best(c, /_axe$/) : tool;
  s.hand = held;
  face(e, target);
  if (q.end === undefined) {
    q.began = now();
    q.duration = Math.ceil((wood(id) ? 60 : ores.includes(id) ? 90 : 45) / Math.max(1, rank(held)));
    q.end = q.began + q.duration;
  }
  if (now() < q.end) showCracks(e, s, target);
  if (now() >= q.end && set(d, q, "air")) {
    if (held) wear(c, held);
    let item =
      { stone: "cobblestone", deepslate: "cobbled_deepslate", grass_block: "dirt", short_grass: "wheat_seeds" }[
        id
      ] || id;
    if (ores.includes(id)) item = id.replace("deepslate_", "").replace("_ore", "");
    if (["iron", "gold", "copper"].includes(item)) item = "raw_" + item;
    if (wood(id)) s.tree = q;
    if (rock(id)) s.prospect = 0;
    if (s.request === q.goal) delete s.request;
    if (id !== "short_grass" || Math.random() < 0.2) give(e, item, item === "raw_copper" ? roll(2, 5) : 1);
    stopDig(s);
    delete s.need;
  }
  return pose(e, s, "Gathering " + id, 2);
}
export function fish(e, s) {
  const c = inv(e),
    d = e.dimension;
  if (!count(c, "fishing_rod") || s.fishAfter > now() || !day() || weather.thunder) {
    if (s.cast) interrupt(s);
    return false;
  }
  if (!s.cast) {
    const p = scan(e, ["water"], 12, 4, 2, (q) => soft(type(d, add(q, 0, 1))));
    if (!p) {
      s.fishAfter = now() + 100;
      return false;
    }
    if (dist(e.location, p) > 7.5) return move(e, s, center(p), "Seeking shore");
    if (e.isInWater) return false;
    const bob = d.spawnEntity(NPC + "_fishing_bobber", center(add(p, 0, 0.92)));
    s.cast = { ...p, id: bob.id, bite: now() + roll(100, 600) };
  }
  const q = s.cast,
    bob = get(q.id);
  if (!bob || type(d, q) !== "water" || dist(e.location, q) > 9) {
    interrupt(s);
    return false;
  }
  face(e, q);
  s.hand = "fishing_rod";
  if (now() >= q.bite + 10) {
    const p = e.location;
    d.runCommand("loot spawn " + p.x + " " + (p.y + 0.6) + " " + p.z + ' loot "gameplay/fishing"');
    d.spawnEntity("minecraft:xp_orb", p);
    wear(c, "fishing_rod");
    interrupt(s);
    s.fishAfter = now() + roll(80, 140);
    return pose(e, s, "Reeling in", 12);
  }
  if (now() >= q.bite) bob.teleport(center(add(q, 0, 0.72)));
  return pose(e, s, now() >= q.bite ? "Bite!" : "Fishing", 8);
}
export function storage(e, s) {
  const c = inv(e),
    d = e.dimension;
  if (s.storeAfter > now() || config.noGrief) return false;
  if (s.chest && type(d, s.chest) === "chest" && dist(e.location, s.chest) < 5) {
    const chest = inv(block(d, s.chest));
    if (chest) {
      if (c.emptySlotsCount < 5 && transfer(c, chest, (id) => count(c, id) > 16 || /raw_|ingot|diamond/.test(id))) {
        s.storeAfter = now() + 30;
        return pose(e, s, "Storing supplies", 2);
      }
      if (!count(c, food) && transfer(chest, c, food)) {
        s.storeAfter = now() + 30;
        return pose(e, s, "Restocking", 2);
      }
    }
  }
  if (!trait(s, "LOOTING") || s.leader || s.lootAfter > now()) return false;
  const q = s.loot ?? scan(e, ["chest"], 8, 2, 3, (p) => !protectedAt(e, p));
  if (!q) {
    s.lootAfter = now() + 150;
    return false;
  }
  if (type(d, q) !== "chest" || protectedAt(e, q) || s.stuck > 12) {
    delete s.loot;
    s.lootAfter = now() + 100;
    return false;
  }
  if (dist(e.location, center(q)) > 3.2) {
    s.loot = q;
    return move(e, s, center(q), "Seeking chest");
  }
  const chest = inv(block(d, q));
  if (!chest) return false;
  const item = transfer(chest, c);
  if (item) {
    if (!s.looted) {
      tell(e, "chest_loot", item.id);
      d.playSound("random.chestopen", q);
    }
    s.looted = true;
    s.storeAfter = now() + 24;
    return pose(e, s, "Looting " + item.id, 2);
  }
  if (s.looted) d.playSound("random.chestclosed", q);
  else tell(e, "chest_empty");
  delete s.looted;
  delete s.loot;
  s.lootAfter = now() + 600;
  return false;
}
function placeUtility(e, s, id, key) {
  const c = inv(e),
    p = floor(e.location),
    d = e.dimension;
  if (!count(c, id) || s[key] || config.noGrief) return false;
  for (const [x, z] of sides) {
    const q = add(p, x * 2, 0, z * 2);
    if (soft(type(d, q)) && ground(type(d, add(q, 0, -1))) && !protectedAt(e, q, !s.camp) && set(d, q, id)) {
      take(c, id);
      s[key] = q;
      return pose(e, s, "Placing " + id, 2);
    }
  }
  return false;
}
export function cook(e, s) {
  if (config.noGrief) return false;
  const c = inv(e),
    d = e.dimension;
  const input = slots(c, (id) => !!smelt[id] && (id !== "potato" || s.job !== "FARMING"))[0];
  if (!s.furnace && input && placeUtility(e, s, "furnace", "furnace")) return true;
  if (!s.furnace || dist(s.furnace, e.location) > 5) return false;
  const b = block(d, s.furnace);
  if (!["furnace", "lit_furnace"].includes(short(b))) {
    delete s.furnace;
    return false;
  }
  const f = inv(b);
  if (!f) return false;
  if (f.getItem(2)) {
    const left = c.addItem(f.getItem(2));
    f.setItem(2, left);
    return pose(e, s, "Collecting furnace output", 2);
  }
  if (input && !f.getItem(0)) {
    const fuel = slots(c, (id) => id === "coal" || plank(id))[0];
    if (!f.getItem(1) && !fuel) return false;
    if (!f.getItem(1)) {
      f.setItem(1, new ItemStack(fuel.id));
      take(c, fuel.id);
    }
    f.setItem(0, input.item);
    c.setItem(input.i);
    return pose(e, s, "Smelting " + input.id, 2);
  }
  return false;
}
function wander(e, s) {
  const p = floor(e.location),
    d = e.dimension;
  if (!s.to || dist(p, s.to) < 1.5 || s.until < now() || s.stuck > 12) {
    s.stuck = 0;
    const x = roll(-9, 9),
      z = roll(-9, 9);
    s.to = undefined;
    for (const y of [0, 1, -1, -2, 2]) {
      const q = add(p, x, y, z);
      if (stand(d, q)) {
        s.to = center(q);
        break;
      }
    }
    s.until = now() + 140;
  }
  if (!s.to) return pose(e, s, "Looking around");
  return move(e, s, s.to, s.job === "MINING" ? "Prospecting" : "Exploring");
}
export function work(e, s) {
  const d = e.dimension,
    c = inv(e);
  if (s.cast && fish(e, s)) return true;
  if (s.dig && gather(e, s)) return true;
  if (cleanup(e, s)) return true;
  if (!(s.pickAfter > now())) {
    const drop = d
      .getEntities({ type: "minecraft:item", location: e.location, maxDistance: 7, closest: 4 })
      .find((a) => !trash(short(a.getComponent("item")?.itemStack)));
    if (drop && c.emptySlotsCount) {
      if (dist(drop.location, e.location) > 1.9 && (s.stuck || 0) < 12)
        return move(e, s, drop.location, "Collecting item");
      if (dist(drop.location, e.location) <= 1.9 && pickup(e, drop)) return pose(e, s, "Picked up item");
    }
    s.pickAfter = now() + 32;
  }
  if (!(s.utilityAfter > now())) {
    s.utilityAfter = now() + 16;
    if (makeGear(e, s) || cook(e, s) || storage(e, s)) return true;
    if (c.emptySlotsCount < 4) {
      const waste = slots(c, trash)[0];
      if (waste) {
        c.setItem(waste.i);
        const drop = d.spawnItem(waste.item, e.location);
        if (!config.noGrief && count(c, "flint_and_steel")) {
          drop.setOnFire(3);
          wear(c, "flint_and_steel");
          tell(e, "burn_item", waste.id);
        } else tell(e, "throw_trash", waste.id);
        return pose(e, s, "Discarding trash", 1);
      }
    }
    if (s.table && type(d, s.table) && type(d, s.table) !== "crafting_table") delete s.table;
    if (!s.home && !s.farm && !day() && placeUtility(e, s, "crafting_table", "table")) return true;
  }
  if (!day() || weather.thunder) {
    if (!s.home && !s.camp && e.isOnGround) {
      s.camp = { ...floor(e.location), r: 2 };
      claim(e, s);
    }
    const q = s.bed || s.home || s.camp;
    if (q && dist(e.location, q) > 2.4) return move(e, s, center(q), "Returning to shelter");
    if (s.camp && placeUtility(e, s, "chest", "chest")) return true;
    return pose(e, s, s.bed ? "Sleeping" : "Camping", s.bed ? 7 : 6);
  }
  if (s.job === "BUILDING" && build(e, s)) return true;
  if (s.job === "FARMING" && farm(e, s)) return true;
  if (s.job === "FISHING" && fish(e, s)) return true;
  if (s.job === "MINING" && best(c, /_pickaxe$/) && !(s.oreAfter > now())) {
    if (gather(e, s, "ore")) return true;
    s.oreAfter = now() + 80;
  }
  if (s.need === "wool" && !(s.shearAfter > now()) && count(c, "shears") && !config.noGrief) {
    const sheep = d
      .getEntities({ type: "minecraft:sheep", location: e.location, maxDistance: 12 })
      .find((a) => !a.hasComponent("is_sheared") && !a.hasComponent("is_baby"));
    if (sheep) {
      if (dist(e.location, sheep.location) > 3) return move(e, s, sheep.location, "Seeking wool");
      if (visible(e, sheep.getHeadLocation())) {
        sheep.triggerEvent("minecraft:on_sheared");
        s.shearAfter = now() + 40;
        wear(c, "shears");
        give(e, "white_wool", roll(1, 3));
        s.hand = "shears";
        return pose(e, s, "Shearing", 2);
      }
    }
  }
  if (!config.noGrief && count(c, "bucket") && !count(c, "water_bucket")) {
    const q = scan(
      e,
      ["water"],
      3,
      2,
      1,
      (p) => !protectedAt(e, p) && block(d, p).permutation.getState("liquid_depth") === 0,
    );
    if (q && set(d, q, "air")) {
      take(c, "bucket");
      give(e, "water_bucket");
      return pose(e, s, "Filling bucket", 2);
    }
  }
  if (!config.noGrief && s.job === "FARMING" && count(c, "oak_sapling")) {
    const p = add(floor(e.location), 2);
    if (
      !protectedAt(e, p) &&
      soft(type(d, p)) &&
      type(d, add(p, 0, -1)) === "grass_block" &&
      set(d, p, "oak_sapling")
    ) {
      take(c, "oak_sapling");
      return pose(e, s, "Planting tree", 2);
    }
  }
  const goal =
    s.request ||
    s.need ||
    (count(c, wood) + count(c, plank) < 12 ? "wood" : count(c, rock) < 16 ? "stone" : undefined);
  if (goal && gather(e, s, goal)) return true;
  if (goal !== "wood" && count(c, wood) + count(c, plank) < 5 && !s.dig) {
    if (gather(e, s, "wood")) return true;
  }
  if (s.job === "MINING" && count(c, "torch") && e.location.y < 50 && !config.noGrief && !(s.torchAfter > now())) {
    s.torchAfter = now() + 160;
    const q = floor(e.location);
    if (
      soft(type(d, q)) &&
      ground(type(d, add(q, 0, -1))) &&
      !protectedAt(e, q) &&
      set(d, q, "torch", { torch_facing_direction: "top" })
    ) {
      take(c, "torch");
      return pose(e, s, "Lighting cave", 2);
    }
  }
  if (s.job === "EXPLORING" && count(c, "spyglass") && Math.random() < 0.02) s.scout = now() + 40;
  if (s.scout > now()) {
    s.hand = "spyglass";
    return pose(e, s, "Scouting", 13);
  }
  if (trait(s, "TROLL_HIT") && Math.random() < 0.1 && scan(e, ["jukebox"], 5)) s.dance = now() + 100;
  if (!(s.emoteAfter > now())) {
    s.emote = pick([9, 10, 14, 15]);
    s.emoteAfter = now() + roll(300, 600);
    s.emoteEnd = now() + [90, 32, 102, 32][[9, 10, 14, 15].indexOf(s.emote)];
  }
  if (s.dance > now()) return pose(e, s, "Dancing", 9);
  if (s.emoteEnd > now()) return pose(e, s, "Emoting", s.emote);
  return wander(e, s);
}
