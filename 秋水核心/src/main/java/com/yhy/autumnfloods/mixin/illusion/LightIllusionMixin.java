package com.yhy.autumnfloods.mixin.illusion;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
// 服务端光照参与生物生成等规则，光照数据注入属于必需；区块画面替换另列客户端可选。
@Mixin(LightEngine.class)
public abstract class LightIllusionMixin {
    @Shadow @Final protected BlockPos.MutableBlockPos mutablePos;
    @Shadow protected abstract LightChunk getChunk(int x,int z);
    @Inject(method="getOpacity",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$opacity(BlockState state,BlockPos pos,CallbackInfoReturnable<Integer> cir) {
        if(IllusionService.isIllusion(state))cir.setReturnValue(Math.max(1,state.getLightBlock(getChunk(pos.getX()>>4,pos.getZ()>>4),pos)));
    }
    @Inject(method="getOcclusionShape(Lnet/minecraft/world/level/block/state/BlockState;JLnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$face(BlockState state,long packed,Direction face,CallbackInfoReturnable<VoxelShape> cir) {
        if(!IllusionService.isIllusion(state))return;
        var pos=mutablePos.set(packed);cir.setReturnValue(IllusionService.autumnIllusionLightFace(getChunk(pos.getX()>>4,pos.getZ()>>4),pos,face));
    }
    @Inject(method="getOcclusionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",at=@At("HEAD"),cancellable=true)
    private static void autumnfloods$staticFace(BlockGetter world,BlockPos pos,BlockState state,Direction face,CallbackInfoReturnable<VoxelShape> cir) {
        if(IllusionService.isIllusion(state))cir.setReturnValue(IllusionService.autumnIllusionLightFace(world,pos,face));
    }
}
