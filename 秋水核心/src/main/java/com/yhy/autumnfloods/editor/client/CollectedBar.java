package com.yhy.autumnfloods.editor.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.yhy.autumnfloods.patternsearch.PatternCatalog;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** 左页底部的一排收录图案，放不下时滚轮横向滚动。 */
final class CollectedBar {
    static final int HEIGHT = 19;
    private static final int CELL = 18;
    private static final int STEP = CELL + 2;

    private int left;
    private int right;
    private int top;
    private int scroll;

    void layout(int left, int right, int top) {
        this.left = left;
        this.right = right;
        this.top = top;
    }

    boolean contains(double x, double y) {
        return x >= left && x < right && y >= top && y < top + HEIGHT;
    }

    private static List<PatternCatalog.Info> items() {
        var items = new ArrayList<PatternCatalog.Info>();
        for (var id : Collected.list()) {
            var info = PatternCatalog.byId(id);
            if (info != null) items.add(info);
        }
        return items;
    }

    private int room() {
        return Math.max(1, (right - left + 2) / STEP);
    }

    void scrollBy(int cells) {
        scroll = Math.max(0, Math.min(scroll + cells, items().size() - room()));
    }

    /** 鼠标所指的图案。 */
    PatternCatalog.@Nullable Info at(double x, double y) {
        if (!contains(x, y) || y >= top + CELL || (x - left) % STEP >= CELL) return null;
        var column = (int) (x - left) / STEP;
        var items = items();
        return column < room() && scroll + column < items.size() ? items.get(scroll + column) : null;
    }

    /** 所指图案那一格的左边。 */
    int cellLeft(double x) {
        return left + (int) (x - left) / STEP * STEP;
    }

    int top() {
        return top;
    }

    void render(GuiGraphics graphics, int x, int y) {
        var font = Minecraft.getInstance().font;
        graphics.fill(left, top - 3, right, top - 2, Skin.GUIDE);
        var items = items();
        if (items.isEmpty()) {
            var lines = Wrap.lines(font, Component.translatable("autumnfloods.editor.collected.empty").getString(),
                    right - left, 0);
            var line = top + (lines.size() > 1 ? 1 : 5);
            for (var text : lines.subList(0, Math.min(2, lines.size()))) {
                graphics.drawString(font, text, left, line, Skin.FAINT, false);
                line += 9;
            }
            return;
        }
        scrollBy(0);
        var end = Math.min(items.size(), scroll + room());
        for (var index = scroll; index < end; index++) {
            var cell = left + (index - scroll) * STEP;
            if (x >= cell && x < cell + CELL && y >= top && y < top + CELL)
                graphics.fill(cell, top, cell + CELL, top + CELL, Skin.SELECT);
            graphics.renderOutline(cell, top, CELL, CELL, Skin.BRASS_DARK);
        }
        graphics.flush();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        for (var index = scroll; index < end; index++) {
            var info = items.get(index);
            RowTooltips.thumbnail(graphics.pose().last().pose(), info.pattern(info.startDir()),
                    left + (index - scroll) * STEP + 1, top + 1, CELL - 2);
        }
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        if (items.size() > room()) {
            var width = right - left;
            var thumb = Math.max(8, width * room() / items.size());
            var offset = (width - thumb) * scroll / (items.size() - room());
            graphics.fill(left + offset, top + CELL, left + offset + thumb, top + CELL + 1, Skin.BRASS_DARK);
        }
    }
}
