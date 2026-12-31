package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.illusion.IllusionService;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(ClientLevel.class)
public abstract class ClientLevelIllusionMixin {
    // 预测改动前记下的“服务端状态”会在被拒时写回区块，须是源状态而非预测中读到的幻化方块。
    @WrapOperation(method="setBlock",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/prediction/BlockStatePredictionHandler;retainKnownServerState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/client/player/LocalPlayer;)V"))
    private void autumnfloods$retain(BlockStatePredictionHandler handler,BlockPos pos,BlockState state,LocalPlayer player,Operation<Void> original){
        if(IllusionService.isIllusion(state)){
            var source=IllusionService.autumnIllusionSource((ClientLevel)(Object)this,pos);
            if(source!=null)state=source;
        }
        original.call(handler,pos,state,player);
    }
}
