package com.yhy.autumnfloods.count;

import java.util.Map;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class CountNetwork {
    private static SimpleChannel channel;

    private CountNetwork() {}

    public record Request() {}
    private record Sync(Map<String, Long> counts, Map<String, String> needs) {}

    static void sync(ServerPlayer player) {
        channel.send(PacketDistributor.PLAYER.with(() -> player),
                new Sync(CountService.INSTANCE.all(player.server, player.getUUID()),
                        CountService.INSTANCE.needs(player)));
    }

    public static void register(SimpleChannel target) {
        channel = target;
        target.messageBuilder(Request.class, 900, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {})
                .decoder(buffer -> new Request())
                .consumerMainThread((message, context) -> {
                    var player = context.get().getSender();
                    if (player != null) sync(player);
                    context.get().setPacketHandled(true);
                }).add();
        target.messageBuilder(Sync.class, 901, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeMap(message.counts(), FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeVarLong);
                    buffer.writeMap(message.needs(), FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeUtf);
                })
                .decoder(buffer -> new Sync(buffer.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readVarLong),
                        buffer.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readUtf)))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> com.yhy.autumnfloods.count.client.CountClient.apply(message.counts(), message.needs()));
                    context.get().setPacketHandled(true);
                }).add();
    }
}
