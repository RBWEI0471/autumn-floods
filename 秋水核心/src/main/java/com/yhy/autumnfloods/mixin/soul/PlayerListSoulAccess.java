package com.yhy.autumnfloods.mixin.soul;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PlayerList.class)
public interface PlayerListSoulAccess {
    @Accessor("players") List<ServerPlayer> autumnfloods$players();
    @Mutable @Accessor("players") void autumnfloods$setPlayers(List<ServerPlayer> players);
    // Forge 的 getPlayers() 返回构造时包住原列表的只读视图，换列表时要一起换。
    @Accessor(value = "playersView", remap = false) List<ServerPlayer> autumnfloods$view();
    @Mutable @Accessor(value = "playersView", remap = false) void autumnfloods$setView(List<ServerPlayer> view);
    @Accessor("playersByUUID") Map<UUID, ServerPlayer> autumnfloods$playersByUuid();
}
