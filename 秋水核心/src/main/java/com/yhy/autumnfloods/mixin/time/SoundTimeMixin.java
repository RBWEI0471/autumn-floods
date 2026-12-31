package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.client.ClientTime;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.resources.sounds.SoundInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SoundManager.class)
public abstract class SoundTimeMixin {
    // 只影响声音表现；时停中产生的新声音丢弃，不在结束后补播。
    @Inject(method="play",at=@At("HEAD"),cancellable=true,require=0)
    private void autumnfloods$play(SoundInstance sound,CallbackInfo ci){if(ClientTime.stopped())ci.cancel();}
    // 只影响声音表现。
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=0)
    private void autumnfloods$tick(boolean paused,CallbackInfo ci){if(ClientTime.stopped())ci.cancel();}
    // 只影响声音表现，关闭菜单也保持时停暂停。
    @Inject(method="resume",at=@At("HEAD"),cancellable=true,require=0)
    private void autumnfloods$resume(CallbackInfo ci){if(ClientTime.stopped())ci.cancel();}
}
