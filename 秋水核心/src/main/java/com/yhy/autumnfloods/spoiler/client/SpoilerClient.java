package com.yhy.autumnfloods.spoiler.client;

import com.yhy.autumnfloods.AutumnFloods;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import vazkii.patchouli.client.base.PersistentData;
import vazkii.patchouli.client.book.gui.GuiBookEntry;
import vazkii.patchouli.client.book.gui.GuiBookLanding;
import vazkii.patchouli.common.book.Book;
import vazkii.patchouli.common.book.BookRegistry;

/** 临时放开的章节及剩余刻数；游戏暂停时不走。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class SpoilerClient {
    private static final ResourceLocation BOOK = new ResourceLocation("patchouli", "autumn_floods");
    private static final Map<ResourceLocation, Integer> open = new HashMap<>();

    private SpoilerClient() {}

    public static boolean revealed(ResourceLocation chapter) {
        return open.containsKey(chapter);
    }

    public static void reveal(ResourceLocation chapter, int ticks) {
        open.put(chapter, ticks);
        Book book = BookRegistry.INSTANCE.books.get(BOOK);
        if (book != null) book.reloadLocks(true);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || open.isEmpty() || Minecraft.getInstance().isPaused()) return;
        Set<ResourceLocation> expired = new HashSet<>();
        for (var entry : open.entrySet()) {
            entry.setValue(entry.getValue() - 1);
            if (entry.getValue() <= 0) expired.add(entry.getKey());
        }
        if (expired.isEmpty()) return;
        open.keySet().removeAll(expired);
        Book book = BookRegistry.INSTANCE.books.get(BOOK);
        if (book == null) return;
        book.reloadLocks(true);
        leave(book, expired);
        forget(book, expired);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        if (open.isEmpty()) return;
        Book book = BookRegistry.INSTANCE.books.get(BOOK);
        if (book != null) forget(book, open.keySet());
        open.clear();
    }

    /** 正停在锁回的章节上（含翻页历史里）时退回封面。 */
    private static void leave(Book book, Set<ResourceLocation> chapters) {
        var contents = book.getContents();
        contents.guiStack.removeIf(gui -> gui instanceof GuiBookEntry page && chapters.contains(page.getEntry().getId()));
        if (contents.currentGui instanceof GuiBookEntry page && chapters.contains(page.getEntry().getId())) {
            var minecraft = Minecraft.getInstance();
            contents.guiStack.clear();
            contents.currentGui = new GuiBookLanding(book);
            if (minecraft.screen == page) minecraft.setScreen(contents.currentGui);
        }
    }

    /** 抹掉阅读记录、历史与书签，日后正常解锁时仍显示为未读。 */
    private static void forget(Book book, Set<ResourceLocation> chapters) {
        var data = PersistentData.data.getBookData(book);
        boolean changed = data.viewedEntries.removeIf(chapters::contains);
        changed |= data.history.removeIf(chapters::contains);
        changed |= data.bookmarks.removeIf(mark -> chapters.contains(mark.entry));
        if (changed) PersistentData.save();
    }
}
