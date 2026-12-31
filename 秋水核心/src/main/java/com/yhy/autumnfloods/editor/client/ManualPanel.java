package com.yhy.autumnfloods.editor.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.yhy.autumnfloods.mixin.editor.BookSearchAccess;
import com.yhy.autumnfloods.mixin.editor.BookSpreadAccess;
import com.yhy.autumnfloods.patternsearch.Manuals;
import com.yhy.autumnfloods.patternsearch.PatternCatalog;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import vazkii.patchouli.client.base.PersistentData;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.client.book.gui.GuiBookEntry;
import vazkii.patchouli.client.book.gui.GuiBookEntryList;
import vazkii.patchouli.client.book.gui.button.GuiButtonBook;
import vazkii.patchouli.client.book.gui.button.GuiButtonBookArrow;
import vazkii.patchouli.client.book.gui.button.GuiButtonBookBookmark;
import vazkii.patchouli.client.book.gui.button.GuiButtonBookMarkRead;

/** 嵌在右栏里的帕秋莉手册：手册界面按原尺寸排版，整体缩放平移到给定的框里。 */
final class ManualPanel {
    /** 分界线按这个宽度给右页留地方。 */
    static final int WIDE = 298;
    /** 书本贴图里两页纸面所在的范围。 */
    private static final int PAPER_X = 8;
    private static final int PAPER_Y = 7;
    private static final int PAPER_WIDE = 255;
    private static final int PAPER_TALL = 164;
    /** 纸面上方标题条、下方按钮条最少占的屏幕高度。 */
    private static final int TOP_BAR = 14;
    private static final int BOTTOM_BAR = 24;
    /** 纸面两侧合计至少露出的皮革宽度。 */
    private static final int SIDES = 14;
    /** 目录页的搜索框原本压在书封上，抬进纸面。 */
    private static final int SEARCH_TOP = 156;
    private static final int DOUBLE_CLICK = 300;
    private static final int SHADE = 0x59120B11;

    private @Nullable GuiBook gui;
    private float scale = 1;
    private float left;
    private float top;
    private @Nullable GuiBook clickedGui;
    private int clickedPage = -1;
    private long clickedAt;
    /** 裁剪是否还开着。 */
    private boolean clipping;

    private int[] clip = new int[4];
    /** 纸面上沿的屏幕坐标。 */
    private int paperTop;
    private int paperBottom;
    private @Nullable AbstractWidget previous;
    private @Nullable AbstractWidget back;
    private @Nullable AbstractWidget next;

    /** 框的左上右下：超出的部分裁掉。倍数按半个屏幕像素一档，取放得下纸面的最大档。 */
    void layout(int[] box) {
        clip = box;
        var width = box[2] - box[0];
        var height = box[3] - box[1];
        var pixels = Minecraft.getInstance().getWindow().getGuiScale();
        var steps = Math.max(1, (int) Math.min((width - SIDES) * 2 * pixels / PAPER_WIDE,
                (height - TOP_BAR - BOTTOM_BAR) * 2 * pixels / PAPER_TALL));
        scale = (float) (steps / (2 * pixels));
        var tall = Math.round(PAPER_TALL * scale);
        paperTop = box[1] + TOP_BAR + Math.max(0, height - TOP_BAR - BOTTOM_BAR - tall) / 2;
        paperBottom = paperTop + tall;
        left = (float) (Math.round((box[0] + (width - GuiBook.FULL_WIDTH * scale) / 2) * pixels) / pixels);
        top = (float) (Math.round((paperTop - PAPER_Y * scale) * pixels) / pixels);
    }

    private boolean visible(double x, double y) {
        return x >= clip[0] && x < clip[2] && y >= clip[1] && y < clip[3];
    }

    /** 下方按钮条上一个按钮的底座：左上角与宽高。side 为 -1 左端、0 中间、1 右端。 */
    private int[] base(int side) {
        var width = Math.round(18 * scale) + 8;
        var height = Math.round(10 * scale) + 6;
        var x = side < 0 ? clip[0] + 4 : side > 0 ? clip[2] - 4 - width : (clip[0] + clip[2] - width) / 2;
        return new int[] {x, paperBottom + 4, width, height};
    }

    private static boolean inside(double x, double y, int[] rect) {
        return x >= rect[0] && x < rect[0] + rect[2] && y >= rect[1] && y < rect[1] + rect[3];
    }

    /** 书封外的控件挪到按钮条和纸面里；书签列收走。 */
    private void placeWidgets() {
        previous = null;
        back = null;
        next = null;
        for (var child : gui.children()) {
            if (child instanceof GuiButtonBookArrow arrow) {
                if (arrow.left) previous = arrow;
                else next = arrow;
            } else if (child instanceof GuiButtonBookBookmark || child instanceof GuiButtonBookMarkRead) {
                ((AbstractWidget) child).setX(-10000);
            } else if (child instanceof GuiButtonBook button && button.getClass() == GuiButtonBook.class
                    && button.getWidth() == 18 && button.getHeight() == 9) {
                back = button;
            }
        }
        place(previous, -1);
        place(back, 0);
        place(next, 1);
        if (gui instanceof GuiBookEntryList)
            ((BookSearchAccess) gui).autumnfloods$searchField().setY(SEARCH_TOP);
    }

