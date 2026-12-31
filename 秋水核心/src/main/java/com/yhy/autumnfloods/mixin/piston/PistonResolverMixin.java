package com.yhy.autumnfloods.mixin.piston;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.piston.PistonService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 大箱子整体移动：当作分支方块处理，展开时带上另一半。旁边的黏液块、蜂蜜块照原版规则
@Mixin(PistonStructureResolver.class)
public abstract class PistonResolverMixin {
    @Shadow @Final private Level level;

    @Shadow private boolean addBlockLine(BlockPos pos, Direction direction) { return false; }

    @WrapOperation(method = "resolve", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isStickyBlock()Z", remap = false))
    private boolean autumnfloods$branchChest(BlockState state, Operation<Boolean> original) {
        return PistonService.isDoubleChest(state) || original.call(state);
    }

    // ordinal 1 是撞到已收集方块后的分支展开；ordinal 0 的回拉循环保持原版
    @WrapOperation(method = "addBlockLine", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;isStickyBlock()Z", ordinal = 1, remap = false))
    private boolean autumnfloods$branchChestOnCollision(BlockState state, Operation<Boolean> original) {
        return PistonService.isDoubleChest(state) || original.call(state);
    }

    @Inject(method = "addBranchingBlocks", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$otherHalf(BlockPos pos, CallbackInfoReturnable<Boolean> result) {
        BlockState state = level.getBlockState(pos);
        if (!PistonService.isDoubleChest(state)) return;
        Direction other = ChestBlock.getConnectedDirection(state);
        if (!addBlockLine(pos.relative(other), other)) result.setReturnValue(false);
    }
}
