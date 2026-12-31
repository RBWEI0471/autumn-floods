package com.yhy.autumnfloods.mixin.soul;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import com.yhy.autumnfloods.soul.SoulPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListSoulMixin {
    // 玩家数据、统计和成就都不落盘。
    @Inject(method = "save", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$noSoulData(ServerPlayer player, CallbackInfo ci) {
        if (player instanceof SoulPlayer) ci.cancel();
    }

    // 分身收到的系统消息会转给本体，全服广播就别再发给分身了，不然本体收两遍。
    @WrapWithCondition(method = "broadcastSystemMessage(Lnet/minecraft/network/chat/Component;Ljava/util/function/Function;Z)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerPlayer;sendSystemMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private boolean autumnfloods$skipBroadcast(ServerPlayer player, Component message, boolean overlay) {
        return !(player instanceof SoulPlayer);
    }

    @WrapWithCondition(method = "broadcastSystemToAllExceptTeam", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;sendSystemMessage(Lnet/minecraft/network/chat/Component;)V"))
    private boolean autumnfloods$skipTeamBroadcast(ServerPlayer player, Component message) {
        return !(player instanceof SoulPlayer);
    }
}
