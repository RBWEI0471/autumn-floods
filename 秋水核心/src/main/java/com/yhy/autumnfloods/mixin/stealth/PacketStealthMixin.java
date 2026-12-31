package com.yhy.autumnfloods.mixin.stealth;

import com.yhy.autumnfloods.stealth.StealthService;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class PacketStealthMixin {
    @Shadow public ServerPlayer player;

    @Shadow public abstract void send(Packet<?> packet, PacketSendListener listener);

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketSendListener;)V",
            at = @At("HEAD"), cancellable = true)
    private void autumnfloods$filter(Packet<?> packet, PacketSendListener listener, CallbackInfo ci) {
        if (!StealthService.INSTANCE.anyDeep()) return;
        if (packet instanceof ClientboundPlayerInfoUpdatePacket info) {
            if (info.entries().stream().noneMatch(entry -> autumnfloods$hidden(entry.profileId()))) return;
            ci.cancel();
            List<ServerPlayer> visible = info.entries().stream()
                    .filter(entry -> !autumnfloods$hidden(entry.profileId()))
                    .map(entry -> player.server.getPlayerList().getPlayer(entry.profileId()))
                    .filter(other -> other != null)
                    .toList();
            if (!visible.isEmpty()) send(new ClientboundPlayerInfoUpdatePacket(info.actions(), visible), listener);
        }
    }

    private boolean autumnfloods$hidden(UUID id) {
        return !id.equals(player.getUUID()) && StealthService.INSTANCE.deepId(id);
    }
}
