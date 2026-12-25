package com.pla.smart_npc.ai;

import com.pla.smart_npc.clazz.PlayerNpcInterest;
import com.pla.smart_npc.entity.PlayerNpcEntity;
import com.pla.smart_npc.util.PlayerNpcTeamUpManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiPredicate;

/** Prepare server-authorized options. Only a validated model reply can commit a proposed request. */
public final class AiPlayerRequests {
    public enum Purpose { GIFT, CHALLENGE, VISIT, SEND_COORDS, CONFIRM, WAIT, PICKUP }
    public record Meeting(UUID requester, Purpose purpose, AiAction gift, BlockPos destination, int expires) {}
    private final Map<UUID, Meeting> meetings = new HashMap<>();
    private final AiChatService chat;
    private final AiConfig config;

    AiPlayerRequests(AiChatService chat, AiConfig config) {
        this.chat = chat;
        this.config = config;
    }

    enum Decision { CONVERSATION, ACCEPTED, DECLINED, TOO_FAR }

    /** Kept with the pending ticket on the server. Only the action and facts go to inference. */
    record Offer(AiAction action, String facts, BiPredicate<PlayerNpcEntity, LivingEntity> commit, Decision outcome) {
        Offer(AiAction action, String facts, BiPredicate<PlayerNpcEntity, LivingEntity> commit) {
            this(action, facts, commit, commit == null ? Decision.CONVERSATION : Decision.ACCEPTED);
        }
        static Offer decline(String facts) { return new Offer(AiAction.none(), facts, null, Decision.DECLINED); }
        static Offer speech(String facts) { return new Offer(AiAction.none(), facts, null); }
        static Offer decision(String facts, BiPredicate<PlayerNpcEntity, LivingEntity> commit) {
            return new Offer(new AiAction(AiAction.Type.ACCEPT_REQUEST, null, null, 0), facts, commit);
        }
    }

    private static final AiAction ASK_COORDINATES = new AiAction(AiAction.Type.ASK_COORDINATES, null, null, 0);
    private static final String LOCATION_REQUIRED = "You cannot see the requester. Ask a short question for their XYZ coordinates before travelling.";

    private static Offer unwilling() {
        return Offer.decline("You decided to decline this request. Refuse briefly without promising any action.");
    }

    private static Offer unavailable() {
        return Offer.decline("You cannot perform this request right now. Explain briefly without promising it.");
    }

    private boolean tooFar(double distanceSquared) {
        return distanceSquared > config.meetingRadius * config.meetingRadius;
    }

    private boolean canMeet(PlayerNpcEntity npc, LivingEntity other) {
        Meeting current = meetings.get(npc.getUUID());
        return current == null ? meetings.size() < 64 : current.requester().equals(other.getUUID()) && other instanceof ServerPlayer;
    }

    private boolean meet(PlayerNpcEntity npc, LivingEntity other, Purpose purpose, AiAction gift, BlockPos pos) {
        if (!canMeet(npc, other) || pos != null && (tooFar(npc.distanceToSqr(other)) || !npc.level().hasChunkAt(pos))) return false;
        meetings.put(npc.getUUID(), new Meeting(other.getUUID(), purpose, gift, pos, npc.getServer().getTickCount() + 900));
        return true;
    }

    private Offer outOfRange(double distanceSquared) {
        int blocks = (int) Math.ceil(Math.sqrt(distanceSquared));
        String facts = "The trip requires " + blocks + " blocks. Your travel limit is " + config.meetingRadius
                + " blocks. You are staying put. Explain briefly that the destination is too far away.";
        return new Offer(AiAction.none(), facts, null, Decision.TOO_FAR);
    }

    private Offer blockedLocation(PlayerNpcEntity npc, LivingEntity other, BlockPos pos) {
        Vec3 center = Vec3.atCenterOf(pos);
        double distance = Math.max(npc.distanceToSqr(center), npc.distanceToSqr(other));
        if (tooFar(distance)) return outOfRange(distance);
        if (other.distanceToSqr(center) > 64 || !npc.level().hasChunkAt(pos))
            return Offer.decline("The coordinates are invalid. Ask for their correct XYZ.");
        return null;
    }

