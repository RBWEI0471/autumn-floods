package com.yhy.autumnfloods.mixin.view;

import com.yhy.autumnfloods.view.client.ViewClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 远看时准星不指向任何东西：手里的法杖等照常使用，但不会隔空点到镜头前的方块和实体。
 * 夜视亮度按满值算，配合 LightTextureViewMixin。
 */
@Mixin(GameRenderer.class)
abstract class GameRendererViewMixin {
    @Inject(method = "pick", at = @At("TAIL"))
    private void autumnfloods$nothing(float partialTick, CallbackInfo callback) {
        var minecraft = Minecraft.getInstance();
        if (!ViewClient.viewing() || minecraft.player == null) return;
        Vec3 eye = minecraft.player.getEyePosition(partialTick);
        minecraft.hitResult = BlockHitResult.miss(eye, Direction.UP, BlockPos.containing(eye));
        minecraft.crosshairPickEntity = null;
    }

    // 原版从药水效果读剩余时间，观看时玩家身上没有这个效果。
    @Inject(method = "getNightVisionScale", at = @At("HEAD"), cancellable = true)
    private static void autumnfloods$nightVision(LivingEntity entity, float partialTick,
            CallbackInfoReturnable<Float> callback) {
        if (ViewClient.viewing() && entity == Minecraft.getInstance().player) callback.setReturnValue(1.0F);
    }
}
