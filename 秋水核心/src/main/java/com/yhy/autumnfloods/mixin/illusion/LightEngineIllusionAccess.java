package com.yhy.autumnfloods.mixin.illusion;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
@Mixin(LightEngine.class)
public interface LightEngineIllusionAccess {
    @Invoker("getChunk") LightChunk autumnfloods$chunk(int x,int z);
}
