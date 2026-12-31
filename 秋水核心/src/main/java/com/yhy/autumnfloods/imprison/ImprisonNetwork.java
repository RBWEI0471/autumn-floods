package com.yhy.autumnfloods.imprison;

import com.yhy.autumnfloods.network.CoreNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ImprisonNetwork {
    private ImprisonNetwork() {}
    private record Sync(int ticks) {}
    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Sync.class, 100, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> buffer.writeInt(message.ticks()))
                .decoder(buffer -> new Sync(buffer.readInt()))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> Client.apply(message.ticks()));
                    context.get().setPacketHandled(true);
                }).add();
    }
    public static void send(ServerPlayer player, int ticks) {
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Sync(ticks));
    }
    private static final class Client {
        private static void apply(int ticks) {
            var player = Minecraft.getInstance().player;
            if (player != null) ((ImprisonAccess) player).af$beginImprison(ticks);
        }
    }
}