    Offer prepare(PlayerNpcEntity npc, ServerPlayer player, String message, boolean remote) {
        if (AiGroupChat.isAddressedToGroup(message)) return null;
        String text = AiRequestText.withoutName(AiRequestText.normalize(message), npc.getName().getString());
        if (!config.actionsEnabled || AiLocalizedRequests.negativeRequest(text)) return null;
        text = AiLocalizedRequests.canonical(text);
        Meeting current = meetings.get(npc.getUUID());
        if (current != null && current.requester().equals(player.getUUID())) {
            if (text.matches(".*\\b(?:cancel|never mind|nevermind|stop|truce|leave me alone|don't come)\\b.*"))
                return Offer.decision("Cancel the planned meeting.", (n, p) -> meetings.remove(n.getUUID(), current));
            int[] coords = AiRequestText.coordinates(AiLocalizedRequests.coordinateReply(text));
            if (coords != null && current.destination() == null) {
                BlockPos pos = new BlockPos(coords[0], coords[1], coords[2]);
                Offer blocked = blockedLocation(npc, player, pos);
                if (blocked != null) return blocked;
                return Offer.decision("These are valid coordinates for your meeting. Confirm you are heading there.", (n, p) ->
                        meetings.get(n.getUUID()) == current && blockedLocation(n, p, pos) == null && eligible(n, p, current)
                                && meet(n, p, current.purpose(), current.gift(), pos));
            }
        }
        if (AiRequestText.conversationOnly(text)) return Offer.speech("Conversation only. No action is requested or authorized.");
        if (remote && !AiDialogueIntent.peace(text) && (AiRequestText.challenge(text) || AiDialogueIntent.insult(text))) {
            if (!chat.interactions().mayChallenge(npc, player) || !canMeet(npc, player)) return unavailable();
            if (npc.getRandom().nextDouble() >= config.attackRequesterChance) return unwilling();
            return new Offer(ASK_COORDINATES, LOCATION_REQUIRED, (n, p) ->
                    chat.interactions().mayChallenge(n, (ServerPlayer) p) && meet(n, p, Purpose.CHALLENGE, null, null));
        }
        if (!remote) {
            Offer combat = chat.interactions().combatOffer(npc, player, text);
            if (combat != null) return combat;
        }
        if (AiRequestText.emote(text)) {
            if (!npc.isYsmActive()) return Offer.decline("You have no active YSM model. Explain that you cannot play an emote.");
            if (remote || !npc.canPerformChatGesture()) return unavailable();
            if (npc.getRandom().nextDouble() >= config.ysmEmoteChance) return unwilling();
            boolean dance = text.contains("dance");
            return new Offer(new AiAction(AiAction.Type.SOCIAL_EMOTE, "PLAYER", null, 0),
                    dance ? "You accepted. You are dancing right now. Show your excitement about dancing." : "You are about to play an emote. Respond playfully.",
                    (n, p) -> n.isYsmActive() && n.canPerformChatGesture() && chat.emote(n, (ServerPlayer) p, dance));
        }
        if (!remote && AiRequestText.team(text)) {
            if (npc.isTeamAlliedWith(player)) return Offer.speech("You are already teammates.");
            if (!npc.hasInterest(PlayerNpcInterest.TEAMUP) || !AiActionGuard.safe(npc)) return unavailable();
            if (npc.getRandom().nextDouble() >= config.teamUpChance) return unwilling();
            return Offer.decision("The player offered to team up and you are willing to join them.", (n, p) -> joinTeam(n, (ServerPlayer) p));
        }
        if (text.matches("(?:(?:can you|please|pls) )?(?:come here|come to me|find me|come over|come closer)(?: please| pls)?")) {
            if (!AiActionGuard.authorized(npc, player) || !canMeet(npc, player)) return unavailable();
            if (!remote && tooFar(npc.distanceToSqr(player))) return outOfRange(npc.distanceToSqr(player));
            return new Offer(remote ? ASK_COORDINATES : new AiAction(AiAction.Type.APPROACH_ENTITY, "PLAYER", null, 0),
                    remote ? LOCATION_REQUIRED : "You can walk to the player.",
                    (n, p) -> AiActionGuard.authorized(n, (ServerPlayer) p) && meet(n, p, Purpose.VISIT, null, remote ? null : p.blockPosition()));
        }
        AiAction item = AiRequestText.item(text);
        if (item != null && item.type() == AiAction.Type.GIVE_ITEM) return giftOffer(npc, player, item);
        if (remote) return null;
        if (item != null) return work(npc, player, item);
        if (text.matches("(?:please )?(?:pause|stop|wait)(?: (?:your )?(?:work|working|wood gathering|mining|here))?(?: for a moment)?") && npc.getTarget() == null)
            return work(npc, player, new AiAction(AiAction.Type.STOP_CURRENT_GOAL, "PLAYER", null, 0));
        if (text.matches("(?:please )?(?:resume(?: your usual work| work)?|go back to work|cancel my request|follow me)"))
            return work(npc, player, new AiAction(text.contains("follow") ? AiAction.Type.FOLLOW_PLAYER : AiAction.Type.RESUME_PREVIOUS_GOAL, "PLAYER", null, 0));
        return null;
    }

