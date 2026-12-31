package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.TimeState;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public abstract class ServerTimeMixin {
    @Inject(method="stopServer",at=@At("HEAD"))
    private void autumnfloods$stop(CallbackInfo ci){TimeState.beforeStop((MinecraftServer)(Object)this);}
}
