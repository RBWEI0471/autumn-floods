package com.yhy.autumnfloods.avada;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class AvadaCast {
    final UUID targetId;
    final CompletableFuture<Integer> result = new CompletableFuture<>();
    final Player player;
    Entity target;
    ServerLevel level;
    int stage;
    boolean awaitingAbsence;
    boolean awaitingDeath;
    boolean tailAttempted;
    boolean whitened;
    boolean droppedLoot;

    AvadaCast(Player player, Entity target, ServerLevel level, int stage) {
        this.player = player;
        this.target = target;
        this.targetId = target.getUUID();
        this.level = level;
        this.stage = stage;
    }

}
