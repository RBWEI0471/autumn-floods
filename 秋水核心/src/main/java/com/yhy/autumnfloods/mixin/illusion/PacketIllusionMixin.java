package com.yhy.autumnfloods.mixin.illusion;
import com.yhy.autumnfloods.illusion.IllusionPackets;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
// 发方块更新包的地方太多，别的模组也会发，统一在发出时换。
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PacketIllusionMixin {
    @Shadow public ServerPlayer player;
    @ModifyVariable(method="send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",at=@At("HEAD"),argsOnly=true)
    private Packet<?> autumnfloods$source(Packet<?> packet){return IllusionPackets.outgoing(player.level(),packet);}
}
