import { BlockVolume, world } from "@minecraft/server";
import {
  add,
  center,
  config,
  dist,
  face,
  floor,
  ground,
  inv,
  key,
  now,
  pose,
  soft,
  type,
  set,
  live,
} from "./core.js";
import { slots, support, take, give, count } from "./items.js";

export const sides = [
  [1, 0],
  [-1, 0],
  [0, 1],
  [0, -1],
];
export const claims = new Map();
export function claim(e, s) {
  const info = { id: e.id, dim: e.dimension.id, sites: [s.home, s.farm, s.camp].filter(Boolean) };
  claims.set(e.id, info);
  world.setDynamicProperty("smart:claim" + s.index, JSON.stringify(info));
}
export function protectedAt(e, p, own = true) {
  for (const info of claims.values()) {
    if (info.dim !== e.dimension.id || (!own && info.id === e.id)) continue;
    for (const a of info.sites)
      if (Math.abs(p.y - a.y) <= 12 && Math.abs(p.x - a.x) <= a.r && Math.abs(p.z - a.z) <= a.r) return true;
  }
  return false;
}
export function scan(e, ids, r = 8, below = 3, above = 4, accept = (_point) => true) {
  const p = floor(e.location),
    d = e.dimension;
  const volume = new BlockVolume(add(p, -r, -below, -r), add(p, r, above, r));
  let closest,
    score = Infinity;
  const blocks = d.getBlocks(volume, { includeTypes: ids.map((id) => "minecraft:" + id) }, true);
  for (const q of blocks.getBlockLocationIterator()) {
    const delta = dist(q, p);
    if (delta < score && accept(q)) {
      closest = q;
      score = delta;
    }
  }
  return closest;
}
const hazard = (id) => !id || /lava|fire|magma|cactus|powder_snow|berry_bush|campfire/.test(id);
const pass = (id) =>
  soft(id) ||
  id === "water" ||
  id === "flowing_water" ||
  id === "torch" ||
  id === "ladder" ||
  id === "wheat" ||
  id === "carrots" ||
  id === "potatoes" ||
  id === "beetroot";
export function stand(d, p) {
  const under = type(d, add(p, 0, -1));
  return (
    !hazard(under) && !soft(under) && !/fence|wall$/.test(under) && pass(type(d, p)) && pass(type(d, add(p, 0, 1)))
  );
}
// Local, bounded best-first search. Keep the first step and replan after a jump.
function step(d, from, to) {
  const open = [{ p: from, g: 0, f: 0 }],
    seen = new Set([key(from)]);
  let best;
  for (let i = 0; i < 24 && open.length; i++) {
    open.sort((a, b) => b.f - a.f);
    const cur = open.pop();
    if (cur.first && (!best || dist(cur.p, to) < dist(best.p, to))) best = cur;
    if (dist(cur.p, to) < 1.35) break;
    for (const [x, z] of sides) {
      for (const y of [0, 1, -1, -2]) {
        const p = add(cur.p, x, y, z);
        if (seen.has(key(p))) break;
        if (!stand(d, p)) continue;
        if (y === 1 && !pass(type(d, add(cur.p, 0, 2)))) break;
        seen.add(key(p));
        const g = cur.g + 1 + Math.abs(y) * 0.35;
        open.push({ p, g, first: cur.first || p, f: g + dist(p, to) * 1.4 });
        break;
      }
    }
  }
  return best?.first;
}
export function move(e, s, target, label, speed = 0.22) {
  const p = e.location,
    d = e.dimension,
    base = floor(p);
  const cache = live.get(e.id) ?? {};
  if (!cache.last || dist(p, cache.last) > 0.6) {
    cache.last = p;
    s.stuck = 0;
  } else s.stuck = (s.stuck || 0) + 1;
  let next = target;
  const dx = target.x - p.x,
    dz = target.z - p.z,
    len = Math.hypot(dx, dz) || 1;
  const ahead = floor(add(p, (dx / len) * 0.85, 0, (dz / len) * 0.85));
  if (!stand(d, ahead) || s.stuck > 5) {
    if (!cache.step || now() >= cache.until || dist(center(cache.step), p) < 0.35) {
      cache.step = step(d, base, target);
      cache.until = now() + 10;
    }
    if (cache.step) next = center(cache.step);
    else if (!e.isInWater) return pose(e, s, "Blocked • " + label);
  }
  face(e, next);
  const x = next.x - p.x,
    z = next.z - p.z,
    l = Math.hypot(x, z) || 1;
  const jump = next.y > base.y + 0.5 && e.isOnGround;
  const v = e.getVelocity();
  if (Math.hypot(v.x, v.z) < 0.29)
    e.applyImpulse({ x: (x / l) * speed, y: jump ? 0.43 : e.isInWater ? 0.12 : 0, z: (z / l) * speed });
  return pose(e, s, label);
}
export function escape(e, s) {
  const p = floor(e.location),
    d = e.dimension,
    c = inv(e);
  if (s.water) {
    if (now() < s.water.after) return pose(e, s, "Landing");
    if (type(d, s.water) === "water" && count(c, "bucket") && dist(p, s.water) < 5 && set(d, s.water, "air")) {
      take(c, "bucket");
      give(e, "water_bucket");
    }
    delete s.water;
  }
  if (config.noGrief) return false;
  if (
    count(c, "water_bucket") &&
    !d.id.includes("nether") &&
    (e.getComponent("onfire") || (e.getVelocity().y < -0.65 && ground(type(d, add(p, 0, -2)))))
  ) {
    const q = e.isOnGround ? p : add(p, 0, -1);
    if (soft(type(d, q)) && !protectedAt(e, q) && set(d, q, "water")) {
      take(c, "water_bucket");
      give(e, "bucket");
      s.water = { ...q, after: now() + 16 };
      e.extinguishFire();
      return pose(e, s, "Water rescue", 2);
    }
  }
  if (!e.isOnGround || protectedAt(e, p)) return false;
  for (const q of [p, add(p, 0, 1)]) {
    const id = type(d, q);
    if (ground(id) && !sides.some(([x, z]) => hazard(type(d, add(q, x, 0, z)))) && set(d, q, "air")) {
      give(e, id === "stone" ? "cobblestone" : id === "grass_block" ? "dirt" : id);
      return pose(e, s, "Breaking free", 2);
    }
  }
  if (!(s.stuck > 6) || !soft(type(d, p)) || !soft(type(d, add(p, 0, 2)))) return false;
  if (sides.some(([x, z]) => [0, 1, -1].some((y) => stand(d, add(p, x, y, z))))) return false;
  if ((s.pillars?.length || 0) >= 6) return false;
  const item = slots(c, support)[0];
  if (!item || !e.tryTeleport(center(add(p, 0, 1)), { checkForBlocks: true })) return false;
  if (set(d, p, item.id)) {
    take(c, item.id);
    (s.pillars ??= []).push({ ...p, id: item.id });
  }
  s.stuck = 0;
  return pose(e, s, "Pillaring out", 2);
}
export function cleanup(e, s) {
  const list = s.pillars;
  if (!list?.length || config.noGrief) return false;
  const p = list[list.length - 1];
  if (dist(p, e.location) > 4 || dist(center(add(p, 0, 1)), e.location) < 1.1 || protectedAt(e, p)) return false;
  if (type(e.dimension, p) === p.id && set(e.dimension, p, "air")) give(e, p.id);
  list.pop();
  return pose(e, s, "Removing pillar", 2);
}
