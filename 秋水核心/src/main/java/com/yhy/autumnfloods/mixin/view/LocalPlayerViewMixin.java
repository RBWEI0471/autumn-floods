package com.yhy.autumnfloods.mixin.view;

import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.view.client.ViewClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 远看时身体仍把位置和朝向发给服务端，坠落、被推等照常结算。 */
@Mixin(LocalPlayer.class)
abstract class LocalPlayerViewMixin {
    @WrapOperation(method = "sendPosition", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isControlledCamera()Z"))
    private boolean autumnfloods$body(LocalPlayer player, Operation<Boolean> original) {
        return ViewClient.viewing() || original.call(player);
    }
}
