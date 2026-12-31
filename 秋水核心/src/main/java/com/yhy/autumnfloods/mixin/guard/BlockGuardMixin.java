package com.yhy.autumnfloods.mixin.guard;
import com.yhy.autumnfloods.guard.GuardService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Block.class)
public abstract class BlockGuardMixin {
    @Inject(method="dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)V",at=@At("HEAD"),cancellable=true)
    private static void af$guardDrops(BlockState state,Level level,BlockPos pos,CallbackInfo ci) {
        if(GuardService.guarded(level,pos))ci.cancel();
    }
    @Inject(method="dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;)V",at=@At("HEAD"),cancellable=true)
    private static void af$guardAccessorDrops(BlockState state,LevelAccessor access,BlockPos pos,BlockEntity blockEntity,CallbackInfo ci) {
        if(access instanceof Level level && GuardService.guarded(level,pos))ci.cancel();
    }
    @Inject(method="dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)V",at=@At("HEAD"),cancellable=true)
    private static void af$guardEntityDrops(BlockState state,Level level,BlockPos pos,BlockEntity blockEntity,Entity entity,ItemStack tool,CallbackInfo ci) {
        if(GuardService.guarded(level,pos))ci.cancel();
    }
    @Inject(method="dropResources(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;Z)V",at=@At("HEAD"),cancellable=true,remap=false)
    private static void af$guardForgeDrops(BlockState state,Level level,BlockPos pos,BlockEntity blockEntity,Entity entity,ItemStack tool,boolean experience,CallbackInfo ci) {
        if(GuardService.guarded(level,pos))ci.cancel();
    }
}
