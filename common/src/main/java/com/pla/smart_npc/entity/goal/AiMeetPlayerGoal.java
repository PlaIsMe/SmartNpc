package com.pla.smart_npc.entity.goal;

import com.pla.smart_npc.ai.AiActionGuard;
import com.pla.smart_npc.ai.AiChatService;
import com.pla.smart_npc.ai.AiPlayerRequests;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.entity.ai.PathNavigationAi;
import com.pla.smart_npc.util.PlayerNpcAiWorkBudget;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;

import java.util.EnumSet;

/** Travel only to an agreed loaded meeting point, then approach the visible requester. */
public final class AiMeetPlayerGoal extends Goal {
    private final PlayerNpcEntity npc;
    private AiPlayerRequests requests;
    private AiPlayerRequests.Meeting meeting;
    private LivingEntity requester;
    private int nextPath;
    private boolean moved;

    public AiMeetPlayerGoal(PlayerNpcEntity npc) {
        this.npc = npc;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override public boolean canUse() {
        AiChatService chat = AiChatService.get(npc.getServer());
        if (chat == null) return false;
        requests = chat.playerRequests();
        meeting = requests.active(npc);
        if (meeting == null || !AiActionGuard.safe(npc)) return false;
        requester = requests.requester(npc, meeting);
        return requests.valid(npc, requester, meeting);
    }

    @Override public boolean canContinueToUse() {
        return requests.valid(npc, requester, meeting) && npc.getTarget() == null && !npc.isHealing()
                && !npc.isSleeping() && !npc.isOnFire() && !npc.isInWaterOrBubble() && !npc.isInLava()
                && !npc.isPassenger() && !npc.isTeamUpRequestPending() && npc.getUpwardEscapeTarget() == null;
    }

    @Override public void tick() {
        if (!canContinueToUse()) return;
        if (meeting.purpose() == AiPlayerRequests.Purpose.WAIT || meeting.purpose() == AiPlayerRequests.Purpose.PICKUP) {
            npc.getNavigation().stop();
            if (npc.distanceToSqr(requester) <= 256 && npc.hasLineOfSight(requester)) npc.getLookControl().setLookAt(requester, 45, 45);
            return;
        }
        boolean visible = npc.distanceToSqr(requester) <= 256 && npc.hasLineOfSight(requester);
        if (visible) {
            npc.getLookControl().setLookAt(requester, 45, 45);
            if (npc.distanceToSqr(requester) <= 16) {
                requests.arrive(npc, requester, meeting);
                return;
            }
        }
        if (npc.tickCount < nextPath) return;
        var destination = visible ? requester.blockPosition() : meeting.destination();
        if (!npc.level().hasChunkAt(destination) || !PlayerNpcAiWorkBudget.tryAcquireNavigationPathStart(npc)) return;
        nextPath = npc.tickCount + 20;
        var path = PathNavigationAi.createBoundedPath(npc, destination, 0.5F);
        if (path != null && npc.getNavigation().moveTo(path, 1.0D)) moved = true;
    }

    @Override public void stop() {
        if (moved) npc.getNavigation().stop();
        moved = false;
        nextPath = 0;
        meeting = null;
        requester = null;
    }
}
