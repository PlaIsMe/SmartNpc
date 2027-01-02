import { plans } from "./data/plans.js";
import {
  add,
  block,
  center,
  config,
  dist,
  face,
  floor,
  ground,
  inv,
  now,
  pick,
  pose,
  roll,
  set,
  soft,
  type,
} from "./core.js";
import { best, count, craft, give, plank, rock, slots, support, take, wear, wood } from "./items.js";
import { claim, move, protectedAt, sides } from "./motion.js";

const kinds = Object.keys(plans);
const direction = { south: 0, west: 1, north: 2, east: 3 };
const stairs = { east: 0, west: 1, south: 2, north: 3 };
const sorted = new Map();
function translate([id, p]) {
  if (
    /^(air|structurize:.*|grass|snow|.*flower|potted_.*|poppy|azure_bluet|dandelion|.*sign|.*button|.*pressure_plate|.*carpet)$/.test(
      id,
    )
  )
    return;
  /** @type {string | ((item:string)=>boolean)} */
  let cost = plank;
  let states = {},
    amount = 1,
    priority = 1;
  if (/_bed$/.test(id)) {
    id = "bed";
    states = { direction: direction[p.facing], head_piece_bit: p.part === "head" };
    cost = "bed";
    amount = p.part === "head" ? 0 : 1;
    priority = 3;
  } else if (/_door$/.test(id)) {
    id = "wooden_door";
    states = {
      direction: (direction[p.facing] + 1) % 4,
      upper_block_bit: p.half === "upper",
      door_hinge_bit: p.hinge === "right",
    };
    amount = p.half === "upper" ? 0 : 2;
    priority = 3;
  } else if (
    ["chest", "crafting_table", "furnace", "blast_furnace", "barrel", "jukebox", "campfire"].includes(id)
  ) {
    id = { blast_furnace: "furnace", barrel: "chest", jukebox: "oak_planks", campfire: "torch" }[id] || id;
    cost = id === "oak_planks" ? plank : id;
    priority = 2;
  } else if (/torch|lantern/.test(id)) {
    id = "torch";
    cost = "torch";
    priority = 4;
    states = {
      torch_facing_direction: p.facing
        ? { west: "east", east: "west", north: "south", south: "north" }[p.facing]
        : "top",
    };
  } else if (/glass|iron_bars/.test(id)) {
    id = "glass_pane";
    cost = "glass_pane";
  } else if (/_stairs/.test(id)) {
    const stone = !/^(oak|birch|spruce|acacia|dark_oak|warped)_/.test(id);
    id = stone ? "stone_stairs" : id === "warped_stairs" ? "oak_stairs" : id;
    cost = stone ? rock : plank;
    states = { weirdo_direction: stairs[p.facing], upside_down_bit: p.half === "top" };
  } else if (/_slab$/.test(id)) {
    id = "oak_slab";
    states = { "minecraft:vertical_half": p.type === "top" ? "top" : "bottom" };
  } else if (/_fence_gate/.test(id)) {
    id = "fence_gate";
    states = { direction: direction[p.facing] };
  } else if (/_fence|_wall/.test(id)) id = "oak_fence";
  else if (/_trapdoor/.test(id)) id = "trapdoor";
  else if (/_log|_wood/.test(id)) {
    cost = wood;
    states = { pillar_axis: p.axis ?? "y" };
  } else if (/_planks/.test(id)) id = id === "warped_planks" ? "oak_planks" : id;
  else if (/dirt|grass_block|gravel|podzol/.test(id)) {
    id = "dirt";
    cost = "dirt";
  } else if (id === "ladder") {
    states = { facing_direction: { north: 2, south: 3, west: 4, east: 5 }[p.facing] };
    priority = 3;
  } else {
    id = "cobblestone";
    cost = rock;
  }
  return { id, states, cost, amount, priority };
}
export function layout(name) {
  if (sorted.has(name)) return sorted.get(name);
  const { w, d, palette, cells } = plans[name],
    steps = [];
  const materials = palette.map(translate);
  for (let i = 0; i < cells.length; i++) {
    const part = materials[cells.charCodeAt(i) - 65];
    if (!part) continue;
    steps.push({
      ...part,
      x: (i % w) - Math.floor(w / 2),
      y: Math.floor(i / (w * d)),
      z: (Math.floor(i / w) % d) - Math.floor(d / 2),
    });
  }
  const base = Math.min(
    ...steps
      .filter((t) => t.id === "chest" || t.id === "bed" || t.id === "crafting_table" || t.id === "wooden_door")
      .map((t) => t.y),
    1,
  );
  for (const t of steps) t.y -= base;
  steps.sort((a, b) => a.priority - b.priority || a.y - b.y || Number(a.amount === 0) - Number(b.amount === 0));
  sorted.set(name, steps);
  return steps;
}
function site(e, w, d, height) {
  const dim = e.dimension;
  const [x, z] = pick(sides);
  const p = add(floor(e.location), x * (Math.ceil(w / 2) + 1), 0, z * (Math.ceil(d / 2) + 1));
  for (let i = 0; i < w; i++)
    for (let j = 0; j < d; j++) {
      const q = add(p, i - Math.floor(w / 2), 0, j - Math.floor(d / 2));
      if (!ground(type(dim, add(q, 0, -1))) || protectedAt(e, q)) return;
      for (let k = 0; k < height; k++) if (!soft(type(dim, add(q, 0, k)))) return;
    }
  return { ...p, r: Math.ceil(Math.max(w, d) / 2), i: 0 };
}
function need(s, cost) {
  s.need = cost === wood || cost === plank ? "wood" : cost === rock ? "stone" : cost === "bed" ? "wool" : cost;
  return false;
}
function prepare(e, s, t) {
  if (t.cost === "glass_pane") return craft(e, s, "glass_pane", 16, [["glass", 6]]);
  if (t.cost === "torch")
    return craft(e, s, "torch", 4, [
      ["coal", 1],
      ["stick", 1],
    ]);
  if (t.cost === "crafting_table" || t.cost === "chest")
    return craft(e, s, t.id, 1, [[plank, t.id === "chest" ? 8 : 4]]);
  if (t.cost === "furnace") return craft(e, s, "furnace", 1, [[rock, 8]]);
  if (t.id === "bed")
    return craft(e, s, "bed", 1, [
      [(x) => x.endsWith("_wool"), 3],
      [plank, 3],
    ]);
  return false;
}
function record(s, t, q) {
  if (t.id === "crafting_table") s.table = q;
  if (t.id === "furnace") s.furnace = q;
  if (t.id === "chest") s.chest = q;
  if (t.id === "bed" && t.amount) s.bed = q;
}
// A work column belongs to this builder. Remove the top support only while it still matches.
export function descend(e, s) {
  const stack = s.column;
  if (!stack?.length || config.noGrief) return false;
  const p = stack[stack.length - 1],
    d = e.dimension;
  const id = type(d, p);
  if (!id || dist(e.location, p) > 4 || protectedAt(e, p, false)) return false;
  if (id === p.id) {
    if (
      d
        .getEntities({ location: center(add(p, 0, 1)), maxDistance: 1 })
        .some((a) => a.id !== e.id && a.getComponent("health"))
    )
      return false;
    if (!set(d, p, "air")) return false;
    give(e, p.id);
  }
  stack.pop();
  return pose(e, s, "Dismantling work column", 2);
}
function climb(e, s, q) {
  const p = floor(e.location),
    d = e.dimension,
    c = inv(e);
  const horizontal = Math.hypot(q.x - p.x, q.z - p.z);
  if (q.y - p.y < 4 || horizontal > 3 || (s.column?.length || 0) >= 8 || protectedAt(e, p, false)) return false;
  if (!e.isOnGround) return pose(e, s, "Settling");
  if (![0, 1, 2].every((y) => soft(type(d, add(p, 0, y))))) return false;
  if (d.getEntities({ location: center(p), maxDistance: 1 }).some((a) => a.id !== e.id && a.getComponent("health")))
    return false;
  const material = slots(c, support)[0];
  if (!material || !e.tryTeleport(center(add(p, 0, 1)), { checkForBlocks: true })) return false;
  if (set(d, p, material.id)) {
    take(c, material.id);
    (s.column ??= []).push({ ...p, id: material.id });
  }
  return pose(e, s, "Climbing to roof", 2);
}
export function build(e, s) {
  if (config.noGrief || s.checkHome > now()) return false;
  if (!s.home) {
    if (s.siteAfter > now()) return false;
    s.siteAfter = now() + 80;
    const name = s.plan || pick(kinds),
      { w, h, d } = plans[name];
    const home = site(e, w, d, h);
    if (!home) return false;
    s.home = { ...home, name };
    claim(e, s);
  }
  const h = s.home,
    steps = layout(h.name),
    d = e.dimension,
    c = inv(e);
  if (dist(e.location, h) > h.r + 5) {
    if (s.need && steps[h.i] && count(c, steps[h.i].cost) < steps[h.i].amount) return false;
    return move(e, s, center(h), "Returning to build");
  }
  for (let inspected = 0; inspected < 18; inspected++) {
    if (h.i >= steps.length) {
      if (descend(e, s)) return true;
      h.complete = !h.deferred;
      h.deferred = 0;
      h.i = 0;
      s.checkHome = now() + (h.complete ? 1000 : 180);
      delete s.need;
      return pose(e, s, h.complete ? "Home complete" : "Checking missing materials");
    }
    const t = steps[h.i],
      q = add(h, t.x, t.y, t.z),
      old = type(d, q);
    if (old === t.id || (t.y < 0 && ground(old) && t.id === "dirt")) {
      record(s, t, q);
      h.i++;
      continue;
    }
    if (!old || protectedAt(e, q, false) || (!soft(old) && !(t.y < 0 && ground(old)))) {
      h.deferred = (h.deferred || 0) + 1;
      h.i++;
      continue;
    }
    if (t.amount && count(c, t.cost) < t.amount) {
      if (descend(e, s) || prepare(e, s, t)) return true;
      if (t.priority > 1) {
        h.deferred = (h.deferred || 0) + 1;
        h.i++;
      }
      return need(s, t.cost);
    }
    if (
      !t.amount &&
      !steps.some(
        (other) =>
          other.id === t.id &&
          other.amount &&
          dist(other, t) === 1 &&
          type(d, add(h, other.x, other.y, other.z)) === t.id,
      )
    ) {
      h.deferred = (h.deferred || 0) + 1;
      h.i++;
      continue;
    }
    if (dist(e.location, center(q)) > 4.9) {
      if (climb(e, s, q) || descend(e, s)) return true;
      if (q.y - e.location.y > 4 && Math.hypot(q.x - e.location.x, q.z - e.location.z) < 2) {
        h.i++;
        h.deferred = (h.deferred || 0) + 1;
        continue;
      }
      if (s.stuck > 14) {
        h.i++;
        h.deferred = (h.deferred || 0) + 1;
        s.stuck = 0;
        continue;
      }
      return move(e, s, center(q), "Approaching " + t.id);
    }
    if (
      d
        .getEntities({ location: center(q), maxDistance: 1.9 })
        .some(
          (a) =>
            a.getComponent("health") &&
            Math.abs(a.location.x - q.x - 0.5) < 0.8 &&
            Math.abs(a.location.z - q.z - 0.5) < 0.8 &&
            a.location.y < q.y + 1 &&
            a.location.y + 1.8 > q.y,
        )
    ) {
      h.i++;
      h.deferred = (h.deferred || 0) + 1;
      continue;
    }
    face(e, center(q));
    if (set(d, q, t.id, t.states)) {
      if (t.amount) take(c, t.cost, t.amount);
      record(s, t, q);
      h.i++;
      delete s.need;
      return pose(e, s, "Building " + h.name + " " + h.i + "/" + steps.length, 2);
    }
  }
  return pose(e, s, "Surveying " + h.name);
}
export const crops = { wheat_seeds: "wheat", potato: "potatoes", carrot: "carrots", beetroot_seeds: "beetroot" };
export function farm(e, s) {
  if (config.noGrief || s.farmAfter > now()) return false;
  const c = inv(e),
    d = e.dimension,
    hoe = best(c, /_hoe$/);
  if (!hoe) return need(s, wood);
  if (!s.farm) {
    s.farm = site(e, 5, 5, 2);
    if (!s.farm) {
      s.farmAfter = now() + 80;
      return false;
    }
    claim(e, s);
  }
  const f = s.farm,
    water = add(f, 0, -1);
  if (dist(e.location, f) > 4.4) return move(e, s, center(f), "Returning to farm");
  if (!["water", "flowing_water"].includes(type(d, water))) {
    if (!count(c, "water_bucket")) return need(s, "water");
    if (!ground(type(d, water))) return false;
    if (set(d, water, "water")) {
      take(c, "water_bucket");
      give(e, "bucket");
    }
    return pose(e, s, "Irrigating", 2);
  }
  for (let i = 0; i < 25; i++) {
    const k = f.i++ % 25,
      x = (k % 5) - 2,
      z = Math.floor(k / 5) - 2;
    if (!x && !z) continue;
    const q = add(f, x, 0, z),
      soil = add(q, 0, -1),
      id = type(d, q);
    if (dist(center(q), e.location) > 4.8 || protectedAt(e, q, false)) continue;
    if (Math.abs(x) === 2 || Math.abs(z) === 2) {
      if (!soft(id) || dist(center(q), e.location) < 1.1) continue;
      if (!count(c, plank)) return need(s, wood);
      const gate = z === 2 && x === 0;
      if (set(d, q, gate ? "fence_gate" : "oak_fence", gate ? { open_bit: true } : {})) take(c, plank);
      return pose(e, s, "Fencing", 2);
    }
    if (["grass_block", "dirt"].includes(type(d, soil)) && soft(id)) {
      if (set(d, soil, "farmland")) wear(c, hoe);
      s.hand = hoe;
      return pose(e, s, "Tilling", 2);
    }
    if (type(d, soil) !== "farmland") continue;
    if (soft(id)) {
      const seed = Object.keys(crops).find((id) => count(c, id));
      if (!seed) {
        s.need = "seeds";
        continue;
      }
      if (set(d, q, crops[seed])) take(c, seed);
      delete s.need;
      return pose(e, s, "Planting " + seed, 2);
    }
    if (!Object.values(crops).includes(id)) continue;
    const b = block(d, q),
      growth = Number(b.permutation.getState("growth"));
    if (growth >= 7) {
      if (set(d, q, "air")) {
        const seed = Object.keys(crops).find((k) => crops[k] === id);
        give(e, seed, roll(2, 4));
        if (id === "wheat" || id === "beetroot") give(e, id);
      }
      return pose(e, s, "Harvesting " + id, 2);
    }
    if (count(c, "bone_meal") && Number.isFinite(growth)) {
      b.setPermutation(b.permutation.withState("growth", Math.min(7, growth + roll(2, 5))));
      take(c, "bone_meal");
      return pose(e, s, "Fertilizing", 2);
    }
  }
  f.established = true;
  f.i %= 25;
  s.farmAfter = now() + 100;
  return false;
}
