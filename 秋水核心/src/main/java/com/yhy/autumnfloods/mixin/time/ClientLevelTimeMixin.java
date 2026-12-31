package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelTimeMixin {
    @Inject(method="tickTime",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$clock(CallbackInfo ci){if(TimeHooks.stopped((ClientLevel)(Object)this))ci.cancel();}
    @Inject(method="tickNonPassenger",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$entity(Entity entity,CallbackInfo ci){if(!TimeHooks.state((ClientLevel)(Object)this).allowPlayerAction(entity))ci.cancel();}
    @Inject(method="tickPassenger",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$passenger(Entity vehicle,Entity passenger,CallbackInfo ci){if(!TimeHooks.state((ClientLevel)(Object)this).allowPlayerAction(passenger))ci.cancel();}
    // 只影响画面中的随机方块动画。
    @Inject(method="animateTick",at=@At("HEAD"),cancellable=true,require=0)
    private void autumnfloods$animate(int x,int y,int z,CallbackInfo ci){if(TimeHooks.stopped((ClientLevel)(Object)this))ci.cancel();}
}