    private boolean joinTeam(PlayerNpcEntity npc, ServerPlayer player) {
        if (!npc.hasInterest(PlayerNpcInterest.TEAMUP) || !AiActionGuard.safe(npc)
                || !PlayerNpcTeamUpManager.beginInvitation(npc, player, npc.getServer().getTickCount() + 40)) return false;
        var invite = PlayerNpcTeamUpManager.pendingInvitation(npc);
        if (invite != null && PlayerNpcTeamUpManager.respondToInvitation(invite.token(), npc, player, true)) return true;
        PlayerNpcTeamUpManager.cancelInvitation(npc, player);
        return false;
    }

    private Offer work(PlayerNpcEntity npc, ServerPlayer player, AiAction action) {
        var allowed = AiActionGuard.allowed(npc, player, config);
        String rejection = AiActionGuard.validate(npc, player, action, config, allowed);
        if (rejection != null) return Offer.decline("Decline the request. " + rejection);
        if ((action.type() == AiAction.Type.MINE_RESOURCE || action.type() == AiAction.Type.GATHER_ITEM)
                && npc.getRandom().nextDouble() >= config.workRequestChance) return unwilling();
        return new Offer(action, "You are willing to attempt the requested task. It has not been completed.",
                (n, p) -> AiActionGuard.validate(n, (ServerPlayer) p, action, config, allowed) == null && chat.apply(n, (ServerPlayer) p, action));
    }

    Offer giftOffer(PlayerNpcEntity npc, LivingEntity other, AiAction request) {
        if (!config.giftsEnabled || !canMeet(npc, other)) return unavailable();
        AiAction gift = NpcGoalBridge.resolveGift(npc, request, config);
        if (gift == null) return Offer.decline("You lack enough permitted stock to share the requested amount. Decline the gift.");
        if (npc.getRandom().nextDouble() >= config.giveItemChance) return unwilling();
        boolean peer = other instanceof PlayerNpcEntity;
        double distance = npc.distanceToSqr(other);
        boolean nearby = distance <= 16 && npc.hasLineOfSight(other) && AiActionGuard.safe(npc);
        boolean ask = !nearby && (peer || distance > config.hearingRadius * config.hearingRadius);
        if (!ask && !nearby && tooFar(distance)) return outOfRange(distance);
        String facts = ask ? LOCATION_REQUIRED
                : nearby ? "You have the requested items and are willing to toss them to the requester now."
                : "You have the items. Tell them you are coming over to share them. Nothing has been handed over yet.";
        return new Offer(ask ? ASK_COORDINATES : gift, facts, (n, p) -> {
            if (!config.giftsEnabled || !canMeet(n, p) || NpcGoalBridge.giftCandidates(n, gift, config).isEmpty()) return false;
            if (peer && (!npcGiftsEnabled() || !available(n) || !available((PlayerNpcEntity) p))) return false;
            if (nearby) {
                if (!deliver(n, p, gift)) return false;
                meetings.remove(n.getUUID());
                return true;
            }
            if (!peer) return meet(n, p, Purpose.GIFT, gift, ask ? null : p.blockPosition());
            if (meetings.size() > 62) return false;
            int now = n.getServer().getTickCount();
            meetings.put(p.getUUID(), new Meeting(n.getUUID(), Purpose.WAIT, null, p.blockPosition(), now + 1800));
            meetings.put(n.getUUID(), new Meeting(p.getUUID(), Purpose.SEND_COORDS, gift, null, now + 20));
            return true;
        });
    }

