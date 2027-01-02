import { system, world, ItemStack, ItemTypes, BlockPermutation } from "@minecraft/server";
import { roster } from "./data/roster.js";
import { plans } from "./data/plans.js";
import { chat } from "./data/chat.js";
import {
  NPC,
  JOBS,
  config,
  add,
  block,
  center,
  dist,
  floor,
  health,
  inv,
  live,
  now,
  pose,
  set,
  state,
  sync,
  type,
} from "./core.js";
import { seed, give, slots, count, take, makeGear, pickup, transfer, dress, wear } from "./items.js";
import { escape, move, claim, protectedAt } from "./motion.js";
import { build, farm, layout, crops, descend } from "./land.js";
import { glide, danger, passage } from "./tactics.js";
import { cook, fish, gather, work, storage } from "./work.js";
import { combat, eat, shoot, hurt } from "./combat.js";
import { invite, social } from "./social.js";
import { ask } from "./chat.js";
import { register, selectJob } from "./main.js";

let passed = 0,
  failed = 0;
function check(label, ok) {
  if (ok) {
    passed++;
    console.warn("TEST PASS " + label);
  } else {
    failed++;
    console.warn("TEST FAIL " + label);
  }
}
function* suite() {
  const d = world.getDimension("overworld"),
    p = { x: 0.5, y: 200, z: 0.5 };
  const platformCorners = [-15, 15].flatMap((x) => [-15, 15].map((z) => ({ x, y: 199, z })));
  const platformLoaded = () => platformCorners.every((corner) => block(d, corner)?.isValid);
  for (let attempt = 0; attempt < 80 && !platformLoaded(); attempt++) yield 5;
  if (!platformLoaded()) throw new Error("Test platform chunks did not finish loading");
  check(
    "spawn egg and inspector item registrations",
    !!ItemTypes.get(NPC + "_spawn_egg") && !!ItemTypes.get(NPC + "_inspector"),
  );
  const spawn = (offset = 0) => {
    const e = d.spawnEntity(NPC, add(p, offset));
    register(e);
    return e;
  };
  if (
    !d.runCommand("fill -15 199 -15 15 199 15 grass_block").successCount ||
    !d.runCommand("fill -15 198 -15 15 198 15 stone").successCount
  ) throw new Error("Could not place the test platform");
  d.runCommand("weather clear");
  const e = spawn(),
    other = spawn(-8),
    s = state(e),
    c = inv(e);
  check("unique identity and inventory", s && state(other).index !== s.index && c.size === 27);
  check("identity pool", roster.length === 47 && new Set(roster.map((r) => r[0])).size === 47);
  check(
    "template sets",
    Object.values(chat).length === 5 && Object.values(chat).every((l) => Object.keys(l).length === 18),
  );
  for (const job of JOBS) {
    s.interests = [job];
    s.day = -1;
    selectJob(s);
    check("daily " + job, s.job === job);
  }
  s.interests = ["FARMING", "FISHING"];
  for (const tier of [0, 1, 2]) {
    config.tier = tier;
    c.clearAll();
    seed(e, s);
    check("supply tier " + tier, count(c, "string") >= 3 && count(c, "water_bucket") === 1);
  }
  c.clearAll();
  give(e, "oak_log", 6);
  for (let i = 0; i < 12; i++) makeGear(e, s);
  check("craft chain", count(c, "crafting_table") && count(c, "wooden_pickaxe"));
  const first = slots(c, (id) => id === "wooden_pickaxe")[0].i;
  wear(c, "wooden_pickaxe");
  const worn = c.getItem(first);
  check("tool wear", worn.getComponent("durability").damage === 1);
  if (!count(c, "wooden_sword")) give(e, "wooden_sword");
  s.hand = "wooden_sword";
  dress(e, s, true);
  check(
    "hand command",
    e.runCommand("testfor @s[hasitem={item=wooden_sword,location=slot.weapon.mainhand}]").successCount === 1,
  );
  const chest = add(p, 0, 0, 3);
  set(d, chest, "chest");
  const box = inv(block(d, chest));
  c.clearAll();
  give(e, "dirt", 64 * 26);
  give(e, "diamond", 60);
  box.addItem(new ItemStack("diamond", 9));
  transfer(box, c);
  check("partial transfer retained", count(c, "diamond") === 64 && count(box, "diamond") === 5);
  c.clearAll();
  const named = new ItemStack("iron_sword");
  named.nameTag = "Gale";
  const drop = d.spawnItem(named, p);
  check("pickup component preservation", pickup(e, drop) && c.getItem(0).nameTag === "Gale");
  check("withdrawal atomic", !take(c, "iron_sword", 2) && count(c, "iron_sword") === 1);
  set(d, chest, "air");
  const tested = new Set();
  for (const name of Object.keys(plans)) {
    const parts = layout(name);
    for (const t of parts) {
      const key = t.id + JSON.stringify(t.states);
      if (tested.has(key)) continue;
      tested.add(key);
      try {
        BlockPermutation.resolve("minecraft:" + t.id, t.states);
      } catch (err) {
        check("permutation " + key + " " + err, false);
      }
    }
  }
  check(
    "67 nonempty layouts and " + tested.size + " distinct permutations",
    Object.keys(plans).length === 67 && Object.keys(plans).every((k) => layout(k).length),
  );
  const q = add(floor(p), 2);
  set(d, q, "oak_log");
  set(d, add(q, 0, 1), "oak_log");
  config.noGrief = true;
  check("grief setting", !gather(e, s, "wood") && !set(d, q, "air") && type(d, q) === "oak_log");
  config.noGrief = false;
  check("tree selection", gather(e, s, "wood") && s.dig);
  s.dig.end = 0;
  gather(e, s, "wood");
  check("logging", type(d, q) === "air" && count(c, "oak_log") === 1);
  set(d, add(q, 0, 1), "air");
  for (const id of ["coal", "iron", "gold", "copper", "diamond"]) {
    set(d, q, id + "_ore");
    s.search = {};
    if (id === "gold") {
      give(e, "stone_pickaxe");
      check("tier restriction", !gather(e, s, "ore"));
      s.search = {};
      give(e, "iron_pickaxe");
    }
    if (id === "coal") give(e, "stone_pickaxe");
    gather(e, s, "ore");
    if (s.dig) {
      s.dig.end = 0;
      gather(e, s, "ore");
    }
    check(id + " ore filter", id === "diamond" ? type(d, q) === "diamond_ore" : type(d, q) === "air");
  }
  set(d, q, "air");
  c.clearAll();
  give(e, "wooden_hoe");
  give(e, "water_bucket");
  give(e, "wheat_seeds", 16);
  give(e, "oak_planks", 30);
  s.farm = { x: 3, y: 200, z: 0, i: 0, r: 3 };
  claim(e, s);
  check("land ownership", protectedAt(other, q) && !protectedAt(e, q, false));
  for (let i = 0; i < 65; i++) farm(e, s);
  check(
    "irrigation and gate",
    type(d, add(s.farm, 0, -1)) === "water" && type(d, add(s.farm, 0, 0, 2)) === "fence_gate",
  );
  check("till plant", type(d, q) === "wheat" && type(d, add(q, 0, -1)) === "farmland");
  for (const [seedId, id] of Object.entries(crops)) {
    set(d, q, id, { growth: 7 });
    s.farm.i = 11;
    s.farmAfter = 0;
    const before = count(c, seedId);
    farm(e, s);
    check("harvest " + id, count(c, seedId) > before);
  }
  delete s.farm;
  claim(e, s);
  d.runCommand("fill 1 199 -2 5 199 2 grass_block");
  d.runCommand("fill 1 200 -2 5 200 2 air");
  s.home = { x: 0, y: 200, z: 0, name: "starter_spruce", i: 0, r: 4 };
  claim(e, s);
  c.clearAll();
  give(e, "oak_log", 64);
  give(e, "oak_planks", 64);
  give(e, "chest", 2);
  give(e, "bed");
  give(e, "torch", 12);
  give(e, "furnace");
  give(e, "crafting_table");
  for (let i = 0; i < 100 && s.home.i < layout(s.home.name).length; i++) build(e, s);
  check("structure progress", s.home.i > 5 && count(c, "oak_planks") < 64);
  build(e, s);
  check("starter home " + JSON.stringify(s.home), s.home.complete && s.bed && s.chest && s.furnace && s.table);
  const broken = add(floor(p), -2, 0, -3);
  set(d, broken, "air");
  s.checkHome = 0;
  build(e, s);
  check("starter repair", type(d, broken) === "stripped_spruce_log");
  delete s.home;
  delete s.bed;
  delete s.table;
  delete s.chest;
  claim(e, s);
  d.runCommand("fill -2 199 -4 6 199 4 grass_block");
  d.runCommand("fill -2 200 -4 6 208 4 air");
  c.clearAll();
  give(e, "coal", 2);
  give(e, "raw_iron");
  set(d, q, "furnace");
  s.furnace = q;
  check(
    "furnace input and fuel",
    cook(e, s) && count(inv(block(d, q)), "raw_iron") === 1 && count(c, "coal") === 1,
  );
  const water = add(floor(p), 0, -1, 3);
  set(d, water, "water");
  give(e, "fishing_rod");
  s.job = "FISHING";
  check("cast", fish(e, s) && !!s.cast);
  if (s.cast) {
    s.cast.bite = 0;
    fish(e, s);
    check("reel + XP", !s.cast && s.fishAfter > now() && d.getEntities({ type: "xp_orb" }).length);
  }
  give(e, "bread");
  health(e).setCurrentValue(8);
  check("eating starts", eat(e, s) && s.pose === 4);
  s.meal.end = 0;
  eat(e, s);
  check("4 HP and cooldown", health(e).currentValue === 12 && count(c, "bread") === 0 && !eat(e, s));
  for (const [id, hp] of [
    ["golden_apple", 12],
    ["enchanted_golden_apple", 16],
  ]) {
    health(e).setCurrentValue(4);
    give(e, id);
    s.eatAfter = 0;
    eat(e, s);
    s.meal.end = 0;
    eat(e, s);
    check(id + " heal", health(e).currentValue === hp);
  }
  s.interests = ["TEAMUP"];
  state(other).interests = ["TEAMUP"];
  other.teleport(add(p, -4));
  check("invite", invite(e, s, other));
  s.invite.end = now() + 20;
  social(e, s);
  check("NPC agreement", state(other).leader === e.id);
  hurt(other, state(other), e);
  check("ally ignored", !state(other).enemy);
  const victim = d.spawnEntity("minecraft:cow", add(p, -2));
  s.interests = ["CAUTIOUS"];
  hurt(e, s, victim);
  combat(e, s);
  check("cautious", s.status === "Fleeing" && health(victim).currentValue === 10);
  s.interests = ["HUNT_ANIMALS"];
  s.crit = now() - 1;
  combat(e, s);
  check("melee + swing", s.pose === 1 && health(victim).currentValue < 10);
  const hp = health(victim).currentValue;
  combat(e, s);
  check("attack cooldown", health(victim).currentValue === hp);
  e.clearVelocity();
  check("bow projectile", shoot(e, victim) && d.getEntities({ type: "arrow" }).length);
  victim.remove();
  delete s.enemy;
  sync(e, s);
  check("saved state", JSON.parse(e.getDynamicProperty("smart:state")).index === s.index);
  yield 20;
  const current = live.get(e.id);
  live.delete(e.id);
  yield 3;
  for (let i = 0; i < 16; i++) {
    pose(e, s, "Visual", i);
    yield 3;
    check("synced pose " + i + " got " + e.getProperty("smart_npc:pose"), e.getProperty("smart_npc:pose") === i);
  }
  live.set(e.id, current);
  const beforeRestart = state(e);
  sync(e, beforeRestart);
  live.delete(e.id);
  register(e);
  check(
    "rehydrate persisted job and name",
    state(e).job === beforeRestart.job && state(e).index === beforeRestart.index,
  );
  live.set(e.id, current);
  const tester = spawn(9);
  const ts = state(tester),
    tc = inv(tester),
    tp = floor(tester.location);
  ts.interests = ["BUILDING", "LOOTING"];
  ts.job = "BUILDING";
  ts.since = now() + 300;
  ts.day = world.getDay();
  tc.clearAll();
  yield 15;
  const roofStep = (t) => t.y === 5 && t.id.endsWith("_planks");
  const tall = Object.keys(plans).find((k) => layout(k).some(roofStep));
  const i = layout(tall).findIndex(roofStep),
    roof = layout(tall)[i];
  ts.home = { ...add(tp, 1 - roof.x, 0, -roof.z), r: 7, name: tall, i };
  give(tester, "dirt", 3);
  give(tester, "oak_planks", 10);
  build(tester, ts);
  check("raise work column", ts.column?.length === 1 && type(d, tp) === "dirt");
  yield 5;
  build(tester, ts);
  check("place high roof", type(d, add(tp, 1, 5)) === roof.id);
  check("descend and recover", descend(tester, ts) && count(tc, "dirt") === 3 && type(d, tp) === "air");
  set(d, add(tp, 1, 5), "air");
  delete ts.home;
  tc.clearAll();
  yield 7;
  const safeChest = add(tp, 2);
  set(d, safeChest, "chest");
  const cache = inv(block(d, safeChest));
  cache.addItem(new ItemStack("emerald", 4));
  check("loot ordinary chest", storage(tester, ts) && count(tc, "emerald") === 4);
  ts.chest = safeChest;
  ts.storeAfter = 0;
  cache.addItem(new ItemStack("bread", 3));
  check("restock food", storage(tester, ts) && count(tc, "bread") === 3);
  give(tester, "stone", 64 * 22);
  ts.storeAfter = 0;
  check("home deposit", storage(tester, ts) && count(cache, "stone") === 64);
  tc.clearAll();
  delete ts.chest;
  set(d, safeChest, "air");
  world.setTimeOfDay(15000);
  ts.utilityAfter = now() + 20;
  ts.pickAfter = now() + 20;
  give(tester, "chest");
  work(tester, ts);
  check("camp storage", ts.camp && ts.chest && type(d, ts.chest) === "chest" && !count(tc, "chest"));
  if (ts.chest) set(d, ts.chest, "air");
  delete ts.camp;
  delete ts.chest;
  claim(tester, ts);
  world.setTimeOfDay(1000);
  give(tester, "water_bucket");
  tester.setOnFire(5);
  check("fire bucket", escape(tester, ts) && type(d, tp) === "water" && count(tc, "bucket") === 1);
  if (ts.water) {
    yield 6;
    ts.water.after = 0;
    escape(tester, ts);
  }

  check("recover water", type(d, tp) === "air" && count(tc, "water_bucket") === 1);
  yield 24;
  tester.teleport(center(tp));
  yield 4;
  set(d, add(tp, 0, 1), "dirt");
  check("wall escape", escape(tester, ts) && type(d, add(tp, 0, 1)) === "air");
  const wall = add(tp, 1);
  set(d, wall, "stone");
  set(d, add(wall, 0, 1), "stone");
  const enemy = d.spawnEntity("minecraft:cow", center(add(tp, 3)));
  give(tester, "iron_pickaxe");
  ts.stuck = 16;
  check("pursuit clearing", passage(tester, ts, enemy) && type(d, add(wall, 0, 1)) === "air");
  set(d, wall, "air");
  ts.stuck = 0;
  give(tester, "bow");
  give(tester, "arrow", 3);
  enemy.teleport(center(add(tp, 5)));
  yield 2;
  hurt(tester, ts, enemy);
  ts.draw = 0;
  combat(tester, ts);
  check("draw and consume arrow", ts.pose === 3 && count(tc, "arrow") === 2);
  ts.interests = ["COWARD"];
  health(tester).setCurrentValue(7);
  combat(tester, ts);
  check("coward flee", ts.status === "Fleeing");
  health(tester).setCurrentValue(20);
  ts.job = "FISHING";
  give(tester, "fishing_rod");
  combat(tester, ts);
  check("combat rod", ts.pose === 12 && ts.utilityCombat > now());
  delete ts.enemy;
  enemy.remove();
  tester.clearVelocity();
  const explosive = d.spawnEntity("minecraft:tnt", center(add(tp, 2)));
  check("explosive response", danger(tester, ts) && ts.status === "Avoiding explosion");
  explosive.remove();
  tester.clearVelocity();
  tc.clearAll();
  ts.job = "EXPLORING";
  ts.interests = ["EXPLORING"];
  give(tester, "elytra");
  give(tester, "firework_rocket", 2);
  tester.teleport(p);
  yield 5;
  check("rocket launch", glide(tester, ts, true) && count(tc, "firework_rocket") === 1 && ts.pose === 11);
  tester.kill();
  for (const drop of d.getEntities({ type: "item" })) drop.remove();
  s.interests = ["EXPLORING"];
  s.job = "EXPLORING";
  s.since = now() + 1000;
  const start = e.location;
  for (let i = 0; i < 10; i++) {
    move(e, s, add(p, 0, 0, -7), "Moving");
    yield 4;
  }
  check("physical navigation", dist(start, e.location) > 2);
  config.workers = 0;
  c.clearAll();
  give(e, "diamond", 3);
  e.kill();
  yield 12;
  const drops = () =>
    d
      .getEntities({ type: "item" })
      .map((a) => a.getComponent("item").itemStack)
      .filter((t) => t.typeId === "minecraft:diamond")
      .reduce((n, x) => n + x.amount, 0);
  const before = drops();
  check("inventory drops " + before + " alive=" + live.has(e.id), before === 3 && !live.has(e.id));
  config.noDrop = true;
  const alt = inv(other);
  alt.clearAll();
  give(other, "diamond", 4);
  other.kill();
  yield 12;
  check("suppressed drops", drops() === before);
  config.workers = 6;
  const autonomous = spawn();
  const a = state(autonomous);
  a.interests = ["EXPLORING"];
  a.job = "EXPLORING";
  a.since = now() - 200;
  inv(autonomous).clearAll();
  set(d, add(p, -2), "oak_log");
  set(d, add(p, -2, 1), "oak_log");
  for (const item of d.getEntities({ type: "item" })) item.remove();
  yield 95;
  check("live scheduler logging", count(inv(autonomous), "oak_log") + count(inv(autonomous), "oak_planks") > 0);
  const leaderTest = spawn(5);
  const leaderState = state(leaderTest);
  leaderState.leader = autonomous.id;
  leaderState.interests = ["TEAMUP"];
  check("follow leader", social(leaderTest, leaderState) && leaderState.status.startsWith("Following"));
  leaderState.wait = true;
  social(leaderTest, leaderState);
  check("wait for leader", leaderState.status === "Waiting for leader");
  delete leaderState.leader;
  leaderState.remoteCheck = 0;
  leaderState.depart = 50;
  yield 8;
  check("remote departure", !leaderTest.isValid);

}
system.afterEvents.scriptEventReceive.subscribe(({ id }) => {
  if (id !== "smart_test:start") return;
  const gen = suite();
  function advance() {
    try {
      const { value, done } = gen.next();
      if (!done) {
        system.runTimeout(advance, value);
        return;
      }
    } catch (err) {
      check("exception " + err + " " + err.stack, false);
    }
    console.warn("TEST DONE " + passed + " passed, " + failed + " failed");
  }
  advance();
});
