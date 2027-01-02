import { world, system } from "@minecraft/server";
import { ActionFormData, ModalFormData } from "@minecraft/server-ui";
import { layout } from "./land.js";
import {
  add,
  NPC,
  ally,
  config,
  dist,
  face,
  get,
  inv,
  live,
  now,
  pose,
  short,
  state,
  sync,
  tell,
  trait,
  visible,
} from "./core.js";
import { ask, describe, nearby } from "./chat.js";
import { move } from "./motion.js";
import { gather, interrupt } from "./work.js";
import { stopDig } from "./mining.js";
import { hurt } from "./combat.js";

function looking(p, e) {
  const a = p.getHeadLocation(),
    b = e.getHeadLocation(),
    v = p.getViewDirection();
  const dot = (b.x - a.x) * v.x + (b.y - a.y) * v.y + (b.z - a.z) * v.z;
  return dot > dist(a, b) * 0.92 && visible(p, b);
}
export function invite(e, s, p) {
  if (!trait(s, "TEAMUP") || s.leader || s.enemy || !nearby(p, e)) return false;
  interrupt(s);
  s.invite = { id: p.id, end: now() + 80, cycles: 0, down: false };
  tell(e, "teamup_request", p.nameTag);
  if (p.typeId === "minecraft:player")
    p.sendMessage("Face " + e.nameTag + " and crouch twice in four seconds to team up.");
  return true;
}
export function social(e, s) {
  const p = get(s.leader);
  if (s.leader) {
    if (s.dig && (!p || p.dimension.id !== e.dimension.id || s.wait || !s.request ||
      s.requestEnd <= now() || s.request !== s.dig.goal || dist(p.location, e.location) >= 14)) stopDig(s);
    if (!p || p.dimension.id !== e.dimension.id || s.wait) return pose(e, s, "Waiting for leader");
    const l = dist(p.location, e.location);
    if (s.request && s.requestEnd > now() && l < 14 && gather(e, s, s.request)) return true;
    if (s.requestEnd <= now()) delete s.request;
    if (l > 3.5) return move(e, s, p.location, "Following " + p.nameTag, 0.27);
    face(e, p.location);
    return pose(e, s, "On watch");
  }
  const a = s.invite;
  if (a) {
    const other = get(a.id);
    if (!other || now() > a.end || !nearby(other, e)) {
      delete s.invite;
      e.isSneaking = false;
      s.socialAfter = now() + 600;
      return false;
    }
    const npc = state(other);
    face(e, other.location);
    e.isSneaking = (a.end - now()) % 16 < 8;
    if (npc) {
      if (npc.leader || npc.enemy || !trait(npc, "TEAMUP")) {
        delete s.invite;
        e.isSneaking = false;
        return false;
      }
      other.isSneaking = e.isSneaking;
      if (now() >= a.end - 44) a.cycles = 2;
    } else if (looking(other, e)) {
      if (a.down && !other.isSneaking) a.cycles++;
      a.down = other.isSneaking;
    } else a.down = false;
    if (a.cycles >= 2) {
      e.isSneaking = false;
      if (npc) {
        other.isSneaking = false;
        npc.leader = e.id;
        delete npc.invite;
        s.captain = true;
        sync(other, npc);
      } else s.leader = other.id;
      delete s.invite;
      s.socialAfter = now() + 600;
      tell(e, "teamup_accept", other.nameTag);
      return pose(e, s, "Team formed", 10);
    }
    return pose(e, s, "Inviting " + other.nameTag, e.isSneaking ? 6 : 0);
  }
  if (s.socialAfter > now()) return false;
  s.socialAfter = now() + 100;
  const options = { location: e.location, maxDistance: 6, closest: 2 };
  const player = e.dimension.getPlayers(options)[0];
  if (trait(s, "TEAMUP") && !s.captain && Math.random() < config.inviteChance) {
    const other =
      player ||
      e.dimension
        .getEntities({ ...options, type: NPC })
        .find((a) => a.id !== e.id && trait(state(a) || { interests: [] }, "TEAMUP") && !state(a).captain);
    if (other && visible(e, other.getHeadLocation()) && invite(e, s, other)) return true;
  }
  if (player && !s.met && visible(e, player.getHeadLocation())) {
    s.met = true;
    face(e, player.location);
    return pose(e, s, "Greeting", 10);
  }
  return false;
}
function observe(p, e) {
  if (!nearby(p, e)) return;
  const end = system.currentTick + 200;
  p.sendMessage("Crouch to stop watching. Your character stays here.");
  const task = system.runInterval(() => {
    try {
      if (
        system.currentTick < end &&
        p.isValid &&
        e.isValid &&
        !p.isSneaking &&
        p.dimension.id === e.dimension.id &&
        dist(p.location, e.location) < 16
      ) {
        const dir = e.getViewDirection(),
          head = e.getHeadLocation();
        const offset = { x: -dir.x, y: 0.35, z: -dir.z };
        const hit = e.dimension.getBlockFromRay(head, offset, { maxDistance: 3.5 });
        const length = hit ? Math.max(0.3, dist(head, hit.block.location) - 1) : 3;
        p.camera.setCamera("minecraft:free", {
          location: add(head, offset.x * length, 0.35 * length, offset.z * length),
          facingLocation: head,
        });
        return;
      }
    } catch (err) {
      console.warn("Smart NPC camera " + err);
    }
    system.clearRun(task);
    if (p.isValid) p.camera.clear();
  }, 2);
}
async function interact(p, e, inspect) {
  if (!nearby(p, e) || !state(e)) return;
  const s = state(e),
    info = describe(e);
  if (inspect) {
    const home = s.home ? s.home.name + " at " + [s.home.x, s.home.y, s.home.z].join(", ") : "No home";
    const progress = s.home
      ? "Plan " + s.home.i + " / " + layout(s.home.name).length + "   Deferred " + (s.home.deferred || 0)
      : "";
    const text = [
      progress,
      info.health + "/20 HP    •    " + info.job,
      info.activity,
      home,
      "Needs " + info.need,
      "Leader   " + (get(s.leader)?.nameTag || s.leader || "Independent"),
      s.interests.join(" · "),
      "",
      info.inventory.join("\n") || "Empty inventory",
      "",
      live.size + " loaded NPCs",
    ].join("\n");
    const r = await new ActionFormData()
      .title(e.nameTag)
      .body(text)
      .button("Refresh")
      .button("Observe for 10 seconds")
      .button("Close")
      .show(p);
    if (r.selection === 0) return interact(p, e, true);
    if (r.selection === 1) observe(p, e);
    return;
  }
  const form = new ActionFormData()
    .title(e.nameTag)
    .body(info.job + "    •    " + info.activity)
    .button("Talk")
    .button("Offer held item");
  if (s.leader === p.id) form.button(s.wait ? "Follow" : "Wait here").button("Leave team");
  else if (!s.leader && trait(s, "TEAMUP")) form.button("Team up");
  const r = await form.show(p);
  if (r.canceled || !nearby(p, e) || s.enemy) return;
  if (r.selection === 0 && config.chat) {
    const result = await new ModalFormData()
      .title("Talk to " + e.nameTag)
      .textField("Message", "What do you need?")
      .show(p);
    if (!result.canceled) ask(p, e, String(result.formValues[0]));
  } else if (r.selection === 1) {
    const c = inv(p),
      i = p.selectedSlotIndex,
      x = c.getItem(i);
    if (!x || short(x) === "smart_npc:player_npc_inspector") return;
    const one = x.clone();
    one.amount = 1;
    if (inv(e).addItem(one)) return;
    if (x.amount === 1) c.setItem(i);
    else {
      x.amount--;
      c.setItem(i, x);
    }
    p.sendMessage(e.nameTag + " accepted " + short(one) + ".");
  } else if (r.selection === 2) {
    if (s.leader === p.id) s.wait = !s.wait;
    else invite(e, s, p);
  } else if (r.selection === 3 && s.leader === p.id) {
    delete s.leader;
    delete s.wait;
    delete s.request;
  }
  if (e.isValid) sync(e, s);
}
world.beforeEvents.playerInteractWithEntity.subscribe((ev) => {
  if (ev.target.typeId !== NPC) return;
  ev.cancel = true;
  const p = ev.player,
    e = ev.target,
    inspect = ev.itemStack?.typeId === NPC + "_inspector";
  system.run(() => interact(p, e, inspect).catch((err) => console.warn("Smart NPC form " + err)));
});
function protect(p, b, broken) {
  for (const { e, s } of live.values()) {
    if (!e.isValid || e.dimension.id !== b.dimension.id || ally(s, p) || dist(p.location, e.location) > 24)
      continue;
    const bed = s.bed && dist(b.location, s.bed) === 0 && broken;
    if (!bed && (!s.chest || dist(b.location, s.chest) !== 0 || !trait(s, "CHEST_PROTECT"))) continue;
    tell(e, bed ? "broken_bed" : broken ? "owned_chest_broken" : "owned_chest_opened", p.name);
    hurt(e, s, p);
    if (broken) delete s[bed ? "bed" : "chest"];
  }
}
world.afterEvents.playerInteractWithBlock.subscribe((ev) => {
  if (ev.isFirstEvent && short(ev.block) === "chest") protect(ev.player, ev.block, false);
});
world.afterEvents.playerBreakBlock.subscribe((ev) => {
  protect(ev.player, ev.block, true);
  for (const { e, s } of live.values()) {
    if (!e.isValid || e.dimension.id !== ev.block.dimension.id) continue;
    for (const key of ["column", "pillars"]) {
      if (s[key]?.length) s[key] = s[key].filter((p) => dist(ev.block.location, p) !== 0);
    }
  }
});
