package com.yhy.autumnfloods.mixin.click;

import com.yhy.autumnfloods.click.ClickMenu;
import com.yhy.autumnfloods.click.ClickService;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class MenuClickMixin implements ClickMenu {
    @Unique private boolean af$remote;

    @Override public boolean autumnfloods$remote() { return af$remote; }

    @Override public void autumnfloods$markRemote() { af$remote = true; }

    // sendAllDataToRemote 不受 suppressRemoteUpdates 约束，原版“使用物品”和打开界面都会调用。
    @Inject(method = "sendAllDataToRemote", at = @At("HEAD"), cancellable = true)
    private void af$hideClickHand(CallbackInfo ci) {
        if (ClickService.INSTANCE.hidesSync((AbstractContainerMenu) (Object) this)) ci.cancel();
    }
}
