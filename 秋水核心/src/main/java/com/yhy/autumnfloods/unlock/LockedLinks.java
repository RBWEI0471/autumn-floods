package com.yhy.autumnfloods.unlock;

import com.yhy.autumnfloods.mixin.unlock.BookEntryAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.text.SpanState;

/** 指向未解锁章节或页的 $(l:…)：提示“未解锁”，点了不跳转。 */
public final class LockedLinks {
    private static final String LINK = "l:";

    private LockedLinks() {}

    public static void apply(String command, SpanState state) {
        if (!command.startsWith(LINK) || command.matches("l:https?:.*")) return;
        var target = command.substring(LINK.length());
        var hash = target.indexOf('#');
        var path = hash < 0 ? target : target.substring(0, hash);
        var id = ResourceLocation.tryParse(path.contains(":") ? path : state.book.id.getNamespace() + ":" + path);
        if (id == null) return;
        var entry = state.book.getContents().entries.get(id);
        if (entry == null || !entry.isLocked() && !lockedPage(entry, hash < 0 ? null : target.substring(hash + 1)))
            return;
        state.tooltip = Component.translatable("patchouli.gui.lexicon.locked").withStyle(ChatFormatting.GRAY);
        state.onClick = () -> true;
    }

    private static boolean lockedPage(BookEntry entry, String anchor) {
        if (anchor == null || entry.getPageFromAnchor(anchor) >= 0) return false;
        return ((BookEntryAccess) (Object) entry).autumnfloods$allPages().stream()
                .anyMatch(page -> page.sourceObject != null && page.sourceObject.has("anchor")
                        && anchor.equals(page.sourceObject.get("anchor").getAsString()));
    }
}
