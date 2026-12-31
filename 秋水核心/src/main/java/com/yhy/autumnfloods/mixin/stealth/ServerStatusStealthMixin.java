package com.yhy.autumnfloods.mixin.stealth;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.yhy.autumnfloods.stealth.StealthService;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MinecraftServer.class)
abstract class ServerStatusStealthMixin {
    @ModifyExpressionValue(method = "buildPlayerStatus", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;getPlayers()Ljava/util/List;"))
    private List<ServerPlayer> autumnfloods$hidePlayers(List<ServerPlayer> players) {
        return players.stream().filter(player -> !StealthService.INSTANCE.deep(player)).toList();
    }
}
