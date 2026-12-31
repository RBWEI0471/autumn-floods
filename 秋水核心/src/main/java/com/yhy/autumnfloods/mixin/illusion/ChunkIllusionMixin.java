package com.yhy.autumnfloods.mixin.illusion;
import com.yhy.autumnfloods.illusion.IllusionChunkAccess;
import com.yhy.autumnfloods.illusion.IllusionService;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ChunkAccess.class)
public abstract class ChunkIllusionMixin implements IllusionChunkAccess {
    @Unique private volatile ConcurrentMap<Integer,BlockState> autumnfloods$cache;
    @Override public ConcurrentMap<Integer,BlockState> autumnfloods$illusionCache(){return autumnfloods$cache;}
    @Override public void autumnfloods$illusionCache(ConcurrentMap<Integer,BlockState> cache){autumnfloods$cache=cache;}
    @Inject(method="setBlockEntityNbt",at=@At("RETURN"))
    private void autumnfloods$pending(CompoundTag tag,CallbackInfo ci){IllusionService.autumnIllusionPending((ChunkAccess)(Object)this,tag);}
}
