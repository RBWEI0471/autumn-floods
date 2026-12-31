package com.yhy.autumnfloods.mixin.imprison;
import com.yhy.autumnfloods.imprison.ImprisonService;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PacketImprisonMixin {
    @Shadow public ServerPlayer player;
    @Shadow private boolean clientIsFloating;
    @Shadow private boolean clientVehicleIsFloating;
    @Inject(method = "tick", at = @At("HEAD"))
    private void af$clearFloating(CallbackInfo ci) {
        if (ImprisonService.locked(player)) clientIsFloating = false;
    }
    @Inject(method = "teleport(DDDFFLjava/util/Set;)V", at = @At("HEAD"), cancellable = true)
    private void af$holdTeleport(CallbackInfo ci) { if (ImprisonService.locked(player)) ci.cancel(); }
    // 第二次 serverLevel 调用位于线程检查和非法数值检查之后。
    @Inject(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;serverLevel()Lnet/minecraft/server/level/ServerLevel;", ordinal = 1), cancellable = true)
    private void af$holdPlayer(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (ImprisonService.locked(player)) {
            player.setYRot(packet.getYRot(player.getYRot()));
            player.setXRot(packet.getXRot(player.getXRot()));
            ci.cancel();
        }
    }
    @Inject(method = "handleMoveVehicle", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;getRootVehicle()Lnet/minecraft/world/entity/Entity;", ordinal = 0), cancellable = true)
    private void af$holdVehicle(ServerboundMoveVehiclePacket packet, CallbackInfo ci) {
        if (ImprisonService.locked(player.getRootVehicle())) {
            clientVehicleIsFloating = false;
            ci.cancel();
        }
    }
}
