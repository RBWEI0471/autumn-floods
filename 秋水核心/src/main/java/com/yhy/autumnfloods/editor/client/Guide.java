package com.yhy.autumnfloods.editor.client;

import com.yhy.autumnfloods.patternsearch.Manuals;
import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import vazkii.patchouli.api.PatchouliAPI;
import vazkii.patchouli.common.book.BookRegistry;

/** 名称页的“指南”：打开时换掉右页的正文，写操作规则。 */
final class Guide {
    private static final String KEY = "autumnfloods.editor.guide.names.";
    /** 规则条数，与语言文件一致。 */
    private static final int RULES = 5;
    private static ItemStack icon;

    private Guide() {}

    /** 本包手册的物品；没有就用咒法学手册。 */
    static ItemStack icon() {
        if (icon == null) {
            var book = BookRegistry.INSTANCE.books.containsKey(Manuals.AUTUMN) ? Manuals.AUTUMN
                    : new ResourceLocation("hexcasting", "thehexbook");
            icon = PatchouliAPI.get().getBookStack(book);
        }
        return icon;
    }

    /** 在给定范围画指南文字，返回修正后的滚动行数。 */
    static int draw(GuiGraphics graphics, int left, int top, int right, int bottom, int scroll) {
        var font = Minecraft.getInstance().font;
        var lines = new ArrayList<FormattedCharSequence>();
        var indents = new ArrayList<Integer>();
        for (var number = 1; number <= RULES; number++) {
            var prefix = number + ". ";
            var hang = font.width(prefix);
            var wrapped = Wrap.lines(font, prefix + Component.translatable(KEY + number).getString(), right - left - 8,
                    hang);
            for (var index = 0; index < wrapped.size(); index++) {
                lines.add(Component.literal(wrapped.get(index)).getVisualOrderText());
                indents.add(index == 0 ? 0 : hang);
            }
            lines.add(FormattedCharSequence.EMPTY);
            indents.add(0);
        }
        var room = Math.max(1, (bottom - top) / 10);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, lines.size() - room)));
        for (var line = 0; line < Math.min(room, lines.size() - scroll); line++)
            graphics.drawString(font, lines.get(scroll + line), left + indents.get(scroll + line), top + line * 10,
                    Skin.INK, false);
        if (lines.size() > room) {
            var thumb = Math.max(8, (bottom - top) * room / lines.size());
            var offset = ((bottom - top) - thumb) * scroll / (lines.size() - room);
            graphics.fill(right - 1, top + offset, right + 1, top + offset + thumb, Skin.BRASS_DARK);
        }
        return scroll;
    }
}
