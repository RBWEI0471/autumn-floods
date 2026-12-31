package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.client.ClientTime;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ItemInHandRenderer.class)
public abstract class HandRenderTimeMixin {
    // 只影响画面中的手持切换动画。
    @ModifyConstant(method="tick",constant={@Constant(floatValue=0.4F),@Constant(floatValue=-0.4F)},require=0)
    private float autumnfloods$speed(float value){return value*ClientTime.speed();}
    // 只影响画面中的进食动画插值。
    @ModifyVariable(method="applyEatTransform",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private float autumnfloods$eat(float value){return ClientTime.usePartial(value);}
    // 只影响画面中的刷子动画插值。
    @ModifyVariable(method="applyBrushTransform",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private float autumnfloods$brush(float value){return ClientTime.usePartial(value);}
    // 只影响画面中的拉弓、弩和三叉戟使用插值；限定在剩余使用刻之后的那次参数读取。
    @ModifyVariable(method="renderArmWithItem",at=@At(value="LOAD",ordinal=0),argsOnly=true,ordinal=0,
        slice=@Slice(from=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getUseItemRemainingTicks()I",ordinal=0)),require=0)
    private float autumnfloods$crossbow(float value){return ClientTime.usePartial(value);}
    // 只影响画面中的拉弓使用插值。
    @ModifyVariable(method="renderArmWithItem",at=@At(value="LOAD",ordinal=0),argsOnly=true,ordinal=0,
        slice=@Slice(from=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getUseItemRemainingTicks()I",ordinal=1)),require=0)
    private float autumnfloods$bow(float value){return ClientTime.usePartial(value);}
    // 只影响画面中的三叉戟使用插值。
    @ModifyVariable(method="renderArmWithItem",at=@At(value="LOAD",ordinal=0),argsOnly=true,ordinal=0,
        slice=@Slice(from=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getUseItemRemainingTicks()I",ordinal=2)),require=0)
    private float autumnfloods$trident(float value){return ClientTime.usePartial(value);}
}
