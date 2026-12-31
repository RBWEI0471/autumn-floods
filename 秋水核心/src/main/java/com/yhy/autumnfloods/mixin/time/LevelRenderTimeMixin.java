package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.client.ClientTime;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRenderTimeMixin {
    // 只影响画面中的世界动画。
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=0)
    private void autumnfloods$tick(CallbackInfo ci){if(ClientTime.stopped())ci.cancel();}
    // 只影响画面中的实体插值。
    @ModifyVariable(method="renderEntity",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private float autumnfloods$entity(float value,Entity entity,double x,double y,double z,float partial,PoseStack pose,MultiBufferSource buffer){return ClientTime.actorPartial(value,entity);}
    // 只影响画面中的雨雪、天空与云插值。
    @ModifyVariable(method={"renderSnowAndRain","renderSky","renderClouds"},at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private float autumnfloods$partial(float value){return ClientTime.renderPartial(value);}
    // 只影响画面中的着色器时间插值。
    @ModifyArg(method="renderLevel",at=@At(value="INVOKE",target="Lcom/mojang/blaze3d/systems/RenderSystem;setShaderGameTime(JF)V",remap=false),index=1,require=0)
    private float autumnfloods$shader(float value){return ClientTime.renderPartial(value);}
}
