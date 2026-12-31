package com.yhy.autumnfloods.click;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityMountEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 跨维点击期间不能照原版走的几处。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class ClickEvents {
    private ClickEvents() {}

    // 上下载具都会按目标世界的坐标挪动点击者，而客户端仍在原维度。
    @SubscribeEvent
    public static void mount(EntityMountEvent event) {
        if (ClickService.INSTANCE.isAway(event.getEntityMounting())) event.setCanceled(true);
    }

    // 躺上别的维度的床同样会留下错位的睡眠状态。
    @SubscribeEvent
    public static void sleep(PlayerSleepInBedEvent event) {
        if (ClickService.INSTANCE.isAway(event.getEntity())) event.setResult(Player.BedSleepingProblem.OTHER_PROBLEM);
    }

    // 换维度传送会在“所在世界”已被换掉时移除、加入玩家实体。
    @SubscribeEvent
    public static void travel(EntityTravelToDimensionEvent event) {
        if (ClickService.INSTANCE.isAway(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void death(LivingDeathEvent event) {
        ClickService.INSTANCE.returnHome(event.getEntity());
    }
}
