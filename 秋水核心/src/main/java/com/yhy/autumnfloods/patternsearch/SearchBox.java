package com.yhy.autumnfloods.patternsearch;

import at.petrak.hexcasting.api.casting.math.HexCoord;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.client.gui.GuiSpellcasting;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

/** 点格点后出现的搜索框。 */
final class SearchBox {
    private static final int ROWS = 8;

    final HexCoord spot;
    private final GuiSpellcasting gui;
    private String query = "";
    private List<PatternCatalog.Info> open = List.of();
    private int lockedCount;
    private int chosen;
    private int page;

    SearchBox(GuiSpellcasting gui, HexCoord spot) {
        this.gui = gui;
        this.spot = spot;
    }

    boolean typed() {
        return !query.isEmpty();
    }

    /** 还没打字时鼠标离格点太远就收起。 */
    boolean abandoned(double x, double y) {
        var limit = gui.hexSize() * 1.75F;
        return !typed() && gui.coordToPx(spot).distanceToSqr(new Vec2((float) x, (float) y)) > limit * limit;
    }

    void type(char character) {
        setQuery(query + character);
    }

    void erase(boolean word) {
        if (query.isEmpty()) return;
        var end = query.length() - 1;
        if (word) end = Math.max(0, query.stripTrailing().lastIndexOf(' '));
        setQuery(query.substring(0, end));
    }

    private void setQuery(String text) {
        query = text;
        chosen = 0;
        page = 0;
        lockedCount = 0;
        var found = new ArrayList<PatternCatalog.Info>();
        if (!query.isEmpty()) {
            var candidates = new ArrayList<>(PatternCatalog.search(query));
            var number = PatternCatalog.number(query);
            if (number != null && fitsScreen(number)) candidates.add(0, number);
            for (var info : candidates)
                if (PatternCatalog.locked(info)) lockedCount++;
                else found.add(info);
        }
        open = found;
    }

    /** 至少有一个起笔朝向能让整个图案落在屏幕内。 */
    private boolean fitsScreen(PatternCatalog.Info info) {
        var zero = gui.coordToPx(new HexCoord(0, 0));
        for (var dir : HexDir.values()) {
            float left = 0, right = 0, top = 0, bottom = 0;
            for (var coord : info.pattern(dir).positions(new HexCoord(0, 0))) {
                var point = gui.coordToPx(coord);
                left = Math.min(left, point.x - zero.x);
                right = Math.max(right, point.x - zero.x);
                top = Math.min(top, point.y - zero.y);
                bottom = Math.max(bottom, point.y - zero.y);
            }
            if (right - left < gui.width && bottom - top < gui.height) return true;
        }
        return false;
    }

    void choose(int delta) {
        if (open.isEmpty()) return;
        chosen = Math.floorMod(chosen + delta, open.size());
        page = 0;
    }

    void turnPage(int delta) {
        if (open.isEmpty()) return;
        var pages = open.get(chosen).pages().size();
        if (pages > 0) page = Math.floorMod(page + delta, pages);
    }

    @Nullable PatternCatalog.Info chosen() {
        return open.isEmpty() ? null : open.get(chosen);
    }

    void render(GuiGraphics graphics) {
        var anchor = gui.coordToPx(spot);
        var x = (int) anchor.x;
        var y = (int) anchor.y;
        if (!typed()) {
            var skin = Tooltips.skin();
            var prompt = Component.translatable("autumnfloods.patternsearch.start_typing")
                    .withStyle(ChatFormatting.ITALIC);
            if (skin == null) prompt.withStyle(ChatFormatting.DARK_GRAY);
            graphics.drawString(Minecraft.getInstance().font, prompt, x + 12, y - 12,
                    skin == null ? 0xFFFFFF : skin.hintColor(), skin == null);
            return;
        }
        List<FormattedCharSequence> input = List.of(Component.literal(query)
                .append(Component.literal(" " + open.size()).withStyle(ChatFormatting.DARK_GRAY))
                .getVisualOrderText());
        var list = new ArrayList<FormattedCharSequence>();
        var first = Math.max(0, Math.min(chosen - 2, open.size() - ROWS));
        for (var i = first; i < Math.min(open.size(), first + ROWS); i++)
            list.add(Component.literal(open.get(i).title())
                    .withStyle(i == chosen ? ChatFormatting.BLUE : ChatFormatting.GRAY).getVisualOrderText());
        if (lockedCount > 0)
            list.add(Component.translatable("autumnfloods.patternsearch.count_locked", lockedCount)
                    .withStyle(ChatFormatting.DARK_GRAY).getVisualOrderText());
        var detail = new ArrayList<FormattedCharSequence>();
        if (!open.isEmpty()) {
            var pages = open.get(chosen).pages();
            if (page < pages.size()) {
                var shown = pages.get(page);
                detail.addAll(Tooltips.wrap(Component.literal("[" + (page + 1) + "/" + pages.size() + "] "
                        + Tooltips.arguments(shown)).withStyle(ChatFormatting.GRAY)));
                detail.addAll(Tooltips.body(shown));
            }
        }

        var listWidth = Tooltips.width(list);
        var below = list.isEmpty() ? 0 : Tooltips.height(list);
        if (!detail.isEmpty()) below = Math.max(below, Tooltips.height(detail));
        var top = Math.max(4, Math.min(y - 12, gui.height - 4 - Tooltips.height(input) - below));
        var left = Math.max(4, Math.min(x + 12, gui.width - 4 - Math.max(Tooltips.width(input), listWidth)));
        Tooltips.box(graphics, input, left, top);
        top += Tooltips.height(input);
        Tooltips.box(graphics, list, left, top);
        if (!open.isEmpty()) Tooltips.selected(graphics, left, top + (chosen - first) * 10, listWidth);
        var detailWidth = Tooltips.width(detail);
        var beside = left + listWidth + 9;
        if (beside + detailWidth > gui.width - 4) beside = left - detailWidth - 9;
        Tooltips.box(graphics, detail, Math.max(4, beside), top);
    }
}
