package com.yhy.autumnfloods.paralysis.client;

import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.paralysis.ParalysisService;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// 麻痹中的生物像冻僵发抖那样左右小角度扭动，抖一阵顿一下，只改画面。
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class ParalysisRender {
    // 单位 tick 与角度；扭动速度同原版发抖。
    private static final float PERIOD = 14, SHAKING = 9, DEGREES = 2.2f, SPEED = 3.25f;

    private ParalysisRender() {}

    // 实体渲染分发器在这一层前后有压栈与出栈，这里旋转后不需要还原。
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void shake(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        if (!ParalysisService.paralyzed(entity)) return;
        // 世界时间按实体错开，避免所有目标同拍；不取传入的插值值，原地不动时它是 0。
        float time = entity.level().getGameTime() % 24000L + Minecraft.getInstance().getFrameTime() + entity.getId() * 5 % 14;
        float phase = time % PERIOD;
        if (phase >= SHAKING) return;
        float envelope = Math.min(1, Math.min(phase, SHAKING - phase));
        event.getPoseStack().mulPose(Axis.YP.rotationDegrees(Mth.cos(time * SPEED) * DEGREES * envelope));
    }
}
