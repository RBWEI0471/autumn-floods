package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.yhy.autumnfloods.illusion.IllusionMoving;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(PistonMovingBlockEntity.class)
public abstract class MovingIllusionMixin implements IllusionMoving {
    @Unique private BlockState autumnfloods$source;
    @Override public BlockState autumnfloods$illusionSource(){return autumnfloods$source;}
    @Override public void autumnfloods$illusionSource(BlockState source){autumnfloods$source=source;}
    @Inject(method="load",at=@At("TAIL"))
    private void autumnfloods$read(CompoundTag tag,CallbackInfo ci){
        if(tag.contains("autumnfloods:moved"))autumnfloods$source=IllusionService.movedSource(tag.getCompound("autumnfloods:moved"));
    }
    // 移动途中加载区块的客户端拿到的方块状态也须是源状态。
    @ModifyReturnValue(method="getUpdateTag",at=@At("RETURN"))
    private CompoundTag autumnfloods$send(CompoundTag tag){
        if(tag.contains("autumnfloods:moved")){
            var source=IllusionService.movedSource(tag.getCompound("autumnfloods:moved"));
            if(source!=null)tag.put("blockState",NbtUtils.writeBlockState(source));
        }
        return tag;
    }
}
