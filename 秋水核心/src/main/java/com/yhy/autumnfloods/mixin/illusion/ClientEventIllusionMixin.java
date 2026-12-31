package com.yhy.autumnfloods.mixin.illusion;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.illusion.IllusionPrediction;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
// 服务端只发通知、客户端自己算并改区块的入口。包在切回渲染线程之后的调用上。
@Mixin(ClientPacketListener.class)
public abstract class ClientEventIllusionMixin {
    @WrapOperation(method="handleBlockEvent",at=@At(value="INVOKE",target="Lnet/minecraft/client/multiplayer/ClientLevel;blockEvent(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;II)V"))
    private void autumnfloods$blockEvent(ClientLevel level,BlockPos pos,Block block,int type,int data,Operation<Void> original){
        IllusionPrediction.during(()->{original.call(level,pos,block,type,data);});
    }
    @WrapOperation(method="handleExplosion",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Explosion;finalizeExplosion(Z)V"))
    private void autumnfloods$explosion(Explosion explosion,boolean particles,Operation<Void> original){
        IllusionPrediction.during(()->{original.call(explosion,particles);});
    }
}
