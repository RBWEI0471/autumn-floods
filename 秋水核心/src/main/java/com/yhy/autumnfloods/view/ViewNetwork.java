package com.yhy.autumnfloods.view;

import com.yhy.autumnfloods.network.CoreNetwork;
import com.yhy.autumnfloods.view.client.ViewClient;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ViewNetwork {
    private ViewNetwork() {}
    /** entity 为 -1 表示结束观看。 */
    private record Sync(int entity) {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Sync.class, 501, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeInt(message.entity()))
                .decoder(buffer -> new Sync(buffer.readInt()))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ViewClient.apply(message.entity()));
                    context.get().setPacketHandled(true);
                }).add();
    }

    static void start(ServerPlayer player, int entity) {
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Sync(entity));
    }

    static void stop(ServerPlayer player) {
        start(player, -1);
    }
}
