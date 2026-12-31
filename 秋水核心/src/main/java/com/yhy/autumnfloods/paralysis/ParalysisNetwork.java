package com.yhy.autumnfloods.paralysis;

import com.yhy.autumnfloods.network.CoreNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ParalysisNetwork {
    private ParalysisNetwork() {}
    private record Sync(int id, boolean paralyzed) {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Sync.class, 700, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> { buffer.writeVarInt(message.id()); buffer.writeBoolean(message.paralyzed()); })
                .decoder(buffer -> new Sync(buffer.readVarInt(), buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.apply(message));
                    context.get().setPacketHandled(true);
                }).add();
    }

    static void broadcast(LivingEntity entity, boolean paralyzed) {
        // 假玩家等没有连接的实体不能按“自己”发包。
        if (entity instanceof ServerPlayer player && player.connection == null) return;
        CoreNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> entity), new Sync(entity.getId(), paralyzed));
    }

    static void send(ServerPlayer player, LivingEntity entity) {
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Sync(entity.getId(), true));
    }

    private static final class Client {
        private static void apply(Sync message) {
            var level = Minecraft.getInstance().level;
            if (level != null && level.getEntity(message.id()) instanceof LivingEntity living) {
                ((ParalysisAccess) living).af$setParalysis(message.paralyzed() ? 1 : 0, false);
            }
        }
    }
}
