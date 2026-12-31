package com.yhy.autumnfloods.mixin.piston;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// HexOverpowered 的枢纽界面恒有效，枢纽被推走、炸掉或挖掉后界面要一并关闭。m_6542_ 即 stillValid。
// HexOverpowered 不在编译依赖里。
@Pseudo
@Mixin(targets = "io.yukkuric.hexop.interop.hexal.MoteChestContainer", remap = false)
abstract class MoteChestMixin {
    @Shadow @Final Container parent;

    @Inject(method = "m_6542_", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$removed(Player player, CallbackInfoReturnable<Boolean> info) {
        if (parent instanceof BlockEntity entity && entity.isRemoved()) info.setReturnValue(false);
    }
}