    private void place(@Nullable AbstractWidget widget, int side) {
        if (widget == null) return;
        var base = base(side);
        widget.setX((int) Math.round(localX(base[0] + base[2] / 2.0) - widget.getWidth() / 2.0));
        widget.setY((int) Math.round(localY(base[1] + base[3] / 2.0) - widget.getHeight() / 2.0));
    }

    private boolean usable(int side) {
        return side == 0 ? gui.canSeeBackButton() : gui.canSeePageButton(side < 0);
    }

    private @Nullable AbstractWidget widget(int side) {
        return side < 0 ? previous : side > 0 ? next : back;
    }

    /** 右栏皮革整片压暗，纸面随后盖在上面；须在标题行的按钮和文字之前画。 */
    static void shade(GuiGraphics graphics, int left, int top, int right, int bottom) {
        graphics.fill(left, top, right, bottom, SHADE);
    }

    /** 纸面上下的金线、按钮底座和标题条。 */
    private void frame(GuiGraphics graphics, int x, int y) {
        for (var line : new int[] {paperTop - 2, paperBottom}) {
            graphics.fill(clip[0], line, clip[2], line + 1, Skin.GOLD);
            graphics.fill(clip[0], line + 1, clip[2], line + 2, 0xFF1A0F1A);
        }
        for (var side = -1; side <= 1; side++) {
            var base = base(side);
            var piece = !usable(side) ? Skin.Piece.BUTTON_OFF
                    : inside(x, y, base) ? Skin.Piece.BUTTON_HOVER : Skin.Piece.BUTTON;
            Skin.draw(graphics, piece, base[0], base[1], base[2], base[3]);
            if (!usable(side)) faded(graphics, side);
        }
        // 按钮之间的铜线
        for (var side = -1; side < 1; side++) {
            var from = base(side);
            var start = from[0] + from[2] + 8;
            var end = base(side + 1)[0] - 8;
            var middle = from[1] + from[3] / 2;
            graphics.fill(start, middle - 1, end, middle, Skin.BRASS);
            graphics.fill(start, middle, end, middle + 1, Skin.BRASS_DARK);
        }
        var font = Minecraft.getInstance().font;
        var spreads = ((BookSpreadAccess) gui).autumnfloods$maxSpreads();
        Component title = gui.getTitle();
        var pages = "";
        if (gui instanceof GuiBookEntry open) {
            title = Component.empty().append(open.getEntry().getCategory().getName()).append(" › ")
                    .append(open.getEntry().getName());
            pages = open.getSpread() + 1 + " / " + Math.max(1, spreads);
        } else if (spreads > 1) {
            pages = gui.getSpread() + 1 + " / " + spreads;
        }
        var line = paperTop - 12;
        var right = clip[2] - 6;
        graphics.drawString(font, pages, right - font.width(pages), line, Skin.ON_COVER, false);
        var space = right - font.width(pages) - 8 - clip[0] - 6;
        var text = title.getString();
        if (font.width(text) > space) text = font.plainSubstrByWidth(text, space - font.width("…")) + "…";
        graphics.drawString(font, text, clip[0] + 6, line, Skin.ON_COVER, false);
    }

    /** 不可用的按钮手册自己不画，这里补一个淡的图标。 */
    private void faded(GuiGraphics graphics, int side) {
        var widget = widget(side);
        if (widget == null) return;
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        graphics.setColor(1, 1, 1, 0.35F);
        GuiBook.drawFromTexture(graphics, gui.book, widget.getX(), widget.getY(), side == 0 ? 308 : 272,
                side < 0 ? 10 : 0, widget.getWidth(), widget.getHeight());
        graphics.setColor(1, 1, 1, 1);
        graphics.pose().popPose();
    }

    /** 内嵌手册正在画时，分类图标只在悬停时描金边。 */
    boolean plainCategory(GuiGraphics graphics, AbstractWidget button) {
        if (!clipping) return false;
        graphics.setColor(1, 1, 1, 1);
        if (button.isHoveredOrFocused())
            graphics.renderOutline(button.getX(), button.getY(), button.getWidth(), button.getHeight(), Skin.GOLD);
        return true;
    }

    /** 内嵌这本正在画时用纸面代替书封；颜色向左页的羊皮纸靠。 */
    boolean paper(GuiBook book, GuiGraphics graphics) {
        if (book != gui || !clipping) return false;
        graphics.setColor(0.97F, 0.93F, 0.83F, 1);
        GuiBook.drawFromTexture(graphics, book.book, PAPER_X, PAPER_Y, PAPER_X, PAPER_Y, PAPER_WIDE, PAPER_TALL);
        graphics.setColor(1, 1, 1, 1);
        return true;
    }

