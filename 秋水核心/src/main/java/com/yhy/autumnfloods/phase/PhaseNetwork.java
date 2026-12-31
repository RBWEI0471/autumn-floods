package com.yhy.autumnfloods.phase;

import com.yhy.autumnfloods.network.CoreNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class PhaseNetwork {
    private PhaseNetwork() {}
    private record Sync(int id, boolean phasing) {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Sync.class, 500, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> { buffer.writeVarInt(message.id()); buffer.writeBoolean(message.phasing()); })
                .decoder(buffer -> new Sync(buffer.readVarInt(), buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.apply(message));
                    context.get().setPacketHandled(true);
                }).add();
    }

    static void send(Entity entity, boolean phasing) {
        CoreNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> entity), new Sync(entity.getId(), phasing));
    }

    static void send(ServerPlayer player, Entity entity) {
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Sync(entity.getId(), true));
    }

    private static final class Client {
        private static void apply(Sync message) {
            var level = Minecraft.getInstance().level;
            var entity = level == null ? null : level.getEntity(message.id());
            if (entity != null) entity.getPersistentData().putBoolean(PhaseService.TAG, message.phasing());
        }
    }
}
