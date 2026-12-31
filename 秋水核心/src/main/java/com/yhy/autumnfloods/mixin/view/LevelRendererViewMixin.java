package com.yhy.autumnfloods.mixin.view;

import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.view.client.ViewClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** 天空下半的黑幕原版按身体算，远看时改按镜头实体算；镜头在方块里时照常画地形。 */
@Mixin(LevelRenderer.class)
abstract class LevelRendererViewMixin {
    @Unique
    private static Entity autumnfloods$origin(LocalPlayer player) {
        Entity camera = Minecraft.getInstance().getCameraEntity();
        return ViewClient.viewing() && camera != null ? camera : player;
    }

    // 镜头进了实心方块时原版只对旁观者关掉遮挡剔除，否则后面的地形整块不画。
    @ModifyVariable(method = "setupRender", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private boolean autumnfloods$throughBlocks(boolean spectator) {
        return spectator || ViewClient.viewing();
    }

    @WrapOperation(method = "renderSky", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getEyePosition(F)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 autumnfloods$horizon(LocalPlayer player, float partialTick, Operation<Vec3> original) {
        var origin = autumnfloods$origin(player);
        return origin == player ? original.call(player, partialTick) : origin.getEyePosition(partialTick);
    }
}
