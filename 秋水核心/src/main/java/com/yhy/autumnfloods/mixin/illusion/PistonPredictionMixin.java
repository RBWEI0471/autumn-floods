package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.illusion.IllusionMoving;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
// 客户端按服务端的读法算出要推谁，移动中的方块仍用源状态来画和碰撞。
@Mixin(PistonBaseBlock.class)
public abstract class PistonPredictionMixin {
    @WrapOperation(method="moveBlocks",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/piston/MovingPistonBlock;newMovingBlockEntity(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/Direction;ZZ)Lnet/minecraft/world/level/block/entity/BlockEntity;"))
    private BlockEntity autumnfloods$moving(BlockPos pos,BlockState state,BlockState moved,Direction facing,boolean extending,boolean piston,Operation<BlockEntity> original,Level level,BlockPos base,Direction direction,boolean push){
        if(!level.isClientSide()||!IllusionService.isIllusion(moved))return original.call(pos,state,moved,facing,extending,piston);
        // 此时原位置还没被后面的方块占掉，标记仍在。
        var source=IllusionService.autumnIllusionSource(level,pos.relative(push?facing.getOpposite():facing));
        if(source==null)return original.call(pos,state,moved,facing,extending,piston);
        var entity=original.call(pos,state,source,facing,extending,piston);
        ((IllusionMoving)entity).autumnfloods$illusionSource(source);
        return entity;
    }
}
