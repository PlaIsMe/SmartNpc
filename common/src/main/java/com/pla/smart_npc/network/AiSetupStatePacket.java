package com.pla.smart_npc.network;

import com.pla.smart_npc.client.gui.AiSetupClient;
import dev.architectury.utils.Env;
import dev.architectury.utils.EnvExecutor;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record AiSetupStatePacket(String json, boolean open) implements CustomPacketPayload {
    public static final Type<AiSetupStatePacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("smart_npc", "ai_setup_state"));
    public static final StreamCodec<FriendlyByteBuf, AiSetupStatePacket> STREAM_CODEC = StreamCodec.ofMember(AiSetupStatePacket::encode, AiSetupStatePacket::decode);

    @Override
    public Type<AiSetupStatePacket> type() { return TYPE; }

    public void encode(FriendlyByteBuf buffer) { buffer.writeUtf(json(), 65536); buffer.writeBoolean(open()); }
    public static AiSetupStatePacket decode(FriendlyByteBuf buffer) { return new AiSetupStatePacket(buffer.readUtf(65536), buffer.readBoolean()); }
    public static void handle(AiSetupStatePacket packet, NpcPacketContext context) {
        var expectedPlayer = context.player();
        context.enqueueWork(() -> EnvExecutor.runInEnv(Env.CLIENT, () -> () -> AiSetupClient.receive(packet, expectedPlayer)));
    }
}
