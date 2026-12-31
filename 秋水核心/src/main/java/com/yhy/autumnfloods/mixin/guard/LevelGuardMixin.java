package com.yhy.autumnfloods.mixin.guard;

import com.yhy.autumnfloods.guard.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelGuardMixin implements GuardAccess {
    @Unique private final GuardState af$guardState=new GuardState();
    @Override public GuardState autumnfloods$guard() { return af$guardState; }
    @Inject(method="setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z",at=@At("HEAD"),cancellable=true)
    private void af$guardSet(BlockPos pos,BlockState after,int flags,int recursion,CallbackInfoReturnable<Boolean> cir) {
        var level=(Level)(Object)this;
        if(GuardService.guarded(level,pos) && GuardState.disallows(level.getBlockState(pos),after)) {af$guardState.rejected();cir.setReturnValue(false);}
    }
    @Inject(method="destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;I)Z",at=@At("HEAD"),cancellable=true)
    private void af$guardDestroy(BlockPos pos,boolean drop,Entity entity,int recursion,CallbackInfoReturnable<Boolean> cir) {
        var level=(Level)(Object)this;
        if(!GuardService.guarded(level,pos))return;
        var before=level.getBlockState(pos);
        if(GuardState.disallows(before,before.getFluidState().createLegacyBlock())) {af$guardState.rejected();cir.setReturnValue(false);}
    }
}
