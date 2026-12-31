package com.yhy.autumnfloods.mixin.time;

import com.yhy.autumnfloods.time.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
public abstract class LevelTimeMixin implements LevelTimeAccess, LevelAccessor {
    @Unique private TimeState autumnfloods$time;
    @Override public TimeState autumnfloods$timeState() {
        if (autumnfloods$time == null) autumnfloods$time = new TimeState((Level) (Object) this);
        return autumnfloods$time;
    }
    @Inject(method="tickBlockEntities", at=@At("HEAD"), cancellable=true)
    private void autumnfloods$blockEntities(CallbackInfo ci) { if (autumnfloods$timeState().timeStopped()) ci.cancel(); }

}
