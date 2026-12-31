package com.yhy.autumnfloods.effecticons;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

// 背包的状态效果改为只显示图标，竖排在背包左侧
@Mod.EventBusSubscriber(modid=AutumnFloods.ID,value=Dist.CLIENT)
public final class EffectIconColumn {
    private EffectIconColumn() {}

    public static int x(AbstractContainerScreen<?> screen) {
        return Math.max(0,screen.getGuiLeft()-34);
    }

    @SubscribeEvent public static void place(ScreenEvent.RenderInventoryMobEffects event) {
        if(!(event.getScreen() instanceof AbstractContainerScreen<?> screen))return;
        event.setCompact(true);
        event.setHorizontalOffset(x(screen));
    }
}
