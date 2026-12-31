package com.yhy.autumnfloods.mixin.time;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.yhy.autumnfloods.time.TimeHooks;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ServerChunkCache.class)
public abstract class ChunkCacheTimeMixin {
    @WrapWithCondition(method="tickChunks",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/NaturalSpawner;spawnForChunk(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/NaturalSpawner$SpawnState;ZZZ)V"))
    private boolean autumnfloods$spawn(ServerLevel level,LevelChunk chunk,NaturalSpawner.SpawnState state,boolean friendly,boolean hostile,boolean persistent){return !TimeHooks.stopped(level);}
}
