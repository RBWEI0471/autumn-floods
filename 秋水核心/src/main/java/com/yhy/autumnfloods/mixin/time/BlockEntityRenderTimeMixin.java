package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.client.ClientTime;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(BlockEntityRenderDispatcher.class)
public abstract class BlockEntityRenderTimeMixin {
    // 只影响画面中的方块实体插值。
    @ModifyVariable(method="render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V",at=@At("HEAD"),argsOnly=true,ordinal=0,require=0)
    private float autumnfloods$partial(float value){return ClientTime.renderPartial(value);}
}
