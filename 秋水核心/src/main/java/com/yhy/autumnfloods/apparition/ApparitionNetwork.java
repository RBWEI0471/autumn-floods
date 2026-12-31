package com.yhy.autumnfloods.apparition;

import com.yhy.autumnfloods.network.CoreNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ApparitionNetwork {
    private record Sync(CompoundTag data) {}
    private ApparitionNetwork() {}
    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Sync.class, 800, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> b.writeNbt(m.data())).decoder(b -> new Sync(b.readNbt()))
                .consumerMainThread((m, c) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ApparitionRenderer.accept(m.data()));
                    c.get().setPacketHandled(true);
                }).add();
    }
    static void send(ServerPlayer player, CompoundTag data) {
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new Sync(data));
    }
}
