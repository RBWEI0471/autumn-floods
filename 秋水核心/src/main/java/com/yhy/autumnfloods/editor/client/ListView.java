package com.yhy.autumnfloods.editor.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.yhy.autumnfloods.editor.Edits;
import com.yhy.autumnfloods.editor.IotaTree;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/**
 * 一侧内容的名称列表：行、选区、插入处、滚动和收起状态。
 * 行的尺寸按 1 倍写，整块随缩放放大；取点时先换回缩放坐标。
 */
final class ListView {
    private static final int ROW = 16;
    private static final int THUMB = 14;
    private static final int FOLD = 8;
    private static final int REMOVE = 9;

    final int side;
    private final Set<Rows.Key> folded = new HashSet<>();
    private @Nullable CompoundTag content;
    private List<Rows.Row> rows = List.of();
    private boolean inserting = true;
    /** 插入状态下是插入处下面那一行的序号。 */
    private int gap;
    /** 选中状态下选区两端的行。 */
    private int anchor;
    private int focus;
    private int scroll;

    private int left;
    private int right;
    private int top;
    private int bottom;
    private float zoom = 1;

    ListView(int side) {
        this.side = side;
    }

    /** 屏幕上的位置：left 到 right 是书页内侧，top 是第一行上沿。 */
    void layout(int left, int right, int top, int bottom, float zoom) {
        this.left = left;
        this.right = right;
        this.top = top;
        this.bottom = bottom;
        this.zoom = zoom;
    }

    void content(@Nullable CompoundTag next) {
        content = next;
        rows = Rows.of(content, folded);
        clamp();
    }

    @Nullable CompoundTag content() {
        return content;
    }

    /** 换了目标物品或书页：插入处回到末尾。收起状态按内容记，照旧保留。 */
    void reset() {
        inserting = true;
        gap = Integer.MAX_VALUE;
        scroll = 0;
        clamp();
    }

    List<Rows.Row> rows() {
        return rows;
    }

    boolean inserting() {
        return inserting;
    }

    // 选区与插入处

    @Nullable Edits.Span selection() {
        return inserting ? null : Rows.span(side, rows, anchor, focus);
    }

    boolean selected(int row) {
        return !inserting && Rows.covered(rows.get(row), selection());
    }

    /** 插入时是插入处；有选区时是选区之后。 */
    Edits.Spot insertionSpot() {
        if (inserting) return spot(gap);
        var span = selection();
        return new Edits.Spot(side, span.parent(), span.from() + span.count());
    }

    Edits.Spot spot(int at) {
        return Rows.spot(side, content, rows, at);
    }

    int gap() {
        return gap;
    }

    void insertAt(int at) {
        inserting = true;
        gap = at;
        clamp();
        reveal();
    }

    void insertAt(int[] parent, int index) {
        insertAt(Rows.gapFor(rows, parent, index));
    }

    void select(int row) {
        inserting = false;
        anchor = focus = row;
        clamp();
        reveal();
    }

    void selectItems(int[] parent, int from, int count) {
        var first = Rows.gapFor(rows, parent, from);
        var end = Rows.gapFor(rows, parent, from + count);
        if (first >= rows.size()) {
            insertAt(first);
            return;
        }
        inserting = false;
        anchor = first;
        focus = Math.max(first, end - 1);
        clamp();
        reveal();
    }

    void extend(int row) {
        if (inserting) {
            anchor = Math.min(gap, rows.size() - 1);
            inserting = false;
        }
        focus = row;
        clamp();
    }

    void step(int delta) {
        if (inserting) insertAt(Math.max(0, gap + delta));
        else select(Math.max(0, focus + delta));
    }

    void toggle(int row) {
        var key = rows.get(row).key();
        if (key == null) return;
        if (!folded.remove(key)) folded.add(key);
        rows = Rows.of(content, folded);
        select(Math.min(row, rows.size() - 1));
    }

