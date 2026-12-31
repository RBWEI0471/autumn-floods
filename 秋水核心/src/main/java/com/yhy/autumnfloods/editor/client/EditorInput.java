package com.yhy.autumnfloods.editor.client;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 编辑器开着时鼠标事件由它最先接走，直接交给编辑器界面处理并取消事件，其他模组（物品列表、鼠标增强等）
 * 的屏幕监听就不会再把点击、拖动、滚轮吃掉。只对编辑器界面。
 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
final class EditorInput {
    private EditorInput() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void pressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof EditorScreen screen)) return;
        screen.mouseClicked(event.getMouseX(), event.getMouseY(), event.getButton());
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void released(ScreenEvent.MouseButtonReleased.Pre event) {
        if (!(event.getScreen() instanceof EditorScreen screen)) return;
        screen.mouseReleased(event.getMouseX(), event.getMouseY(), event.getButton());
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void dragged(ScreenEvent.MouseDragged.Pre event) {
        if (!(event.getScreen() instanceof EditorScreen screen)) return;
        screen.mouseDragged(event.getMouseX(), event.getMouseY(), event.getMouseButton(), event.getDragX(),
                event.getDragY());
        event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void scrolled(ScreenEvent.MouseScrolled.Pre event) {
        if (!(event.getScreen() instanceof EditorScreen screen)) return;
        screen.mouseScrolled(event.getMouseX(), event.getMouseY(), event.getScrollDelta());
        event.setCanceled(true);
    }
}
