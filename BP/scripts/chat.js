import { config, dist, inv, now, state } from "./core.js";
import { slots, food } from "./items.js";

export function nearby(p, e) {
  return p.isValid && e.isValid && p.dimension.id === e.dimension.id && dist(p.location, e.location) < 7;
}
function reply(p, e, text) {
  if (!nearby(p, e)) return;
  const s = state(e);
  s.memory = { who: p.id, text: text.slice(0, 130) };
  p.sendMessage("<" + e.nameTag + "> " + text);
}
export function describe(e) {
  const s = state(e);
  return {
    name: e.nameTag,
    job: s.job,
    traits: s.interests,
    activity: s.status,
    health: Math.ceil(e.getComponent("health").currentValue),
    need: s.need || "none",
    inventory: slots(inv(e)).map((x) => x.item.amount + " " + x.id),
  };
}
export function ask(p, e, raw) {
  if (!nearby(p, e) || !config.chat || !raw) return;
  const s = state(e),
    line = raw.trim().slice(0, 160),
    ctx = describe(e);
  const say = (text) => reply(p, e, text);
  if (!line || s.chatAfter > now()) return;
  s.chatAfter = now() + 15;
  const leader = p.id === s.leader;
  if (/^(follow|come|resume|stop|wait|stay|gather|mine|give)\b/i.test(line)) {
    if (!leader) return say("I only take orders from my team leader.");
    if (/^(stop|wait|stay)/i.test(line)) {
      s.wait = true;
      delete s.request;
      return say("I'll wait here.");
    }
    s.wait = false;
    if (/^give/i.test(line)) {
      const x = slots(inv(e), (id) => line.toLowerCase().includes(id) || (/food/i.test(line) && food(id)))[0];
      if (!x) return say("I don't have that.");
      const one = x.item.clone();
      one.amount = 1;
      const dest = inv(p);
      if (dest.addItem(one)) return say("Your inventory is full.");
      if (x.item.amount === 1) inv(e).setItem(x.i);
      else {
        x.item.amount--;
        inv(e).setItem(x.i, x.item);
      }
      return say("Here, take my " + x.id + ".");
    }
    const job = /wood|logs/i.test(line)
      ? "wood"
      : /stone/i.test(line)
        ? "stone"
        : /ore/i.test(line)
          ? "ore"
          : undefined;
    if (job && /^(mine|gather)/i.test(line)) {
      if (job === "ore" && s.job !== "MINING") return say("I'm not mining today.");
      s.request = job;
      s.requestEnd = now() + 600;
      return say("I'll look for " + job + ".");
    }
    delete s.request;
    return say("I'm with you.");
  }
  if (/^(inventory|items|carrying)\b/i.test(line)) return say(ctx.inventory.join(", ") || "My bag is empty.");
  if (/^(home|where is home)/i.test(line) && s.home)
    return say("Home is near " + [s.home.x, s.home.y, s.home.z].join(", ") + ".");
  if (/need|help/i.test(line)) return say(s.need ? "I'm short of " + s.need + "." : "I'm all set for now.");
  if (/health|hurt/i.test(line)) return say("I have " + ctx.health + " health left.");
  if (/remember|last time/i.test(line) && s.memory?.who === p.id) return say("I said " + s.memory.text);
  say("Hi " + p.name + ". Today's job is " + s.job.toLowerCase() + ". " + s.status + ".");
}
