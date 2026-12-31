package com.yhy.autumnfloods.mixin.ascend;

import com.yhy.autumnfloods.ascend.AscendService;
import java.util.List;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class PacketAscendMixin {
    @Shadow public ServerPlayer player;

    // 本人客户端按锁定值显示最大生命值。
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("HEAD"))
    private void autumnfloods$maxHealth(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
        if (!(packet instanceof ClientboundUpdateAttributesPacket attributes)
                || attributes.getEntityId() != player.getId() || !AscendService.INSTANCE.locked(player)) return;
        attributes.getValues().replaceAll(value -> value.getAttribute() == Attributes.MAX_HEALTH
                ? new ClientboundUpdateAttributesPacket.AttributeSnapshot(
                        Attributes.MAX_HEALTH, AscendService.INSTANCE.maxHealth(player), List.of())
                : value);
    }
}
