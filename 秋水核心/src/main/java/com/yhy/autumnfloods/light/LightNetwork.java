package com.yhy.autumnfloods.light;

import com.yhy.autumnfloods.network.CoreNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class LightNetwork {
    private record Sync(byte[] data) {}
    private record Push(double x, double y, double z) {}

    private LightNetwork() {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Sync.class, 1000, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeByteArray(message.data()))
                .decoder(buffer -> new Sync(buffer.readByteArray()))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LightRenderer.accept(message.data()));
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(Push.class, 1001, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeDouble(message.x());
                    buffer.writeDouble(message.y());
                    buffer.writeDouble(message.z());
                })
                .decoder(buffer -> new Push(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LightRenderer.push(message.x(), message.y(), message.z()));
                    context.get().setPacketHandled(true);
                }).add();
    }

    // 原版下行自定义包上限 1 MiB，超了会掉线；宁可这次不更新画面。
    private static final int MAX_SYNC = 1_000_000;

    static void sync(ServerPlayer player, byte[] data) {
        if (data.length > MAX_SYNC) return;
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Sync(data));
    }

    static void clear(ServerPlayer player) {
        sync(player, new byte[0]);
    }

    /** 玩家的运动由客户端结算，把增量交给它叠加。 */
    static void push(ServerPlayer player, Vec3 add) {
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Push(add.x, add.y, add.z));
    }
}
