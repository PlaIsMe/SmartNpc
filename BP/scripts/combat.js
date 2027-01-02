import { EntityDamageCause, GameMode } from "@minecraft/server";
import {
  NPC,
  add,
  ally,
  center,
  config,
  dist,
  face,
  floor,
  get,
  health,
  inv,
  now,
  pose,
  roll,
  set,
  short,
  soft,
  state,
  tell,
  trait,
  type,
  visible,
} from "./core.js";
import { count, food, give, rank, slots, take, wear, weapon } from "./items.js";
import { move, protectedAt, sides, stand } from "./motion.js";
import { passage } from "./tactics.js";
import { interrupt } from "./work.js";

const family = (a, id) => a.getComponent("type_family")?.hasTypeFamily(id);
const monster = (a) => family(a, "monster");
function legal(e, s, a) {
  if (
    !a?.isValid ||
    a.id === e.id ||
    a.dimension.id !== e.dimension.id ||
    ally(s, a) ||
    !(health(a)?.currentValue > 0)
  )
    return false;
  if (a.typeId === "minecraft:player" && [GameMode.Creative, GameMode.Spectator].includes(a.getGameMode()))
    return false;
  return dist(a.location, e.location) < 26;
}
export function hurt(e, s, attacker) {
  if (!legal(e, s, attacker)) return;
  s.enemy = attacker.id;
  s.anger = now() + 240;
  delete s.invite;
  if (!(s.callAfter > now())) {
    s.callAfter = now() + 200;
    const allies = e.dimension
      .getEntities({ location: e.location, maxDistance: 15, type: NPC })
      .filter((a) => a.id !== e.id && ally(s, a));
    tell(e, allies.length ? "call_help" : "hurt_reaction", attacker.nameTag || short(attacker));
    for (const a of allies) {
      const other = state(a);
      if (other && legal(a, other, attacker)) {
        other.enemy = attacker.id;
        other.anger = now() + 120;
      }
    }
  }
}
function target(e, s) {
  const prev = get(s.enemy);
  if (s.anger > now() && legal(e, s, prev)) return prev;
  delete s.enemy;
  if (s.lookAfter > now()) return;
  s.lookAfter = now() + 16;
  const hunt = (t) => trait(s, "HUNT_" + t);
  let choice,
    score = 0;
  const power = (a) => health(a).currentValue + (a.typeId === NPC ? Math.max(0, rank(weapon(inv(a)))) : 0);
  for (const a of e.dimension.getEntities({ location: e.location, maxDistance: 14, closest: 20 })) {
    if (!legal(e, s, a) || !visible(e, a.getHeadLocation())) continue;
    const player = a.typeId === NPC || a.typeId === "minecraft:player";
    const hostile = monster(a),
      villager = family(a, "villager");
    let base = 0;
    if (trait(s, "CAUTIOUS") && (hostile || (player && !s.leader))) base = 18;
    else if (
      hostile &&
      (hunt("MONSTERS") || short(a) === "creeper") &&
      (health(e).currentValue >= 9 || power(a) <= power(e))
    )
      base = 17;
    else if (player && hunt("PLAYERS") && power(a) <= power(e) + 7 && Math.random() < 0.08)
      base = health(e).currentValue < 11 ? 9 : 15;
    else if (villager && hunt("VILLAGERS") && Math.random() < 0.02) base = 3;
    else if (family(a, "animal") && hunt("ANIMALS") && !count(inv(e), food)) base = 17;
    else if ((player || short(a) === "iron_golem") && trait(s, "TROLL_HIT") && Math.random() < 0.015) base = 8;
    if (!base) continue;
    const value = base + Math.random() * 3 - dist(a.location, e.location) * 0.35;
    if (value > score) {
      score = value;
      choice = a;
    }
  }
  if (choice) {
    s.enemy = choice.id;
    s.anger = now() + 135;
    return choice;
  }
}
export function eat(e, s) {
  const h = health(e),
    c = inv(e);
  if (!s.meal && h.currentValue < h.effectiveMax * 0.7 && !(s.eatAfter > now())) {
    const id = slots(c, food).sort((a, b) => Number(b.id.includes("golden")) - Number(a.id.includes("golden")))[0]
      ?.id;
    if (id) {
      s.meal = { id, end: now() + 32 };
      tell(e, "low_health");
    }
  }
  if (!s.meal) return false;
  const { end, id } = s.meal;
  s.hand = id;
  if (now() >= end) {
    if (take(c, id)) {
      const amount = id === "enchanted_golden_apple" ? 12 : id === "golden_apple" ? 8 : 4;
      h.setCurrentValue(Math.min(h.effectiveMax, h.currentValue + amount));
      if (id === "enchanted_golden_apple") {
        e.addEffect("resistance", 6000);
        e.addEffect("fire_resistance", 6000);
      }
      if (id.includes("golden")) {
        e.addEffect("regeneration", id.startsWith("enchanted") ? 400 : 100, { amplifier: 1 });
        e.addEffect("absorption", 2400, { amplifier: id.startsWith("enchanted") ? 3 : 0 });
      }
      s.eatAfter = now() + 100;
    }
    delete s.meal;
  }
  return pose(e, s, "Eating " + id, 4);
}
export function shoot(e, a) {
  const from = e.getHeadLocation(),
    to = a.getHeadLocation(),
    l = dist(from, to);
  if (!visible(e, to) || l < 1) return false;
  const dir = { x: (to.x - from.x) / l, y: (to.y - from.y) / l, z: (to.z - from.z) / l };
  const hit = e.dimension
    .getEntitiesFromRay(from, dir, { maxDistance: l, excludeTypes: ["minecraft:item"] })
    .find((r) => r.entity.id !== e.id && health(r.entity));
  if (hit && hit.entity.id !== a.id) return false;
  const arrow = e.dimension.spawnEntity("minecraft:arrow", add(from, dir.x * 0.8, dir.y * 0.8, dir.z * 0.8));
  const projectile = arrow.getComponent("projectile");
  projectile.owner = e;
  projectile.shoot({ x: dir.x * 1.8, y: dir.y * 1.8 + l * 0.018, z: dir.z * 1.8 });
  return true;
}
function flee(e, s, a) {
  const p = e.location,
    q = a.location,
    l = dist(p, q) || 1;
  return move(e, s, add(p, ((p.x - q.x) * 7) / l, 0, ((p.z - q.z) * 7) / l), "Fleeing", 0.34);
}
function utility(e, s, a, l) {
  const d = e.dimension,
    c = inv(e),
    p = e.location,
    q = a.location;
  if (s.utilityCombat > now()) return false;
  if (count(c, "shield") && l < 9 && Math.random() < 0.16) {
    e.triggerEvent("smart_npc:guard");
    s.guard = now() + roll(15, 38);
    s.utilityCombat = now() + 100;
    return pose(e, s, "Guarding", 5);
  }
  if (s.job === "FISHING" && l > 4 && l < 12 && count(c, "fishing_rod") && visible(e, a.getHeadLocation())) {
    a.applyImpulse({ x: (p.x - q.x) * 0.12, y: 0.28, z: (p.z - q.z) * 0.12 });
    wear(c, "fishing_rod");
    s.hand = "fishing_rod";
    s.utilityCombat = now() + 90;
    return pose(e, s, "Hooking target", 12);
  }
  if ((l > 12 || e.isInWater || health(e).currentValue < 6) && count(c, "ender_pearl")) {
    for (const [x, z] of sides) {
      const t = add(floor(health(e).currentValue < 6 ? p : q), x * 3, 0, z * 3);
      if (stand(d, t) && soft(type(d, t)) && e.tryTeleport(center(t), { checkForBlocks: true })) {
        take(c, "ender_pearl");
        s.utilityCombat = now() + 180;
        return pose(e, s, "Pearl escape", 12);
      }
    }
  }
  if (l < 4 && monster(a) && trait(s, "HUNT_MONSTERS") && count(c, "oak_boat") && !a.getComponent("riding")) {
    const boat = d.spawnEntity("minecraft:boat", q);
    s.utilityCombat = now() + 140;
    if (boat.getComponent("rideable")?.addRider(a)) {
      take(c, "oak_boat");
      return pose(e, s, "Boat trap", 2);
    }
    boat.remove();
  }
  if (
    !config.noGrief &&
    l < 4 &&
    !protectedAt(e, floor(q)) &&
    soft(type(d, q)) &&
    ["HUNT_PLAYERS", "HUNT_MONSTERS", "HUNT_VILLAGERS", "TROLL_HIT"].some((t) => trait(s, t)) &&
    Math.random() < 0.06
  ) {
    if (count(c, "flint_and_steel") && set(d, q, "fire")) {
      wear(c, "flint_and_steel");
      s.utilityCombat = now() + 200;
      s.hand = "flint_and_steel";
      return pose(e, s, "Igniting", 2);
    }
    if (count(c, "lava_bucket") && set(d, q, "lava")) {
      take(c, "lava_bucket");
      give(e, "bucket");
      s.utilityCombat = now() + 300;
      return pose(e, s, "Pouring lava", 2);
    }
  }
  return false;
}
export function combat(e, s) {
  if (s.guard && now() >= s.guard) {
    e.triggerEvent("smart_npc:lower");
    delete s.guard;
  }
  const a = target(e, s);
  if (eat(e, s)) {
    interrupt(s);
    return true;
  }
  if (!a) {
    delete s.draw;
    delete s.crit;
    return false;
  }
  interrupt(s);
  const c = inv(e),
    l = dist(a.location, e.location);
  face(e, a.location);
  if (
    trait(s, "CAUTIOUS") ||
    (trait(s, "COWARD") && health(e).currentValue <= 8) ||
    s.runUntil > now() ||
    (short(a) === "creeper" && l < 4)
  )
    return flee(e, s, a);
  if (s.guard) return pose(e, s, "Guarding", 5);
  if (utility(e, s, a, l)) return true;
  if (l > 4 && l <= 18 && count(c, "bow") && count(c, "arrow") && visible(e, a.getHeadLocation())) {
    s.hand = "bow";
    s.draw ??= now() + 20;
    if (now() >= s.draw && shoot(e, a)) {
      take(c, "arrow");
      wear(c, "bow");
      s.draw = now() + 32;
    }
    return pose(e, s, "Aiming", 3);
  }
  delete s.draw;
  if (l > 3 || !visible(e, a.getHeadLocation()))
    return passage(e, s, a) || move(e, s, a.location, "Pursuing", 0.31);
  if (s.cooldown > now()) return pose(e, s, "In combat", s.swing > now() ? 1 : 0);
  if (!s.crit && e.isOnGround && !e.isInWater && (count(c, "mace") || Math.random() < 0.2)) {
    e.applyImpulse({ x: 0, y: count(c, "mace") ? 0.63 : 0.42, z: 0 });
    s.crit = now() + 18;
    return pose(e, s, "Jump attack");
  }
  if (s.crit > now() && e.getVelocity().y > 0) return pose(e, s, "Jump attack");
  const crit =
    s.crit > now() &&
    !e.isOnGround &&
    e.getVelocity().y < 0 &&
    !e.isInWater &&
    !e.getEffect("blindness") &&
    !e.getEffect("levitation");
  delete s.crit;
  const w = crit && count(c, "mace") ? "mace" : weapon(c);
  s.hand = w;
  const damage = w === "mace" ? 8 : w ? Math.min(8, 3 + Math.ceil(rank(w) * 0.55)) : 1;
  s.cooldown = now() + (w?.endsWith("_axe") ? 20 : w ? 13 : roll(6, 14));
  s.swing = now() + 6;
  if (a.applyDamage(damage * (crit ? 1.5 : 1), { cause: EntityDamageCause.entityAttack, damagingEntity: e })) {
    if (w) wear(c, w);
    if (trait(s, "TROLL_HIT") && Math.random() < 0.22) s.runUntil = now() + 65;
  }
  return pose(e, s, crit ? "Critical hit" : "Attacking", 1);
}
