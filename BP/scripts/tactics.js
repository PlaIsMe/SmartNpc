import {
  add,
  center,
  config,
  face,
  floor,
  health,
  inv,
  now,
  pick,
  pose,
  set,
  soft,
  type,
  visible,
} from "./core.js";
import { best, count, give, slots, support, take, wear } from "./items.js";
import { move, protectedAt, sides, stand } from "./motion.js";

export function danger(e, s) {
  const d = e.dimension,
    p = e.location;
  const tnt = d.getEntities({ type: "minecraft:tnt", location: p, maxDistance: 8, closest: 1 })[0];
  if (tnt) {
    const q = tnt.location;
    return move(e, s, add(p, 2 * (p.x - q.x), 0, 2 * (p.z - q.z)), "Avoiding explosion", 0.34);
  }
  if (config.noGrief || s.coverAfter > now() || !e.isOnGround) return false;
  const arrows = d.getEntities({ type: "minecraft:arrow", location: p, maxDistance: 8, closest: 5 });
  for (const arrow of arrows) {
    if (arrow.getComponent("projectile")?.owner?.id === e.id) continue;
    const v = arrow.getVelocity(),
      a = arrow.location;
    const speed2 = v.x * v.x + v.z * v.z;
    if (speed2 < 0.01) continue;
    const t = ((p.x - a.x) * v.x + (p.z - a.z) * v.z) / speed2;
    if (t < 1 || t > 8 || Math.hypot(a.x + t * v.x - p.x, a.z + t * v.z - p.z) > 0.9) continue;
    const y = a.y + t * v.y - p.y;
    if (y < -0.5 || y > 2.7 || Math.random() > 0.45) continue;
    const q = add(
      floor(p),
      -Math.sign(Math.round(v.x / Math.sqrt(speed2))),
      0,
      -Math.sign(Math.round(v.z / Math.sqrt(speed2))),
    );
    const c = inv(e);
    if (protectedAt(e, q) || !stand(d, q) || count(c, support) < 2) continue;
    if (d.getEntities({ location: center(q), maxDistance: 1 }).some((a) => health(a))) continue;
    for (let i = 0; i < 2; i++) {
      const id = slots(c, support)[0].id,
        cell = add(q, 0, i);
      if (!soft(type(d, cell)) || !set(d, cell, id)) break;
      take(c, id);
    }
    s.coverAfter = now() + 160;
    return pose(e, s, "Blocking projectile", 2);
  }
  return false;
}
export function glide(e, s, admit) {
  const c = inv(e),
    d = e.dimension,
    p = e.location;
  if (!s.flight) {
    if (
      !admit ||
      s.flightAfter > now() ||
      s.job !== "EXPLORING" ||
      s.leader ||
      !e.isOnGround ||
      s.enemy ||
      health(e).currentValue < 14 ||
      !count(c, "elytra") ||
      !count(c, "firework_rocket")
    )
      return false;
    s.flightAfter = now() + 600;
    if (![2, 3, 4, 5].every((i) => soft(type(d, add(p, 0, i))))) return false;
    const [x, z] = pick(sides);
    for (let n = 24; n >= 12; n -= 4) {
      const q = add(floor(p), x * n, 0, z * n);
      if (!stand(d, q) || !visible(e, add(center(q), 0, 2))) continue;
      s.flight = { ...q, end: now() + 100 };
      take(c, "firework_rocket");
      s.nextGear = 0;
      e.applyImpulse({ x: x * 0.3, y: 0.8, z: z * 0.3 });
      return pose(e, s, "Rocket takeoff", 11);
    }
    return false;
  }
  const q = s.flight;
  if (e.isOnGround || e.isInWater || now() >= q.end || !count(c, "elytra")) {
    delete s.flight;
    s.nextGear = 0;
    wear(c, "elytra");
    return false;
  }
  face(e, q);
  const x = q.x + 0.5 - p.x,
    z = q.z + 0.5 - p.z,
    len = Math.max(1, Math.hypot(x, z)),
    v = e.getVelocity();
  const target = len > 4 ? 0.42 : 0.08;
  const lift = len > 5 && p.y - q.y < 5 ? 0.12 : -0.05;
  e.applyImpulse({ x: (x / len) * target - v.x, y: Math.max(0, lift - v.y), z: (z / len) * target - v.z });
  e.addEffect("slow_falling", 24, { showParticles: false });
  return pose(e, s, "Gliding", 11);
}
export function passage(e, s, a) {
  if (config.noGrief || !(s.stuck > 9) || s.passageAfter > now()) return false;
  const p = e.location,
    d = e.dimension;
  const x = a.location.x - p.x,
    z = a.location.z - p.z;
  const step = Math.abs(x) > Math.abs(z) ? [Math.sign(x), 0] : [0, Math.sign(z)];
  const q = add(floor(p), step[0], 0, step[1]);
  if (protectedAt(e, q) || visible(e, a.getHeadLocation())) return false;
  for (const dy of [1, 0]) {
    const cell = add(q, 0, dy),
      id = type(d, cell);
    if (!["stone", "deepslate", "dirt", "grass_block"].includes(id)) continue;
    if (
      sides.some(([x, z]) => /water|lava/.test(type(d, add(cell, x, 0, z)))) ||
      /water|lava|sand|gravel/.test(type(d, add(cell, 0, 1)))
    )
      continue;
    const c = inv(e),
      pickaxe = best(c, /_pickaxe$/);
    if (["stone", "deepslate"].includes(id) && !pickaxe) return false;
    if (set(d, cell, "air")) {
      give(e, { stone: "cobblestone", deepslate: "cobbled_deepslate" }[id] || "dirt");
      if (pickaxe) wear(c, pickaxe);
      s.passageAfter = now() + 24;
      return pose(e, s, "Clearing pursuit route", 2);
    }
  }
  return false;
}
