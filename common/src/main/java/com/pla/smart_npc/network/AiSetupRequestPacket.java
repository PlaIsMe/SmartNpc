package com.pla.smart_npc.network;

import com.pla.smart_npc.ai.AiSetupManager;
import com.pla.smart_npc.ai.AiChatService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Only catalog IDs/actions cross the wire. URLs and filesystem destinations are server-owned. */
public record AiSetupRequestPacket(AiSetupManager.Action action, String modelId) implements CustomPacketPayload {
    public static final Type<AiSetupRequestPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("smart_npc", "ai_setup_request"));
    public static final StreamCodec<FriendlyByteBuf, AiSetupRequestPacket> STREAM_CODEC = StreamCodec.ofMember(AiSetupRequestPacket::encode, AiSetupRequestPacket::decode);

    @Override
    public Type<AiSetupRequestPacket> type() { return TYPE; }

    public void encode(FriendlyByteBuf buffer) { buffer.writeEnum(action()); buffer.writeUtf(modelId(), 80); }
    public static AiSetupRequestPacket decode(FriendlyByteBuf buffer) { return new AiSetupRequestPacket(buffer.readEnum(AiSetupManager.Action.class), buffer.readUtf(80)); }
    public static void handle(AiSetupRequestPacket packet, NpcPacketContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof net.minecraft.server.level.ServerPlayer player)) return;
            var service = AiChatService.get(player.getServer());
            if (service != null) service.settings(player, packet.action(), packet.modelId(), false);
        });
    }
}
