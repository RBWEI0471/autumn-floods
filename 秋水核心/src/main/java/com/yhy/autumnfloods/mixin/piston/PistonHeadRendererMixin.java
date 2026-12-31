package com.yhy.autumnfloods.mixin.piston;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yhy.autumnfloods.piston.client.MovedBlockRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.PistonHeadRenderer;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PistonHeadRenderer.class)
public abstract class PistonHeadRendererMixin {
    @Inject(method = "render(Lnet/minecraft/world/level/block/piston/PistonMovingBlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V", at = @At("HEAD"))
    private void autumnfloods$renderMoved(PistonMovingBlockEntity piston, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay, CallbackInfo info) {
        MovedBlockRenderer.render(piston, partialTick, pose, buffers, light, overlay);
    }
}
