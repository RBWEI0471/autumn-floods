package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.client.ClientTime;
import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureManager.class)
public abstract class TextureTimeMixin {
    // 只影响画面中的贴图动画。
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=0)
    private void autumnfloods$tick(CallbackInfo ci){if(ClientTime.stopped())ci.cancel();}
}
