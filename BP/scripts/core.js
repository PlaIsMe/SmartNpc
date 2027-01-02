import { world, BlockPermutation } from "@minecraft/server";
import { chat } from "./data/chat.js";

export const NPC = "smart_npc:player_npc";
export const JOBS = ["BUILDING", "MINING", "FARMING", "FISHING", "EXPLORING"];
export const config = {
  chat: true,
  prefix: false,
  locale: "en_us",
  noGrief: false,
  noDrop: false,
  population: 12,
  workers: 6,
  inviteChance: 0.25,
  departure: true,
  minMinutes: 10,
  maxMinutes: 30,
  tier: -1,
};
export const live = new Map();
export const now = () => world.getAbsoluteTime();
export const pick = (a) => a[Math.floor(Math.random() * a.length)];
export const roll = (a, b) => a + Math.floor(Math.random() * (b - a + 1));
export const floor = ({ x, y, z }) => ({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) });
export const add = (p, x = 0, y = 0, z = 0) => ({ x: p.x + x, y: p.y + y, z: p.z + z });
export const center = (p) => add(p, 0.5, 0, 0.5);
export const dist = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
export const key = (p) => [p.x, p.y, p.z].join(",");
export const day = () => world.getTimeOfDay() < 12000;
export const short = (obj) => obj?.typeId?.replace(/^minecraft:/, "");
export const trait = (s, t) => s.interests.includes(t);
export const health = (e) => e.getComponent("health");
export const inv = (e) => e?.getComponent("inventory")?.container;
export const state = (e) => live.get(e.id)?.s;
export const get = (id) => (id ? world.getEntity(id) : undefined);
export const ally = (s, b) =>
  (!!s.owner && state(b)?.leader === s.owner) ||
  (!!s.leader && (s.leader === b.id || state(b)?.leader === s.leader));
export function block(d, p) {
  try {
    return d.getBlock(floor(p));
  } catch {
    return undefined;
  }
}
export const type = (d, p) => short(block(d, p));
export const soft = (id) =>
  ["air", "short_grass", "tallgrass", "fern", "snow_layer", "yellow_flower", "dandelion", "poppy"].includes(id);
export const ground = (id) =>
  [
    "grass_block",
    "dirt",
    "podzol",
    "stone",
    "coarse_dirt",
    "sand",
    "gravel",
    "deepslate",
    "andesite",
    "granite",
    "diorite",
  ].includes(id);
export function set(d, p, id, states = {}) {
  const b = block(d, p);
  if (!b || config.noGrief) return false;
  b.setPermutation(BlockPermutation.resolve("minecraft:" + id, states));
  return true;
}
export function tell(e, event, ...args) {
  if (!config.chat) return;
  const lines = (chat[config.locale] || chat.en_us)[event];
  if (!lines?.length) return;
  const candidates = lines.filter((entry) => {
    const [, speaker, target] = entry.split("|");
    const matches = (selector, id) => !selector || ["all", "DEFAULT", id, "minecraft:" + id].includes(selector);
    return matches(speaker, e.nameTag) && matches(target, args[0]);
  });
  if (!candidates.length) return;
  const line = pick(candidates)
    .split("|")[0]
    .replace(/%s/g, () => args.shift() ?? "friend");
  for (const p of e.dimension.getPlayers({ location: e.location, maxDistance: 48 }))
    p.sendMessage((config.prefix ? "[NPC] " : "") + "<" + e.nameTag + "> " + line);
}
export function pose(e, s, label, n = 0) {
  s.status = label;
  if (s.pose !== n || e.getProperty("smart_npc:pose") !== n) {
    s.pose = n;
    e.setProperty("smart_npc:pose", n);
  }
  return true;
}
export function face(e, p) {
  const a = e.location;
  e.setRotation({ x: 0, y: (Math.atan2(a.x - p.x, p.z - a.z) * 180) / Math.PI });
}
export function visible(e, p) {
  const eye = e.getHeadLocation(),
    len = dist(eye, p);
  if (len < 0.4) return true;
  const dir = { x: (p.x - eye.x) / len, y: (p.y - eye.y) / len, z: (p.z - eye.z) / len };
  const hit = e.dimension.getBlockFromRay(eye, dir, { maxDistance: len - 0.35, includePassableBlocks: false });
  return !hit || key(hit.block.location) === key(floor(p));
}
export function sync(e, s) {
  const json = JSON.stringify(s);
  if (e.getDynamicProperty("smart:state") !== json) e.setDynamicProperty("smart:state", json);
}
