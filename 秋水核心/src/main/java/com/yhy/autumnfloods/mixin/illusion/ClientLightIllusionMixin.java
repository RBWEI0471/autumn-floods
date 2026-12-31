package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
// 幻象不发光：客户端重算光照时，源状态的发光不算数。
@Mixin(BlockLightEngine.class)
public abstract class ClientLightIllusionMixin {
    @ModifyReturnValue(method="getEmission",at=@At("RETURN"))
    private int autumnfloods$dark(int emission,long packed,BlockState state){
        if(emission==0)return 0;
        var pos=BlockPos.of(packed);
        var chunk=((LightEngineIllusionAccess)this).autumnfloods$chunk(pos.getX()>>4,pos.getZ()>>4);
        return chunk instanceof ChunkAccess access&&IllusionService.marked(access,pos,state)?0:emission;
    }
}
