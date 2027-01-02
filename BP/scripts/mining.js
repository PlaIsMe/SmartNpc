import { system } from "@minecraft/server";
import { center, config, dist, now, type } from "./core.js";

// Display only. The work scheduler still validates the harvest and owns all drops.
const overlays = new Map();
let task;

export function clearCracks(owner) {
  const entry = overlays.get(owner);
  if (!entry) return;
  overlays.delete(owner);
  if (entry.marker.isValid) entry.marker.remove();
  if (!overlays.size) {
    system.clearRun(task);
    task = undefined;
  }
}

export function stopDig(s) {
  clearCracks(s.owner);
  delete s.dig;
}

function advance() {
  const tick = now();
  for (const [owner, entry] of overlays) {
    const { e, s, q, marker, target } = entry;
    if (!e.isValid || !marker.isValid || q !== s.dig || q.end === undefined) {
      clearCracks(owner);
      continue;
    }
    if (
      config.noGrief || tick > q.end + 40 || e.dimension.id !== marker.dimension.id ||
      dist(e.getHeadLocation(), target) > 4.6 || type(e.dimension, q) !== q.id
    ) {
      stopDig(s);
      continue;
    }
    const stage = Math.min(9, Math.max(0, Math.floor(10 * (tick - q.began) / q.duration)));
    if (stage !== entry.stage) {
      marker.setProperty("smart_npc:stage", stage);
      entry.stage = stage;
    }
  }
}

export function showCracks(e, s, target) {
  const q = s.dig;
  if (q.id === "short_grass" || overlays.get(e.id)?.q === q) return;
  clearCracks(e.id);
  const marker = e.dimension.spawnEntity("smart_npc:cracks", center(q));
  marker.setRotation({ x: 0, y: 0 });
  overlays.set(e.id, { e, s, q, marker, target, stage: 0 });
  task ??= system.runInterval(advance, 1);
}
