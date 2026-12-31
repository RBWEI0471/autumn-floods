package com.yhy.autumnfloods.mixin.time;

import com.yhy.autumnfloods.time.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 优先级高于囚禁，先织入。实际执行次序：囚禁、时停、移动缩放。
@Mixin(value=Entity.class,priority=1200)
public abstract class EntityTimeMixin {
    @Inject(method="move",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$movement(MoverType type,Vec3 movement,CallbackInfo ci) {
        Entity self=(Entity)(Object)this;
        if(!TimeHooks.state(self.level()).allowPlayerAction(self))ci.cancel();
    }
    @ModifyVariable(method="move",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private Vec3 autumnfloods$scale(Vec3 movement,MoverType type,Vec3 original) {
        return TimeState.scaleMovement((Entity)(Object)this,type,movement);
    }
    @ModifyVariable(method="turn",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private double autumnfloods$yaw(double value) {Entity self=(Entity)(Object)this;return value*TimeHooks.state(self.level()).actionSpeed(self);}
    @ModifyVariable(method="turn",at=@At("HEAD"),argsOnly=true,ordinal=1)
    private double autumnfloods$pitch(double value) {Entity self=(Entity)(Object)this;return value*TimeHooks.state(self.level()).actionSpeed(self);}
}
