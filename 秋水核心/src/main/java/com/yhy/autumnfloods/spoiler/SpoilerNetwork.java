package com.yhy.autumnfloods.spoiler;

import com.yhy.autumnfloods.network.CoreNetwork;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class SpoilerNetwork {
    private record Reveal(ResourceLocation chapter, int ticks) {}

    private SpoilerNetwork() {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Reveal.class, 1150, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> { b.writeResourceLocation(m.chapter()); b.writeVarInt(m.ticks()); })
                .decoder(b -> new Reveal(b.readResourceLocation(), b.readVarInt()))
                .consumerMainThread((m, c) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> com.yhy.autumnfloods.spoiler.client.SpoilerClient.reveal(m.chapter(), m.ticks()));
                    c.get().setPacketHandled(true);
                }).add();
    }

    static void send(ServerPlayer player, ResourceLocation chapter, int ticks) {
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Reveal(chapter, ticks));
    }
}
