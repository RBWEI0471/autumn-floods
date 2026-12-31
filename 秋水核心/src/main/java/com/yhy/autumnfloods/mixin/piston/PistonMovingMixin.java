package com.yhy.autumnfloods.mixin.piston;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.piston.MovedBlockEntity;
import com.yhy.autumnfloods.piston.PistonService;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PistonMovingBlockEntity.class)
public abstract class PistonMovingMixin implements MovedBlockEntity {
    @Unique private static final String AUTUMNFLOODS$KEY = "autumnfloods:moved";
    @Unique private CompoundTag autumnfloods$movedTag;

    @Shadow private BlockState movedState;

    @Override public CompoundTag autumnfloods$moved() { return autumnfloods$movedTag; }
    @Override public void autumnfloods$setMoved(CompoundTag tag) { autumnfloods$movedTag = tag; }

    // 移动途中存档或卸载区块时内容物不能丢
    @Inject(method = "saveAdditional", at = @At("TAIL"))
    private void autumnfloods$save(CompoundTag tag, CallbackInfo info) {
        if (autumnfloods$movedTag != null) tag.put(AUTUMNFLOODS$KEY, autumnfloods$movedTag);
    }

    @Inject(method = "load", at = @At("TAIL"))
    private void autumnfloods$load(CompoundTag tag, CallbackInfo info) {
        if (tag.contains(AUTUMNFLOODS$KEY)) autumnfloods$movedTag = tag.getCompound(AUTUMNFLOODS$KEY);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private static boolean autumnfloods$land(Level level, BlockPos pos, BlockState state, int flags,
            Operation<Boolean> original, Level tickLevel, BlockPos tickPos, BlockState tickState,
            PistonMovingBlockEntity piston) {
        CompoundTag tag = ((MovedBlockEntity) piston).autumnfloods$moved();
        boolean placed = original.call(level, pos, state, flags);
        if (tag != null) PistonService.restore(level, pos, tag);
        return placed;
    }

    @WrapOperation(method = "finalTick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean autumnfloods$finalLand(Level level, BlockPos pos, BlockState state, int flags,
            Operation<Boolean> original) {
        if (autumnfloods$movedTag == null) return original.call(level, pos, state, flags);
        // 落点撑不住时原版直接放空气；先放回原方块写回数据，再正常破坏，内容物才会掉出来
        boolean placed = original.call(level, pos, state.isAir() ? movedState : state, flags);
        PistonService.restore(level, pos, autumnfloods$movedTag);
        if (state.isAir()) level.destroyBlock(pos, true);
        return placed;
    }
}
