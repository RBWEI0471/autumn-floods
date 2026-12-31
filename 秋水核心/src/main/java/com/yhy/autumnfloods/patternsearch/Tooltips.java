package com.yhy.autumnfloods.patternsearch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2i;

/** 提示框排版：几个框叠成一摞，整摞留在屏幕里。 */
public final class Tooltips {
    /** 换一套提示框画法；编辑器用自己的书页样式，法杖界面用原版。 */
    public interface Skin {
        void box(GuiGraphics graphics, List<FormattedCharSequence> lines, int x, int y);

        /** 标出列表框里选中的那一行。 */
        void selected(GuiGraphics graphics, int x, int y, int width);

        /** 直接画在网格上的提示字颜色。 */
        int hintColor();
    }

    /** 排好版的一摞框。 */
    public record Stack(List<List<FormattedCharSequence>> boxes, int width, int height) {}

    private static @Nullable Skin skin;

    private static final int WIDTH = 170;
    /** 一摞太高时依次试的行宽。 */
    private static final int[] WIDTHS = {WIDTH, 240, 320};
    private static final ClientTooltipPositioner EXACT =
            (screenWidth, screenHeight, x, y, width, height) -> new Vector2i(x, y);

    private Tooltips() {}

    public static void withSkin(Skin applied, Runnable drawing) {
        var before = skin;
        skin = applied;
        try {
            drawing.run();
        } finally {
            skin = before;
        }
    }

    /** 在 (x, y) 画一个框，放不下时挪回屏幕里。 */
    public static void box(GuiGraphics graphics, List<FormattedCharSequence> lines, int x, int y) {
        if (lines.isEmpty()) return;
        var window = Minecraft.getInstance().getWindow();
        x = Math.max(4, Math.min(x, window.getGuiScaledWidth() - 4 - width(lines)));
        y = Math.max(4, Math.min(y, window.getGuiScaledHeight() - 4 - lines.size() * 10));
        if (skin != null) skin.box(graphics, lines, x, y);
        else graphics.renderTooltip(Minecraft.getInstance().font, lines, EXACT, x, y);
    }

    static void selected(GuiGraphics graphics, int x, int y, int width) {
        if (skin != null) skin.selected(graphics, x, y, width);
    }

    static @Nullable Skin skin() {
        return skin;
    }

    static int width(List<FormattedCharSequence> lines) {
        return lines.stream().mapToInt(Minecraft.getInstance().font::width).max().orElse(0);
    }

    static int height(List<FormattedCharSequence> lines) {
        return lines.size() * 10 + 7;
    }

    static List<FormattedCharSequence> wrap(Component text) {
        return wrap(text, WIDTH);
    }

    private static List<FormattedCharSequence> wrap(Component text, int width) {
        return Minecraft.getInstance().font.split(text, width);
    }

    static List<FormattedCharSequence> body(Manuals.Page page) {
        return body(page, WIDTH);
    }

    private static List<FormattedCharSequence> body(Manuals.Page page, int width) {
        return wrap(ManualText.render(page.book(), page.text(), Style.EMPTY.withColor(ChatFormatting.DARK_GRAY)), width);
    }

    static String arguments(Manuals.Page page) {
        return (page.input() + " -> " + page.output()).strip();
    }

    /** 名称、各页的输入输出和说明；相同的说明只在最后一次后面写一遍。 */
    private static List<FormattedCharSequence> describe(PatternCatalog.Info info, int width) {
        var lines = new ArrayList<>(wrap(Component.literal(info.title()).withStyle(ChatFormatting.BLUE), width));
        var groups = new LinkedHashMap<String, List<Manuals.Page>>();
        for (var page : info.pages()) groups.computeIfAbsent(page.text(), key -> new ArrayList<>()).add(page);
        for (var group : groups.values()) {
            for (var page : group)
                lines.addAll(wrap(Component.literal(arguments(page)).withStyle(ChatFormatting.DARK_GRAY), width));
            if (!group.get(0).text().isEmpty()) lines.addAll(body(group.get(0), width));
        }
        return lines;
    }

    private static Stack layout(String strokes, @Nullable PatternCatalog.Info info, @Nullable Component warning,
            @Nullable Component footer, int width) {
        var boxes = new ArrayList<List<FormattedCharSequence>>();
        if (!strokes.isEmpty()) boxes.add(wrap(Component.literal(strokes), width));
        if (warning != null) boxes.add(wrap(warning, width));
        if (info != null) boxes.add(new ArrayList<>(describe(info, width)));
        if (footer != null) boxes.add(wrap(footer, width));
        return new Stack(boxes, boxes.stream().mapToInt(Tooltips::width).max().orElse(0),
                boxes.stream().mapToInt(Tooltips::height).sum());
    }

    /** 排一摞不高于 maxHeight 的框：先加宽行，仍放不下就从最长的框尾部删行。 */
    public static Stack stack(String strokes, @Nullable PatternCatalog.Info info, @Nullable Component warning,
            @Nullable Component footer, int maxHeight) {
        Stack result = null;
        for (var width : WIDTHS) {
            result = layout(strokes, info, warning, footer, width);
            if (result.height() <= maxHeight) return result;
        }
        var boxes = new ArrayList<List<FormattedCharSequence>>();
        for (var box : result.boxes()) boxes.add(new ArrayList<>(box));
        var height = result.height();
        while (height > maxHeight) {
            var longest = boxes.stream().max((a, b) -> Integer.compare(a.size(), b.size())).orElseThrow();
            if (longest.size() < 3) break;
            longest.remove(longest.size() - 1);
            longest.set(longest.size() - 1, Component.literal("……").getVisualOrderText());
            height -= 10;
        }
        return new Stack(boxes, boxes.stream().mapToInt(Tooltips::width).max().orElse(0), height);
    }

    public static void draw(GuiGraphics graphics, Stack stack, int x, int y) {
        for (var box : stack.boxes()) {
            box(graphics, box, x, y);
            y += height(box);
        }
    }

    /** 锚点右侧放不下时整摞翻到左侧。 */
    public static void pattern(GuiGraphics graphics, int x, int y, String strokes, @Nullable PatternCatalog.Info info,
            @Nullable Component warning, int screenWidth, int screenHeight) {
        var stack = stack(strokes.toUpperCase(Locale.ROOT), info, warning, null, screenHeight - 8);
        var flip = x + 12 + stack.width() > screenWidth - 4;
        var right = Math.min(x - 6, screenWidth - 4);
        var top = Math.max(4, Math.min(y - 12, screenHeight - stack.height() - 4));
        for (var box : stack.boxes()) {
            box(graphics, box, flip ? right - width(box) : x + 12, top);
            top += height(box);
        }
    }
}
