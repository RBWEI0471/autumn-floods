package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.client.ClientTime;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderTimeMixin {
    // 只影响画面中的实体插值。
    @ModifyVariable(method="render",at=@At("HEAD"),argsOnly=true,ordinal=1,require=0)
    private float autumnfloods$partial(float value,Entity entity,double x,double y,double z,float yaw,float partial,PoseStack pose,MultiBufferSource buffer,int light){return ClientTime.actorPartial(value,entity);}
}
