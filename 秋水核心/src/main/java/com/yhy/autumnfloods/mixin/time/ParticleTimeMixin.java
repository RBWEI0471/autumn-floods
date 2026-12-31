package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.client.ClientTime;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class ParticleTimeMixin {
    // 只影响画面中的粒子动画。
    @Inject(method="tick()V",at=@At("HEAD"),cancellable=true,require=0)
    private void autumnfloods$tick(CallbackInfo ci){if(ClientTime.stopped())ci.cancel();}
    // 只影响画面中的粒子插值。
    @ModifyVariable(method="render",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private float autumnfloods$partial(float value){return ClientTime.renderPartial(value);}
}
