package com.yhy.autumnfloods.staff;

import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.patternsearch.Manuals;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;
import vazkii.patchouli.api.PatchouliAPI;
import vazkii.patchouli.client.book.gui.GuiBook;

/** 把界面事件交给法杖界面上的会话。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class StaffClient {
    private static @Nullable Screen staff;

    private StaffClient() {}

    private static @Nullable StaffSession session(Screen screen) {
        return (Object) screen instanceof StaffAccess access ? access.autumnfloods$session() : null;
    }

    @SubscribeEvent
    public static void key(ScreenEvent.KeyPressed.Pre event) {
        var session = session(event.getScreen());
        if (session != null && session.key(event.getKeyCode(), event.getModifiers())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void character(ScreenEvent.CharacterTyped.Pre event) {
        var session = session(event.getScreen());
        if (session != null && session.character(event.getCodePoint())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        var session = session(event.getScreen());
        if (session != null && session.click(event.getButton())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        var session = session(event.getScreen());
        if (session != null && session.scroll((int) Math.signum(event.getScrollDelta()))) event.setCanceled(true);
    }

    /** 服务端改完法杖数据后刷新开着的界面。 */
    public static void accept(CompoundTag view, boolean cleared) {
        var screen = Minecraft.getInstance().screen;
        if (screen == null) return;
        var session = session(screen);
        if (session != null) session.show(view, cleared);
    }

    /** 翻到手册的这一页，关掉手册后回到 from。 */
    public static void openManual(Screen from, Manuals.Page page) {
        returnAfterManual(from);
        PatchouliAPI.get().openBookEntry(page.book().id, page.entry().getId(), page.index());
    }

    // 手册被死亡界面顶掉或直接退出时，不能把旧界面留给下一本手册。
    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof DeathScreen) staff = null;
    }

    @SubscribeEvent
    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        staff = null;
    }

    static void returnAfterManual(Screen screen) {
        staff = screen;
    }

    /** 从法杖界面翻开的手册关掉后回到法杖界面。 */
    public static boolean closeManual(Screen closing) {
        if (!(closing instanceof GuiBook) || staff == null) return false;
        Minecraft.getInstance().setScreen(staff);
        staff = null;
        return true;
    }

}