    private void clamp() {
        if (rows.isEmpty()) inserting = true;
        gap = Math.max(0, Math.min(gap, rows.size()));
        anchor = Math.max(0, Math.min(anchor, rows.size() - 1));
        focus = Math.max(0, Math.min(focus, rows.size() - 1));
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() + 1 - visible())));
    }

    // 版面与取点

    private int originX() {
        return left + 2;
    }

    private int innerWidth() {
        return (int) ((right - 7 - originX()) / zoom);
    }

    private int visible() {
        return Math.max(1, (int) ((bottom - 3 - top) / (ROW * zoom)));
    }

    /** 让光标处于可见范围。 */
    void reveal() {
        var at = inserting ? gap : focus;
        if (at < scroll) scroll = at;
        var last = inserting ? at : at + 1;
        if (last > scroll + visible()) scroll = last - visible();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() + 1 - visible())));
    }

    void scrollBy(int delta) {
        scroll = Math.max(0, Math.min(scroll + delta, Math.max(0, rows.size() + 1 - visible())));
    }

    /** 拖动时靠近上下边就滚。 */
    void autoScroll(double y) {
        if (y < top + 10) scrollBy(-1);
        else if (y > bottom - 12) scrollBy(1);
    }

    boolean contains(double x, double y) {
        return x >= left && x < right && y >= top - 3 && y < bottom;
    }

    int rowTop(int row) {
        return top + Math.round((row - scroll) * ROW * zoom);
    }

    /** 鼠标所在的行，行外为 -1。 */
    int rowAt(double y) {
        var local = (y - top) / zoom;
        if (local < 0) return -1;
        var row = scroll + (int) (local / ROW);
        return row < rows.size() && row < scroll + visible() ? row : -1;
    }

    /** 框选时鼠标越过上下边就取两端的行。 */
    int nearestRow(double y) {
        var row = scroll + (int) Math.floor((y - top) / zoom / ROW);
        return Math.max(0, Math.min(row, rows.size() - 1));
    }

    /** 鼠标指着两行之间或末尾空白时的插入处，指着行本身时为 -1。 */
    int gapAt(double y) {
        var row = rowAt(y);
        if (row < 0) return y < top ? scroll : rows.size();
        var offset = (y - top) / zoom % ROW;
        if (offset < 4) return row;
        if (offset >= ROW - 4) return row + 1;
        return -1;
    }

    /** 拖放的落点：离鼠标最近的行间。 */
    int dropGap(double y) {
        var at = scroll + (int) Math.round((y - top) / zoom / ROW);
        return Math.max(0, Math.min(at, rows.size()));
    }

    /** 缩进过深时不再右移，留出缩略图和几个字的地方。 */
    private int itemStart(Rows.Row row) {
        return Math.min(4 + row.indent() * 9, innerWidth() - FOLD - THUMB - 30);
    }

    private double localX(double x) {
        return (x - originX()) / zoom;
    }

    boolean onRemove(double x, double y) {
        if (!contains(x, y) || rowAt(y) < 0) return false;
        return localX(x) >= innerWidth() - REMOVE - 1 && localX(x) < innerWidth();
    }

    boolean onFold(double x, double y) {
        var row = rowAt(y);
        if (row < 0 || !contains(x, y) || rows.get(row).key() == null) return false;
        var start = itemStart(rows.get(row));
        return localX(x) >= start - 2 && localX(x) < start + FOLD;
    }

    /** 指着行的缩略图或名字，按住拖动是搬动。 */
    boolean onItem(double x, double y, CompoundTag codes) {
        var row = rowAt(y);
        if (row < 0 || !contains(x, y)) return false;
        var start = itemStart(rows.get(row)) + FOLD;
        var end = start + THUMB + 3 + Minecraft.getInstance().font.width(label(rows.get(row), codes));
        return localX(x) >= start && localX(x) < end;
    }

    // 绘制

    private static Component label(Rows.Row row, CompoundTag codes) {
        if (row.close()) return Component.literal("]");
        if (row.folded())
            return Component.translatable(IotaTree.isList(row.iota()) ? "autumnfloods.editor.folded_list"
                    : "autumnfloods.editor.folded_paren", row.inner());
        return RowTooltips.label(row.iota(), codes);
    }

    /** pointed 是鼠标所指的行（-1 为无），drop 是拖放落点（-1 为无）。 */
    void render(GuiGraphics graphics, CompoundTag codes, boolean editable, int mouseX, int mouseY, boolean pointing,
            int drop) {
        var font = Minecraft.getInstance().font;
        var pointed = pointing && contains(mouseX, mouseY) ? rowAt(mouseY) : -1;
        var hoverGap = pointed >= 0 || pointing && contains(mouseX, mouseY) ? gapAt(mouseY) : -1;
        var end = Math.min(rows.size(), scroll + visible());
        var width = innerWidth();
        var span = selection();
        graphics.enableScissor(left, top - 3, right, bottom);
        graphics.pose().pushPose();
        graphics.pose().translate(originX(), top, 0);
        graphics.pose().scale(zoom, zoom, 1);
        for (var index = scroll; index < end; index++) {
            var row = rows.get(index);
            var y = (index - scroll) * ROW;
            if (span != null && Rows.covered(row, span)) {
                graphics.fill(1, y, width, y + ROW, Skin.SELECT);
                graphics.fill(1, y, 3, y + ROW, Skin.INSERT);
            } else if (index == pointed && hoverGap < 0) {
                graphics.fill(1, y, width, y + ROW, Skin.HOVER);
            }
            for (var level = 0; level < row.indent(); level++) {
                var guide = 6 + level * 9;
                if (guide < itemStart(row)) graphics.fill(guide, y, guide + 1, y + ROW, Skin.GUIDE);
            }
            if (row.key() != null) triangle(graphics, itemStart(row), y + 5, row.folded());
        }
        thumbnails(graphics, end);
        for (var index = scroll; index < end; index++) {
            var row = rows.get(index);
            var y = (index - scroll) * ROW;
            // 非图案行不画缩略图，文字仍与图案行对齐
            var start = itemStart(row) + FOLD + THUMB + 3;
            var color = row.close() || row.folded() ? Skin.BRACKET : RowTooltips.color(row.iota());
            var text = Skin.onPage(label(row, codes).getVisualOrderText(), color & 0xFFFFFF);
            // 悬停行右端让给删除按钮
            var removable = index == pointed && editable;
            scrolling(graphics, font, text, start, y, width - start - (removable ? REMOVE + 2 : 0), color);
            if (removable) removeButton(graphics, y, width, onRemove(mouseX, mouseY));
        }
        if (inserting && editable) line(graphics, gap, Skin.INSERT);
        if (drop >= 0) line(graphics, drop, Skin.INSERT);
        else if (editable && hoverGap >= 0 && !(inserting && hoverGap == gap))
            line(graphics, hoverGap, Skin.INSERT_HINT);
        graphics.pose().popPose();
        graphics.disableScissor();
        if (content == null || rows.isEmpty()) {
            var y = top + 5;
            for (var part : Wrap.split(font, Component.translatable("autumnfloods.editor.empty"), right - left - 14)) {
                graphics.drawString(font, part, left + 7, y, Skin.DIM, false);
                y += 10;
            }
        }
        scrollbar(graphics);
    }

    private static void triangle(GuiGraphics graphics, int x, int y, boolean closed) {
        for (var step = 0; step < 3; step++) {
            if (closed) graphics.fill(x + 1 + step, y + step, x + 2 + step, y + 5 - step, Skin.BRASS_DARK);
            else graphics.fill(x + step, y + 1 + step, x + 5 - step, y + 2 + step, Skin.BRASS_DARK);
        }
    }

    private void thumbnails(GuiGraphics graphics, int end) {
        graphics.flush();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        for (var index = scroll; index < end; index++) {
            var row = rows.get(index);
            var pattern = row.close() ? null : IotaTree.pattern(row.iota());
            if (pattern != null)
                RowTooltips.thumbnail(graphics.pose().last().pose(), pattern, itemStart(row) + FOLD,
                        (index - scroll) * ROW + 1, THUMB);
        }
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    /** 放不下的文字像原版按钮那样来回滚动；缩进和缩略图不动。在缩放坐标里调用。 */
    private void scrolling(GuiGraphics graphics, Font font, FormattedCharSequence text, int start, int y, int space,
            int color) {
        var overflow = font.width(text) - space;
        if (overflow <= 0) {
            graphics.drawString(font, text, start, y + 4, color, false);
            return;
        }
        var period = Math.max(overflow * 0.5, 3);
        var phase = Math.sin(Math.PI / 2 * Math.cos(2 * Math.PI * (Util.getMillis() / 1000.0) / period)) / 2 + 0.5;
        // 按屏幕像素取整，滚动中的像素字不抖
        var pixel = zoom * (float) Minecraft.getInstance().getWindow().getGuiScale();
        var shift = Math.round(phase * overflow * pixel) / pixel;
        // 裁剪框用屏幕坐标，不受缩放矩阵影响
        graphics.enableScissor(originX() + Math.round(start * zoom), top + Math.round(y * zoom),
                originX() + Math.round((start + space) * zoom), top + Math.round((y + ROW) * zoom));
        graphics.drawString(font, text, start - shift, y + 4, color, false);
        graphics.disableScissor();
    }

    private static void removeButton(GuiGraphics graphics, int y, int width, boolean lit) {
        var x = width - REMOVE - 1;
        graphics.fill(x, y + 3, x + REMOVE, y + 3 + REMOVE, lit ? 0xFF8B2F2F : 0x33803030);
        var color = lit ? 0xFFFBF0DC : 0xFF7A2A2A;
        for (var step = 2; step < REMOVE - 2; step++) {
            graphics.fill(x + step, y + 3 + step, x + step + 1, y + 4 + step, color);
            graphics.fill(x + REMOVE - 1 - step, y + 3 + step, x + REMOVE - step, y + 4 + step, color);
        }
    }

    /** 插入线画在两行交界上，上下两行的字都不压。在缩放坐标里调用。 */
    private void line(GuiGraphics graphics, int at, int color) {
        if (at < scroll || at > scroll + visible()) return;
        var y = (at - scroll) * ROW;
        graphics.fill(3, y - 1, innerWidth(), y + 1, color);
        for (var step = 0; step < 3; step++) graphics.fill(step, y - 3 + step, step + 1, y + 3 - step, color);
    }

    private void scrollbar(GuiGraphics graphics) {
        var total = rows.size() + 1;
        if (total <= visible()) return;
        var x = right - 5;
        var track = bottom - top - 3;
        var thumb = Math.max(8, track * visible() / total);
        var offset = Math.min(track - thumb, (track - thumb) * scroll / (total - visible()));
        // 与黄铜刻尺一套：细铜轨上一段亮铜滑块
        graphics.fill(x + 1, top, x + 2, top + track, Skin.BRASS_DARK);
        graphics.fill(x, top + offset, x + 3, top + offset + thumb, Skin.BRASS_DARK);
        graphics.fill(x, top + offset + 1, x + 2, top + offset + thumb - 1, Skin.BRASS);
    }
}
