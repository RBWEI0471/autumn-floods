package com.yhy.autumnfloods.recipebook;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 关掉配方书：界面摆放前把开合状态置为关，摆好后去掉配方书按钮。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class RecipeBookHidden {
    private RecipeBookHidden() {}

    @SubscribeEvent
    public static void before(ScreenEvent.Init.Pre event) {
        var player = Minecraft.getInstance().player;
        if (!(event.getScreen() instanceof RecipeUpdateListener) || player == null) return;
        for (RecipeBookType type : RecipeBookType.values()) player.getRecipeBook().getBookSettings().setOpen(type, false);
    }

    @SubscribeEvent
    public static void after(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof RecipeUpdateListener)) return;
        for (GuiEventListener listener : event.getListenersList()) {
            if (listener instanceof ImageButton) {
                event.removeListener(listener);
                return;
            }
        }
    }
}
