package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.illusion.IllusionMoving;
import com.yhy.autumnfloods.illusion.IllusionPrediction;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
// 移动方块在客户端自己落定：同样按服务端的读法，幻象原样落下并随手登记标记。
// 这两个目标类两端共有，放通用列表让专服启动时就检查注入；逻辑只在客户端生效。
@Mixin(PistonMovingBlockEntity.class)
public abstract class MovingPredictionMixin {
    @WrapMethod(method="tick")
    private static void autumnfloods$tick(Level level,BlockPos pos,BlockState state,PistonMovingBlockEntity piston,Operation<Void> original){
        if(!level.isClientSide()){original.call(level,pos,state,piston);return;}
        IllusionPrediction.during(()->original.call(level,pos,state,piston));
    }
    @WrapMethod(method="finalTick")
    private void autumnfloods$finalTick(Operation<Void> original){
        var level=((PistonMovingBlockEntity)(Object)this).getLevel();
        if(level==null||!level.isClientSide()){original.call();return;}
        IllusionPrediction.during(()->original.call());
    }
    // 幻化方块不随邻居变形或脱落，源状态不能按邻居改。
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/Block;updateFromNeighbourShapes(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private static BlockState autumnfloods$tickShape(BlockState moved,LevelAccessor level,BlockPos pos,Operation<BlockState> original,Level tickLevel,BlockPos tickPos,BlockState tickState,PistonMovingBlockEntity piston){
        return level.isClientSide()&&((IllusionMoving)piston).autumnfloods$illusionSource()!=null?moved:original.call(moved,level,pos);
    }
    @WrapOperation(method="finalTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/Block;updateFromNeighbourShapes(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState autumnfloods$finalShape(BlockState moved,LevelAccessor level,BlockPos pos,Operation<BlockState> original){
        return level.isClientSide()&&autumnfloods$source()!=null?moved:original.call(moved,level,pos);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static boolean autumnfloods$tickLand(Level level,BlockPos pos,BlockState state,int flags,Operation<Boolean> original,Level tickLevel,BlockPos tickPos,BlockState tickState,PistonMovingBlockEntity piston){
        return original.call(level,pos,IllusionPrediction.landing(level,pos,state,((IllusionMoving)piston).autumnfloods$illusionSource()),flags);
    }
    @WrapOperation(method="finalTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean autumnfloods$finalLand(Level level,BlockPos pos,BlockState state,int flags,Operation<Boolean> original){
        return original.call(level,pos,IllusionPrediction.landing(level,pos,state,autumnfloods$source()),flags);
    }
    private BlockState autumnfloods$source(){return((IllusionMoving)this).autumnfloods$illusionSource();}
}
