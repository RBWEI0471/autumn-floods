package com.yhy.autumnfloods.mixin.stealth;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.yhy.autumnfloods.stealth.StealthService;
import java.util.List;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.ListPlayersCommand;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ListPlayersCommand.class)
abstract class ListCommandStealthMixin {
    @ModifyExpressionValue(method = "format", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/players/PlayerList;getPlayers()Ljava/util/List;"))
    private static List<ServerPlayer> autumnfloods$hidePlayers(List<ServerPlayer> players, CommandSourceStack source,
            Function<ServerPlayer, Component> names) {
        return players.stream()
                .filter(player -> player == source.getEntity() || !StealthService.INSTANCE.deep(player))
                .toList();
    }
}