    /** 书名缎带要右移多少才不越出可见范围。 */
    float ribbonShift(GuiBook book) {
        return book == gui && clipping ? (float) Math.max(0, localX(clip[0]) + 9) : 0;
    }

    void show(GuiBook next, boolean push) {
        if (push && gui != null && gui != next) {
            if (gui.equals(next)) return;
            next.book.getContents().guiStack.push(gui);
        }
        gui = next;
        // 手册自设的界面尺寸只对整屏有效，内嵌时按编辑器的尺寸排
        var data = PersistentData.data;
        var kept = data.bookGuiScale;
        data.bookGuiScale = 0;
        next.init(Minecraft.getInstance(), GuiBook.FULL_WIDTH, GuiBook.FULL_HEIGHT);
        data.bookGuiScale = kept;
        // 控件位置已定；宽高清零，手册便不再铺整屏的暗色底
        next.width = 0;
        next.height = 0;
    }

    private double localX(double x) {
        return (x - left) / scale;
    }

    private double localY(double y) {
        return (y - top) / scale;
    }

    void render(GuiGraphics graphics, int x, int y, float delta) {
        if (gui == null) return;
        placeWidgets();
        frame(graphics, x, y);
        // 裁掉的部分不响应悬停
        var hover = visible(x, y);
        graphics.enableScissor(clip[0], clip[1], clip[2], clip[3]);
        clipping = true;
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0);
        graphics.pose().scale(scale, scale, 1);
        gui.render(graphics, hover ? (int) localX(x) : -1000, hover ? (int) localY(y) : -1000, delta);
        graphics.pose().popPose();
        stopClipping(graphics);
    }

    private void stopClipping(GuiGraphics graphics) {
        if (!clipping) return;
        clipping = false;
        graphics.disableScissor();
    }

    /** 手册的悬浮框不裁、不放大，按屏幕坐标画。不是内嵌的这本时返回 false。 */
    boolean tooltip(GuiBook book, GuiGraphics graphics, int x, int y, Operation<Void> original) {
        if (book != gui || !clipping) return false;
        stopClipping(graphics);
        graphics.pose().pushPose();
        graphics.pose().scale(1 / scale, 1 / scale, 1);
        graphics.pose().translate(-left, -top, 0);
        original.call(graphics, (int) (left + x * scale), (int) (top + y * scale));
        graphics.pose().popPose();
        return true;
    }

    void click(double x, double y, int button) {
        if (gui == null) return;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            // 整个底座都算按在按钮上
            for (var side = -1; side <= 1; side++) {
                var widget = widget(side);
                if (widget == null || !usable(side) || !inside(x, y, base(side))) continue;
                gui.mouseClicked(widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0,
                        button);
                return;
            }
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) collect(localX(x), localY(y));
        gui.mouseClicked(localX(x), localY(y), button);
    }

    /** 同一图案页上连点两下即收录。 */
    private void collect(double x, double y) {
        if (!(gui instanceof GuiBookEntry open)) return;
        var side = y < GuiBook.TOP_PADDING || y >= GuiBook.TOP_PADDING + GuiBook.PAGE_HEIGHT ? -1
                : x >= GuiBook.LEFT_PAGE_X && x < GuiBook.LEFT_PAGE_X + GuiBook.PAGE_WIDTH ? 0
                : x >= GuiBook.RIGHT_PAGE_X && x < GuiBook.RIGHT_PAGE_X + GuiBook.PAGE_WIDTH ? 1 : -1;
        var index = open.getSpread() * 2 + side;
        var pages = open.getEntry().getPages();
        if (side < 0 || index >= pages.size()) return;
        var now = Util.getMillis();
        if (clickedGui != gui || clickedPage != index || now - clickedAt > DOUBLE_CLICK) {
            clickedGui = gui;
            clickedPage = index;
            clickedAt = now;
            return;
        }
        clickedAt = 0;
        var page = pages.get(index);
        var id = Manuals.patternId(page);
        // 卓越法术、数字和簿记员没有固定笔画，byId 查不到，不收录
        if (id != null && page.isPageUnlocked() && PatternCatalog.byId(id) != null) Collected.add(id);
    }

    void scroll(double x, double y, double delta) {
        if (gui != null) gui.mouseScrolled(localX(x), localY(y), delta);
    }

    /** 只传退格和回车：物品栏键会让手册关掉整个界面。 */
    boolean key(int key, int scancode, int modifiers) {
        if (gui == null || key != GLFW.GLFW_KEY_BACKSPACE && key != GLFW.GLFW_KEY_ENTER) return false;
        gui.keyPressed(key, scancode, modifiers);
        return true;
    }

    void type(char character, int modifiers) {
        if (gui != null) gui.charTyped(character, modifiers);
    }

    void tick() {
        if (gui != null) gui.tick();
    }
}