    private boolean deliver(PlayerNpcEntity npc, LivingEntity other, AiAction gift) {
        if (!NpcGoalBridge.give(npc, other, gift, config)) return false;
        if (other instanceof ServerPlayer requester)
            chat.apply(npc, requester, new AiAction(AiAction.Type.SOCIAL_LOOK_AT, "PLAYER", null, 0));
        else meetings.put(other.getUUID(), new Meeting(npc.getUUID(), Purpose.PICKUP, null, other.blockPosition(), npc.getServer().getTickCount() + 30));
        return true;
    }

    boolean npcGiftsEnabled() {
        return config.npcConversations && config.eventReactions && config.actionsEnabled && config.giftsEnabled;
    }

    boolean available(PlayerNpcEntity npc) {
        return !meetings.containsKey(npc.getUUID()) && NpcGoalBridge.order(npc) == null
                && !npc.isTeamLeaderPlayer() && AiActionGuard.safe(npc);
    }

    public Meeting active(PlayerNpcEntity npc) {
        Meeting meeting = meetings.get(npc.getUUID());
        if (meeting == null || meeting.destination() == null || meeting.purpose() == Purpose.CONFIRM || !config.actionsEnabled || !chat.ready()) return null;
        return meeting;
    }

    public LivingEntity requester(PlayerNpcEntity npc, Meeting meeting) {
        var entity = ((ServerLevel) npc.level()).getEntity(meeting.requester());
        return entity instanceof ServerPlayer || entity instanceof PlayerNpcEntity ? (LivingEntity) entity : null;
    }

    private boolean eligible(PlayerNpcEntity npc, LivingEntity other, Meeting meeting) {
        if (other == null || !other.isAlive() || other.isSpectator() || other.level() != npc.level()
                || !other.getUUID().equals(meeting.requester()) || !chat.enabledIn((ServerLevel) npc.level())
                || !config.actionsEnabled || meeting.purpose() == Purpose.GIFT && !config.giftsEnabled) return false;
        if (other instanceof ServerPlayer player)
            return AiPlayerPreferences.get(npc.getServer()).allows(player.getUUID())
                    && (meeting.purpose() != Purpose.VISIT || AiActionGuard.authorized(npc, player));
        if (!(other instanceof PlayerNpcEntity peer) || !npcGiftsEnabled() || peer.isNoAi() || peer.isSleeping()
                || peer.getTarget() != null || npc.isNoAi() || npc.isSleeping() || npc.getTarget() != null
                || npc.isTeamLeaderPlayer() || peer.isTeamLeaderPlayer() || NpcGoalBridge.hasWork(npc) || NpcGoalBridge.hasWork(peer)) return false;
        if (meeting.purpose() == Purpose.PICKUP) return true;
        Meeting counterpart = meetings.get(peer.getUUID());
        if (counterpart == null || !counterpart.requester().equals(npc.getUUID())) return false;
        return switch (meeting.purpose()) {
            case WAIT -> true;
            case SEND_COORDS, CONFIRM, GIFT -> counterpart.purpose() == Purpose.WAIT;
            default -> false;
        };
    }

