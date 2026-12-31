package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.TimeState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateTimeMixin {
    @Inject(method="getDestroyProgress",at=@At("RETURN"),cancellable=true)
    private void autumnfloods$destroy(Player player,BlockGetter level,BlockPos pos,CallbackInfoReturnable<Float> cir){cir.setReturnValue(cir.getReturnValue()*TimeState.destroySpeed(player));}
}
