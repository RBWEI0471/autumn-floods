package com.yhy.autumnfloods.skyfire;

import com.yhy.autumnfloods.network.CoreNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class SkyFireNetwork {
    public static final int AMBIENCE = 6;

    public record Effect(int kind, double x, double y, double z, int entity, int ticks, float radius) {}

    private SkyFireNetwork() {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Effect.class, 600, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> {
                    b.writeByte(m.kind()); b.writeDouble(m.x()); b.writeDouble(m.y()); b.writeDouble(m.z());
                    b.writeInt(m.entity()); b.writeVarInt(m.ticks()); b.writeFloat(m.radius());
                })
                .decoder(b -> new Effect(b.readByte(), b.readDouble(), b.readDouble(), b.readDouble(),
                        b.readInt(), b.readVarInt(), b.readFloat()))
                .consumerMainThread((m, c) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> com.yhy.autumnfloods.skyfire.client.SkyFireClient.accept(m));
                    c.get().setPacketHandled(true);
                }).add();
    }

    static void send(ServerLevel level, int kind, double x, double y, double z, int entity, int ticks, float radius) {
        var effect = new Effect(kind, x, y, z, entity, ticks, radius);
        for (var player : level.players()) {
            double dx = player.getX() - x, dz = player.getZ() - z;
            if (dx * dx + dz * dz < 256 * 256)
                CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), effect);
        }
    }
}