    public boolean valid(PlayerNpcEntity npc, LivingEntity other, Meeting meeting) {
        return meeting != null && active(npc) == meeting && eligible(npc, other, meeting)
                && npc.getServer().getTickCount() < meeting.expires() && !tooFar(npc.distanceToSqr(other));
    }

    public void arrive(PlayerNpcEntity npc, LivingEntity other, Meeting meeting) {
        if (!valid(npc, other, meeting) || !AiActionGuard.safe(npc) || !npc.hasLineOfSight(other) || npc.distanceToSqr(other) > 16) return;
        meetings.remove(npc.getUUID());
        String fact = switch (meeting.purpose()) {
            case GIFT -> deliver(npc, other, meeting.gift()) ? "You reached the requester and tossed the requested item toward them." : "The delivery failed. You could not drop the requested item.";
            case CHALLENGE -> chat.interactions().startFight(npc, other) ? "You arrived and started the agreed duel." : "You cannot start the duel.";
            case VISIT -> "You reached the player who asked you to visit.";
            default -> throw new IllegalStateException("No travel for " + meeting.purpose());
        };
        chat.report(npc, other, "meeting_result", fact);
    }

    private void exchangeLocation(PlayerNpcEntity npc, PlayerNpcEntity peer, Meeting meeting) {
        UUID id = npc.getUUID();
        boolean sending = meeting.purpose() == Purpose.SEND_COORDS;
        BlockPos pos = sending ? peer.blockPosition() : meeting.destination();
        Offer blocked = blockedLocation(npc, peer, pos);
        String facts = sending ? "The other NPC asked where you are. Say briefly that you are waiting here. The server attaches your XYZ. Do not write numbers."
                : blocked != null ? blocked.facts() : "You received the coordinates and can reach them. Confirm that you are on your way.";
        chat.report(sending ? peer : npc, sending ? npc : peer, "meeting_location", facts, sending ? pos : null, success -> {
            if (meetings.get(id) != meeting) return false;
            meetings.remove(id);
            if (!success || !eligible(npc, peer, meeting)) return false;
            int now = npc.getServer().getTickCount();
            if (sending) {
                meetings.put(id, new Meeting(peer.getUUID(), Purpose.CONFIRM, meeting.gift(), pos, now + 20));
            } else if (blocked == null) {
                if (blockedLocation(npc, peer, pos) != null || !meet(npc, peer, Purpose.GIFT, meeting.gift(), pos)) return false;
            }
            return true;
        });
    }

    void tick(int now) {
        for (UUID id : java.util.List.copyOf(meetings.keySet())) {
            Meeting meeting = meetings.get(id);
            if (meeting == null) continue;
            PlayerNpcEntity npc = chat.findNpc(id);
            LivingEntity other = npc == null ? null : requester(npc, meeting);
            if (npc == null || !eligible(npc, other, meeting)) {
                meetings.remove(id);
                continue;
            }
            if (meeting.purpose() == Purpose.WAIT || meeting.purpose() == Purpose.PICKUP) {
                if (now >= meeting.expires()) meetings.remove(id);
                continue;
            }
            if (meeting.purpose() == Purpose.SEND_COORDS || meeting.purpose() == Purpose.CONFIRM) {
                if (now >= meeting.expires()) {
                    Meeting pending = new Meeting(meeting.requester(), meeting.purpose(), meeting.gift(), meeting.destination(), Integer.MAX_VALUE);
                    meetings.put(id, pending);
                    exchangeLocation(npc, (PlayerNpcEntity) other, pending);
                }
                continue;
            }
            if (now >= meeting.expires() || meeting.destination() != null && tooFar(npc.distanceToSqr(other))) {
                meetings.remove(id);
                if (meeting.destination() != null) chat.report(npc, other, "meeting_result", "You could not reach the requester. The trip is cancelled.");
            }
        }
    }

    void forget(UUID id) {
        meetings.remove(id);
        meetings.values().removeIf(meeting -> meeting.requester().equals(id));
    }

    void clear() {
        meetings.clear();
    }
}
