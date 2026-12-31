package com.yhy.autumnfloods.mixin.spawnban;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.spawnban.SpawnBan;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerLevel.class)
abstract class ServerLevelSpawnBanMixin {
    @WrapMethod(method = "addWorldGenChunkEntities")
    private void autumnfloods$worldGen(Stream<Entity> entities, Operation<Void> original) {
        SpawnBan.worldGen(1);
        try {
            original.call(entities);
        } finally {
            SpawnBan.worldGen(-1);
        }
    }

    @WrapMethod(method = "addDuringTeleport")
    private void autumnfloods$teleport(Entity entity, Operation<Void> original) {
        SpawnBan.moving(1);
        try {
            original.call(entity);
        } finally {
            SpawnBan.moving(-1);
        }
    }
}
