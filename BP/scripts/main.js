import { world, system, WeatherType, ScriptEventSource } from "@minecraft/server";
import {
  NPC,
  JOBS,
  config,
  live,
  day,
  dist,
  get,
  inv,
  now,
  pick,
  pose,
  roll,
  short,
  state,
  sync,
  tell,
  trait,
} from "./core.js";
import { roster } from "./data/roster.js";
import { chat } from "./data/chat.js";
import { plans } from "./data/plans.js";
import { dress, seed, slots } from "./items.js";
import { claims, claim, escape } from "./motion.js";
import { combat, hurt } from "./combat.js";
import { interrupt, weather, work } from "./work.js";
import { danger, glide } from "./tactics.js";
import { descend } from "./land.js";
import { social } from "./social.js";
import { clearCracks, stopDig } from "./mining.js";

let ready = false,
  cursor = 0;
const occupied = new Map(),
  named = new Map();
const reservation = (i) => "smart:name" + i;
function release(e, s) {
  live.delete(e.id);
  if (occupied.get(s.index) !== e.id) return;
  occupied.delete(s.index);
  claims.delete(e.id);
  world.setDynamicProperty(reservation(s.index), undefined);
  world.setDynamicProperty("smart:claim" + s.index, undefined);
  for (const entry of live.values()) {
    if (entry.s.leader === e.id) delete entry.s.leader;
    if (
      entry.e.isValid &&
      entry.e.dimension.id === e.dimension.id &&
      dist(entry.e.location, e.location) < 12 &&
      trait(entry.s, "CAUTIOUS") &&
      e.getComponent("health")?.currentValue === 0
    ) {
      tell(entry.e, "warn_death", e.nameTag);
      entry.s.runUntil = now() + 80;
    }
  }
}
export function selectJob(s) {
  const today = world.getDay();
  if (s.day === today && s.job) return;
  const jobs = s.interests.filter((x) => JOBS.includes(x));
  s.job =
    s.home && !s.home.complete && jobs.includes("BUILDING")
      ? "BUILDING"
      : s.farm && !s.farm.established && jobs.includes("FARMING")
        ? "FARMING"
        : pick(jobs);
  s.day = today;
  delete s.need;
}
export function register(e) {
  if (!ready || !e?.isValid || e.typeId !== NPC || live.has(e.id)) return;
  const saved = e.getDynamicProperty("smart:state");
  let s = saved ? JSON.parse(String(saved)) : undefined;
  if (!s) {
    const wanted = named.get(e.id);
    named.delete(e.id);
    const free = roster.map((_, i) => i).filter((i) => !occupied.has(i));
    const index = wanted?.index ?? pick(free);
    if (!free.includes(index) || (!wanted && occupied.size >= config.population)) {
      e.remove();
      return;
    }
    const [name, ...interests] = roster[index];
    s = {
      index,
      interests,
      boats: Math.random() < 0.35 ? roll(2, 3) : 0,
      status: "Arriving",
      since: now(),
      dim: e.dimension.id,
      depart: roll(config.minMinutes, config.maxMinutes) * 1200,
    };
    if (wanted?.plan) s.plan = wanted.plan;
    e.nameTag = name;
    selectJob(s);
    if (s.plan && trait(s, "BUILDING")) s.job = "BUILDING";
    seed(e, s);
    tell(e, "joined_game", name);
  } else if (occupied.has(s.index) && occupied.get(s.index) !== e.id) {
    e.remove();
    return;
  }
  // Reapply on load so existing worlds also receive their roster skins.
  e.setProperty("smart_npc:skin", s.index);
  stopDig(s);
  occupied.set(s.index, e.id);
  world.setDynamicProperty(reservation(s.index), e.id);
  s.owner = e.id;
  s.gear = {};
  s.nextGear = 0;
  delete s.pose;
  live.set(e.id, { e, s });
  claim(e, s);
  dress(e, s, true);
  sync(e, s);
}
world.afterEvents.entityLoad.subscribe(({ entity }) => register(entity));
world.afterEvents.entitySpawn.subscribe(({ entity }) => {
  if (entity.typeId === NPC) system.run(() => register(entity));
});
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
  live.delete(removedEntityId);
  clearCracks(removedEntityId);
});
world.afterEvents.weatherChange.subscribe((ev) => {
  weather.thunder = ev.newWeather === WeatherType.Thunder;
});
world.afterEvents.playerDimensionChange.subscribe(({ toDimension }) => {
  if (toDimension.id !== "minecraft:overworld" && !world.getDynamicProperty("smart:tier"))
    world.setDynamicProperty("smart:tier", 1);
});
world.afterEvents.entityHurt.subscribe(({ hurtEntity: e, damageSource }) => {
  const s = state(e);
  if (s) {
    delete s.invite;
    e.isSneaking = false;
    hurt(e, s, damageSource.damagingEntity);
  }
  for (const { s: a } of live.values())
    if (a.invite?.id === e.id) {
      delete a.invite;
      const actor = get(occupied.get(a.index));
      if (actor) actor.isSneaking = false;
    }
});
world.afterEvents.entityDie.subscribe(({ deadEntity: e, damageSource }) => {
  const killer = damageSource.damagingEntity;
  if (short(e) === "ender_dragon") world.setDynamicProperty("smart:tier", 2);
  if (killer?.isValid && state(killer)) tell(killer, "killer_taunt", e.nameTag || short(e));
  const s = state(e);
  if (!s) return;
  try {
    tell(e, "death_reaction", killer?.nameTag || short(killer));
    const c = inv(e);
    if (c)
      for (const { i, item } of slots(c)) {
        c.setItem(i);
        if (!config.noDrop) e.dimension.spawnItem(item, e.location);
      }
    interrupt(s);
  } finally {
    release(e, s);
  }
});
function tick(e, s, admit) {
  if (!e.isValid) {
    live.delete(e.id);
    return;
  }
  if (s.dim !== e.dimension.id) {
    interrupt(s);
    for (const key of [
      "home",
      "camp",
      "farm",
      "bed",
      "table",
      "furnace",
      "chest",
      "pillars",
      "column",
      "water",
      "to",
      "loot",
    ])
      delete s[key];
    s.dim = e.dimension.id;
    claim(e, s);
  }
  if (config.departure && !s.leader && !s.captain && !(s.remoteCheck > now())) {
    const close = e.dimension.getPlayers({ location: e.location, maxDistance: 64 }).length;
    s.remote = close ? 0 : (s.remote || 0) + 100;
    s.remoteCheck = now() + 100;
    if (s.remote >= s.depart) {
      tell(e, "leaving_game", e.nameTag);
      interrupt(s);
      release(e, s);
      e.remove();
      return;
    }
  }
  selectJob(s);
  if (admit || s.enemy || s.meal) delete s.hand;
  if (escape(e, s) || danger(e, s) || glide(e, s, admit && now() - s.since > 120 && day())) interrupt(s);
  else if (
    !combat(e, s) &&
    !(s.column?.length && (s.job !== "BUILDING" || s.leader || !day() || weather.thunder) && descend(e, s)) &&
    !social(e, s)
  ) {
    if (now() - s.since < 60 + ((s.index * 37) % 61)) pose(e, s, "Arriving");
    else if (admit) work(e, s);
    else if (!config.workers) {
      stopDig(s);
      pose(e, s, "Work paused");
    }
  }
  dress(e, s);
  sync(e, s);
}
system.runInterval(() => {
  if (!ready) return;
  const all = [...live.values()];
  for (let i = 0; i < all.length; i++) {
    const { e, s } = all[(cursor + i) % all.length];
    try {
      tick(e, s, i < config.workers);
    } catch (err) {
      if (e.isValid && !(s.errorAfter > now())) {
        s.errorAfter = now() + 200;
        console.error("Smart NPC " + e.nameTag + " " + err + " " + err.stack);
      }
    }
  }
  cursor = (cursor + Math.max(1, config.workers)) % Math.max(1, all.length);
}, 4);
world.afterEvents.worldLoad.subscribe(() => {
  const options = JSON.parse(String(world.getDynamicProperty("smart:options") || "{}"));
  for (const key of Object.keys(config)) if (key in options) config[key] = options[key];
  for (let i = 0; i < roster.length; i++) {
    const id = world.getDynamicProperty(reservation(i)),
      data = world.getDynamicProperty("smart:claim" + i);
    if (id) occupied.set(i, id);
    if (data) claims.set(id, JSON.parse(String(data)));
  }
  ready = true;
  for (const dim of ["overworld", "nether", "the_end"])
    for (const e of world.getDimension(dim).getEntities({ type: NPC })) register(e);
  console.warn("Smart NPC ready");
});
const limits = {
  population: [0, roster.length],
  workers: [0, 64],
  inviteChance: [0, 1],
  tier: [-1, 2],
  minMinutes: [1, 10080],
  maxMinutes: [1, 10080],
};
system.afterEvents.scriptEventReceive.subscribe((ev) => {
  const p = ev.sourceEntity;
  if (ev.sourceType !== ScriptEventSource.Server && p?.typeId !== "minecraft:player") return;
  const [key, v] = ev.message.trim().split(/\s+/);
  const out = (msg) =>
    p && "sendMessage" in p && typeof p.sendMessage === "function" ? p.sendMessage(msg) : console.warn(msg);
  if (ev.id === "smart_npc:option") {
    if (!Object.prototype.hasOwnProperty.call(config, key)) return out(JSON.stringify(config));
    let value;
    if (key === "locale" && Object.prototype.hasOwnProperty.call(chat, v)) value = v;
    if (typeof config[key] === "boolean" && ["true", "false"].includes(v)) value = v === "true";
    if (limits[key]) {
      const [lo, hi] = limits[key],
        n = Number(v);
      if (n >= lo && n <= hi && (key === "inviteChance" || Number.isInteger(n))) value = n;
    }
    if (
      value === undefined ||
      (key === "minMinutes" && Number(value) > config.maxMinutes) ||
      (key === "maxMinutes" && Number(value) < config.minMinutes)
    )
      return out("Invalid value for " + key);
    config[key] = value;
    world.setDynamicProperty("smart:options", JSON.stringify(config));
    out(key + " = " + value);
  }
  if (ev.id === "smart_npc:spawn" && p) {
    const index = roster.findIndex((entry) => entry[0].toLowerCase() === key.toLowerCase());
    if (index < 0 || occupied.has(index)) return out("Name unavailable");
    if (v && !Object.prototype.hasOwnProperty.call(plans, v)) return out("Unknown layout");
    const e = p.dimension.spawnEntity(NPC, p.location);
    named.set(e.id, { index, plan: v });
    register(e);
  }
});
