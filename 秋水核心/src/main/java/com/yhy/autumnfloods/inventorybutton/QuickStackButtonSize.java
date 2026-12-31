package com.yhy.autumnfloods.inventorybutton;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** quickstack 的“^”按钮是 10×14，改成和整理按钮一样的 10×12。要等它加完按钮，所以用最低优先级。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class QuickStackButtonSize {
    private QuickStackButtonSize() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void shrink(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen)) return;
        for (GuiEventListener listener : event.getListenersList()) {
            if (listener instanceof Button button && button.getWidth() == 10 && button.getHeight() == 14
                    && "^".equals(button.getMessage().getString())) button.setHeight(12);
        }
    }
}
