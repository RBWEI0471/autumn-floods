package com.yhy.autumnfloods.staff;

import com.yhy.autumnfloods.network.CoreNetwork;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class StaffNetwork {
    private record Request(InteractionHand hand, boolean clear) {}
    private record View(CompoundTag data, boolean cleared) {}

    private StaffNetwork() {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Request.class, 300, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeEnum(message.hand());
                    buffer.writeBoolean(message.clear());
                })
                .decoder(buffer -> new Request(buffer.readEnum(InteractionHand.class), buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    var player = context.get().getSender();
                    var data = StaffEdit.apply(player, message.hand(), message.clear());
                    if (data != null)
                        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                                new View(data, message.clear()));
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(View.class, 301, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeNbt(message.data());
                    buffer.writeBoolean(message.cleared());
                })
                .decoder(buffer -> new View(buffer.readNbt(), buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> StaffClient.accept(message.data(), message.cleared()));
                    context.get().setPacketHandled(true);
                }).add();
    }

    public static void request(InteractionHand hand, boolean clear) {
        CoreNetwork.CHANNEL.sendToServer(new Request(hand, clear));
    }
}
