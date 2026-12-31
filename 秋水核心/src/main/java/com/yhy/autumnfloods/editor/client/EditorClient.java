package com.yhy.autumnfloods.editor.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.editor.CodeMessages;
import com.yhy.autumnfloods.editor.EditorView;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.gui.GuiAdvancementsExt;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class EditorClient {
    private EditorClient() {}

    public static void accept(EditorView view) {
        var minecraft = Minecraft.getInstance();
        if (view.open()) minecraft.setScreen(new EditorScreen(view));
        else if (minecraft.screen instanceof EditorScreen screen) screen.accept(view);
    }

    public static void accept(CodeMessages.Document document) {
        if (Minecraft.getInstance().screen instanceof EditorScreen screen) screen.accept(document);
    }

    public static void accept(CodeMessages.Result result) {
        if (Minecraft.getInstance().screen instanceof EditorScreen screen) screen.accept(result);
    }

    public static void accept(CodeMessages.Value value) {
        if (Minecraft.getInstance().screen instanceof EditorScreen screen) screen.accept(value);
    }

    /** 编辑器名称页开着时手册进右栏；返回 false 时照常整屏打开。 */
    public static boolean embedBook(GuiBook gui, boolean push) {
        if (!(Minecraft.getInstance().screen instanceof EditorScreen screen) || !screen.hostsBook()) return false;
        if (gui.canBeOpened()) {
            screen.showBook(gui, push);
            gui.onFirstOpened();
        }
        return true;
    }

    public static void bookTooltip(GuiBook gui, GuiGraphics graphics, int x, int y, Operation<Void> original) {
        if (Minecraft.getInstance().screen instanceof EditorScreen screen
                && screen.bookTooltip(gui, graphics, x, y, original)) return;
        original.call(graphics, x, y);
    }

    public static boolean plainCategory(GuiGraphics graphics, AbstractWidget button) {
        return Minecraft.getInstance().screen instanceof EditorScreen screen
                && screen.plainCategory(graphics, button);
    }

    public static boolean bookPaper(GuiBook gui, GuiGraphics graphics) {
        return Minecraft.getInstance().screen instanceof EditorScreen screen && screen.bookPaper(gui, graphics);
    }

    public static float ribbonShift(GuiBook gui) {
        return Minecraft.getInstance().screen instanceof EditorScreen screen ? screen.ribbonShift(gui) : 0;
    }

    public static boolean openLink(String address) {
        var minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof EditorScreen screen)) return false;
        minecraft.setScreen(new ConfirmLinkScreen(yes -> {
            if (yes) Util.getPlatform().openUri(address);
            minecraft.setScreen(screen);
        }, address, false));
        return true;
    }

    /** 手册里的进度页会换掉整个界面，内嵌时不开。 */
    @SubscribeEvent
    public static void keepEditor(ScreenEvent.Opening event) {
        if (event.getCurrentScreen() instanceof EditorScreen && event.getNewScreen() instanceof GuiAdvancementsExt)
            event.setCanceled(true);
    }

    /** 编辑器开着时整层 HUD 不画；按界面判断，关掉自然恢复。 */
    @SubscribeEvent
    public static void hideHud(RenderGuiEvent.Pre event) {
        if (Minecraft.getInstance().screen instanceof EditorScreen) event.setCanceled(true);
    }
}
