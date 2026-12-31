package com.yhy.autumnfloods.illusion;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.world.level.block.state.BlockState;
public interface IllusionChunkAccess {
    ConcurrentMap<Integer,BlockState> autumnfloods$illusionCache();
    void autumnfloods$illusionCache(ConcurrentMap<Integer,BlockState> cache);
}
