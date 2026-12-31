package com.yhy.autumnfloods.mixin.stealth;

import com.yhy.autumnfloods.stealth.ChunkMapStealthAccess;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.server.level.ChunkMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ChunkMap.class)
abstract class ChunkMapStealthMixin implements ChunkMapStealthAccess {
    @Shadow @Final private Int2ObjectMap<?> entityMap;

    @Override
    public Int2ObjectMap<?> autumnfloods$entityMap() {
        return entityMap;
    }
}
