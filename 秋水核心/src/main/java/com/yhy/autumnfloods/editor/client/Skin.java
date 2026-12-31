package com.yhy.autumnfloods.editor.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.patternsearch.Tooltips;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/** 编辑器的「秘典」样式：深紫书封框、金色点缀、米黄内页。贴图图集由设计稿脚本导出。 */
final class Skin implements Tooltips.Skin {
    static final Skin INSTANCE = new Skin();

    static final int BACK = 0xF4120B11;
    static final int INK = 0xFF33202F;
    static final int DIM = 0xFF5E4455;
    static final int FAINT = 0xFF80695F;
    static final int KEPT = 0xFF2F6B4A;
    static final int BRACKET = 0xFF7B3F8F;
    static final int NUMBER = 0xFF1F5F8A;
    static final int TITLE = 0xFFF6E7C1;
    static final int ON_COVER = 0xFFD9C3D3;
    static final int OFF = 0xFFBFA6BA;
    static final int BUTTON_INK = 0xFFE8D6E2;
    static final int ERROR = 0xFF9A1F1F;
    static final int GOLD = 0xFFBD9243;
    static final int BRIGHT_GOLD = 0xFFF3DC9C;
    static final int GUIDE = 0xFFCBB893;
    static final int HOVER = 0x268A672C;
    static final int SELECT = 0x66BD9243;
    /** 插入线与选区侧标：旧书朱笔的朱砂红。 */
    static final int INSERT = 0xFFB4442E;
    static final int INSERT_HINT = 0x66B4442E;
    static final int BRASS = 0xFFE5C377;
    static final int BRASS_DARK = 0xFF8A672C;
    static final int SECONDARY_MARK = 0xFFD0634A;
    static final int PATTERN = 0xFF6A2C91;
    static final int GRID_DOT = 0xFF6A3C84;
    static final int SHADOW = 0x50201018;

    private static final ResourceLocation ATLAS =
            new ResourceLocation(AutumnFloods.ID, "textures/gui/editor.png");
    private static final int HEAD = 0x5B0F75;
    private static final ResourceLocation LEFT_PAGE =
            new ResourceLocation(AutumnFloods.ID, "textures/gui/editor_page_left.png");
    private static final ResourceLocation RIGHT_PAGE =
            new ResourceLocation(AutumnFloods.ID, "textures/gui/editor_page_right.png");

    /** 图集里的一块九宫格。 */
    enum Piece {
        COVER(0, 0, 78, 4),
        BUTTON(0, 80, 16, 3), BUTTON_ON(18, 80, 16, 3), BUTTON_OFF(36, 80, 16, 3), BUTTON_HOVER(54, 80, 16, 3),
        SLOT(0, 100, 22, 2), SLOT_ON(24, 100, 22, 3), TIP(0, 124, 32, 3);

        private final int u;
        private final int v;
        private final int size;
        private final int border;

        Piece(int u, int v, int size, int border) {
            this.u = u;
            this.v = v;
            this.size = size;
            this.border = border;
        }
    }

    private Skin() {}

    static void draw(GuiGraphics graphics, Piece piece, int x, int y, int width, int height) {
        RenderSystem.enableBlend();
        graphics.blitNineSliced(ATLAS, x, y, width, height, piece.border, piece.border, piece.border, piece.border,
                piece.size, piece.size, piece.u, piece.v);
    }

    /** 书页：左页米黄，右页象牙白；靠书脊的一侧暗边更宽。 */
    static void page(GuiGraphics graphics, boolean left, int x, int y, int width, int height) {
        RenderSystem.enableBlend();
        // 左右边宽须相同：原版画右侧中段时用的是左边宽
        graphics.blitNineSliced(left ? LEFT_PAGE : RIGHT_PAGE, x, y, width, height, 14, 10, 14, 10, 156, 148, 0, 0);
    }

    /** 浮在书页上的框带一道投影，和页面分开。 */
    static void floating(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x + 2, y + height, x + width + 2, y + height + 2, SHADOW);
        graphics.fill(x + width, y + 2, x + width + 2, y + height, SHADOW);
        draw(graphics, Piece.TIP, x, y, width, height);
    }

    /** 把为深底配的颜色压暗到米黄底上看得清，保留色相。 */
    private static int readable(int rgb) {
        double red = rgb >> 16 & 255, green = rgb >> 8 & 255, blue = rgb & 255;
        while (0.2126 * linear(red) + 0.7152 * linear(green) + 0.0722 * linear(blue) > 0.12) {
            red *= 0.9;
            green *= 0.9;
            blue *= 0.9;
        }
        return (int) red << 16 | (int) green << 8 | (int) blue;
    }

    private static double linear(double channel) {
        var value = channel / 255;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    /** 米黄底上的文字：没指定颜色或白色的用 plain，原版的蓝、灰换成书页墨色，其余颜色压暗。 */
    static FormattedCharSequence onPage(FormattedCharSequence text, int plain) {
        return sink -> text.accept((index, style, codePoint) -> {
            var color = style.getColor();
            int ink;
            if (color == null || color.getValue() == 0xFFFFFF) ink = plain;
            else if (color.getValue() == 0x5555FF) ink = HEAD;
            else if (color.getValue() == 0xAAAAAA) ink = DIM;
            else if (color.getValue() == 0x555555) ink = 0x4A3445;
            else ink = readable(color.getValue());
            return sink.accept(index, style.withColor(TextColor.fromRgb(ink & 0xFFFFFF)), codePoint);
        });
    }

    @Override
    public void box(GuiGraphics graphics, List<FormattedCharSequence> lines, int x, int y) {
        var font = Minecraft.getInstance().font;
        var width = lines.stream().mapToInt(font::width).max().orElse(0);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        floating(graphics, x - 4, y - 4, width + 8, lines.size() * 10 + 6);
        for (var line = 0; line < lines.size(); line++)
            graphics.drawString(font, onPage(lines.get(line), INK), x, y + line * 10, INK, false);
        graphics.pose().popPose();
    }

    @Override
    public void selected(GuiGraphics graphics, int x, int y, int width) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 401);
        graphics.fill(x - 2, y - 1, x + width + 2, y + 9, SELECT);
        graphics.pose().popPose();
    }

    @Override
    public int hintColor() {
        return DIM;
    }
}
