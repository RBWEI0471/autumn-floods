package com.yhy.autumnfloods.addonbook;

import com.yhy.autumnfloods.patternsearch.Manuals;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookCategory;
import vazkii.patchouli.client.book.gui.GuiBookEntry;
import vazkii.patchouli.client.book.text.SpanState;
import vazkii.patchouli.common.book.BookRegistry;

/** 收录页里的 $(l:…)：认收录页之间的互链，秋水手册里没有的页转到咒法学手册。 */
public final class AddonLinks {
    private static final String LINK = "l:";

    private AddonLinks() {}

    private static boolean applies(String command, SpanState state) {
        return command.startsWith(LINK) && !command.matches("l:https?:.*")
                && state.gui instanceof GuiBookEntry gui && AddonEntries.isCollected(gui.getEntry());
    }

    private static boolean has(SpanState state, String id) {
        var location = ResourceLocation.tryParse(id);
        var contents = state.book.getContents();
        return location != null
                && (contents.entries.containsKey(location) || contents.categories.containsKey(location));
    }

    public static String rewrite(String command, SpanState state) {
        if (!applies(command, state)) return command;
        return LINK + AddonRules.link(command.substring(LINK.length()), id -> has(state, id));
    }

    /** 帕秋莉按秋水手册解析完之后，目标不在秋水手册里的改为打开咒法学手册。 */
    public static void fallback(String command, SpanState state) {
        if (!applies(command, state)) return;
        var target = command.substring(LINK.length());
        var hash = target.indexOf('#');
        var path = hash < 0 ? target : target.substring(0, hash);
        if (has(state, path.contains(":") ? path : AddonRules.OWN + ":" + path)) return;
        var book = BookRegistry.INSTANCE.books.get(Manuals.BASE);
        var id = ResourceLocation.tryParse(AddonRules.hexTarget(target));
        if (book == null || id == null) return;
        var contents = book.getContents();
        var entry = contents.entries.get(id);
        var category = contents.categories.get(id);
        if (entry != null) {
            var anchorPage = hash < 0 ? -1 : entry.getPageFromAnchor(target.substring(hash + 1));
            var spread = Math.max(anchorPage, 0) / 2;
            state.tooltip = entry.isLocked()
                    ? Component.translatable("patchouli.gui.lexicon.locked").withStyle(ChatFormatting.GRAY)
                    : entry.getName();
            state.onClick = () -> {
                contents.openLexiconGui(new GuiBookEntry(book, entry, spread), true);
                GuiBook.playBookFlipSound(book);
                return true;
            };
        } else if (category != null) {
            state.tooltip = category.getName();
            state.onClick = () -> {
                contents.openLexiconGui(new GuiBookCategory(book, category), true);
                GuiBook.playBookFlipSound(book);
                return true;
            };
        }
    }
}
