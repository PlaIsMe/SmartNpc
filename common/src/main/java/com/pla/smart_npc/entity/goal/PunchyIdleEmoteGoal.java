package com.pla.smart_npc.entity.goal;

import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.PunchyNpcEmote;
import net.minecraft.world.entity.ai.goal.Goal;

/** A cosmetic action that never claims movement, look or target controls. */
public final class PunchyIdleEmoteGoal extends Goal {
    private final PlayerNpcEntity npc;
    private final CanUseThrottle throttle = new CanUseThrottle();
    private int nextEmoteTick;
    private int endTick;

    public PunchyIdleEmoteGoal(PlayerNpcEntity npc) {
        this.npc = npc;
        this.nextEmoteTick = 100 + Math.floorMod(npc.getUUID().hashCode(), 201);
    }

    @Override
    public boolean canUse() {
        return this.npc.tickCount >= this.nextEmoteTick && this.throttle.canCheck(this.npc)
                && this.npc.canPlayPunchyIdleEmote();
    }

    @Override
    public void start() {
        PunchyNpcEmote emote = PunchyNpcEmote.random(this.npc.getRandom());
        this.endTick = this.npc.tickCount + emote.durationTicks();
        this.nextEmoteTick = this.endTick + 200 + this.npc.getRandom().nextInt(401);
        this.npc.setPunchyEmote(emote);
    }

    @Override
    public boolean canContinueToUse() {
        return this.npc.tickCount < this.endTick && this.npc.canPlayPunchyIdleEmote();
    }

    @Override
    public void stop() {
        this.npc.setPunchyEmote(null);
    }
}
