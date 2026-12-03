package com.esclavo2000.mod.network;

import com.esclavo2000.mod.EsclavoMod;
import com.esclavo2000.mod.entity.EsclavoEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

public class ModNetwork {
    private static final int PROTOCOL_VERSION = 1;
    private static SimpleChannel CHANNEL;

    public static void register() {
        if (CHANNEL != null) return;
        CHANNEL = ChannelBuilder.named(ResourceLocation.fromNamespaceAndPath(EsclavoMod.MOD_ID, "main"))
                .networkProtocolVersion(PROTOCOL_VERSION)
                .simpleChannel();

        CHANNEL.messageBuilder(BotActionPacket.class, 0)
                .encoder(BotActionPacket::encode)
                .decoder(BotActionPacket::decode)
                .consumerMainThread(BotActionPacket::handle)
                .add();
    }

    public static void sendToServer(int entityId, String action, String arg1, String arg2) {
        if (CHANNEL == null) register();
        CHANNEL.send(new BotActionPacket(entityId, action, arg1, arg2), PacketDistributor.SERVER.noArg());
    }

    public record BotActionPacket(int entityId, String action, String arg1, String arg2) {
        public static void encode(BotActionPacket pkt, FriendlyByteBuf buf) {
            buf.writeInt(pkt.entityId);
            buf.writeUtf(pkt.action == null ? "" : pkt.action);
            buf.writeUtf(pkt.arg1 == null ? "" : pkt.arg1);
            buf.writeUtf(pkt.arg2 == null ? "" : pkt.arg2);
        }

        public static BotActionPacket decode(FriendlyByteBuf buf) {
            return new BotActionPacket(
                    buf.readInt(),
                    buf.readUtf(64),
                    buf.readUtf(256),
                    buf.readUtf(256)
            );
        }

        public static void handle(BotActionPacket pkt, CustomPayloadEvent.Context ctx) {
            ctx.enqueueWork(() -> {
                ServerPlayer player = ctx.getSender();
                if (player != null) {
                    Entity target = player.level().getEntity(pkt.entityId);
                    if (target instanceof EsclavoEntity esclavo) {
                        esclavo.handleServerAction(player, pkt.action, pkt.arg1, pkt.arg2);
                    }
                }
            });
            ctx.setPacketHandled(true);
        }
    }
}