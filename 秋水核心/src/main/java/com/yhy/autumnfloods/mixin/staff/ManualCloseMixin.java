package com.yhy.autumnfloods.mixin.staff;

import com.yhy.autumnfloods.staff.StaffClient;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ManualCloseMixin {
    @Inject(method = "onClose", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$returnToStaff(CallbackInfo info) {
        if (StaffClient.closeManual((Screen) (Object) this)) info.cancel();
    }
}
