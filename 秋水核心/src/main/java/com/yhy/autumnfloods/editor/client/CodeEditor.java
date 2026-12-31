package com.yhy.autumnfloods.editor.client;

import com.yhy.autumnfloods.editor.CodeText;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * 书页上的代码编辑框。字按屏幕像素排在等宽格子里，行号、自动折行、选区、系统剪贴板、输入撤销和常见的
 * 代码编辑操作都在这里；输入法的上屏字符经 type 进来。对外的坐标是界面坐标。
 */
final class CodeEditor {
    private static final int HISTORY = 200;
    private static final int TAB = 4;
    private static final String INDENT = "    ";
    /** 四档字号：1080 像素高的窗口上格宽约 13、16、19、22 像素。 */
    private static final double[] SIZES = {1.45, 1.74, 2.1, 2.47};
    private static final Pattern NUMERAL = Pattern.compile("-?[0-9.]+(e-?[0-9]+)?|num_.*|vec_.*");
    private static final int STRING = 0xFF8A4B12;
    private static final int CURRENT = 0x1C8A672C;
    private static final int MATCH = 0x55A06FB5;
    private static final int FOUND = 0x4DD0A030;

    /** 屏上一行：text 里的 start 到 end；number 是原文行号，续行为 0；hang 是续行缩进的格数。 */
    private record Wrapped(int start, int end, int number, int hang) {}

    private record State(String text, int cursor, int anchor) {}

    /** 一段文字的范围。 */
    record Range(int start, int end) {}

    private final boolean writable;
    /** 「保留#n」记号，原样显示成另一种颜色。 */
    private final Set<String> kept;
    private final MonoFont mono = MonoFont.get();
    private String text;
    private int cursor;
    private int anchor;
    private int errorStart = -1;
    private int errorEnd = -1;
    private String sought = "";
    private final Deque<State> undo = new ArrayDeque<>();
    private final Deque<State> redo = new ArrayDeque<>();
    /** 上次键入后的光标位置和时间，连着打的字并成一步撤销。 */
    private int typedAt = -1;
    private long typedWhen;
    /** 每改一次文字加一。 */
    private int version;
    /** 刚插入的模板里待填的参数范围，null 表示没有；stop 是当前这个，exit 是填完后光标去处。 */
    private @Nullable List<int[]> stops;
    private int stop;
    private int exit;

    /** 编辑框在屏上的像素范围。 */
    private int left;
    private int top;
    private int width;
    private int height;
    private double scale = 1;
    private int cell = 9;
    private int row = 21;
    private int gutter = 40;
    private List<Wrapped> lines = List.of();
    private List<CodeText.Token> tokens;
    private int scroll;
    private float wantedX = -1;
    private boolean selecting;
    private long clickedAt;
    private int clickedIndex = -1;

    CodeEditor(String text, boolean writable, Set<String> kept) {
        this.text = text;
        this.writable = writable;
        this.kept = kept;
        tokens = CodeText.tokens(text);
    }

    String text() {
        return text;
    }

    int version() {
        return version;
    }

    boolean writable() {
        return writable;
    }

    int cursor() {
        return cursor;
    }

    /** 按界面坐标的范围排版；字号档位变了也经这里。 */
    void layout(int guiLeft, int guiTop, int guiWidth, int guiHeight) {
        var window = Minecraft.getInstance().getWindow();
        scale = window.getGuiScale();
        left = (int) Math.round(guiLeft * scale);
        top = (int) Math.round(guiTop * scale);
        width = (int) Math.round(guiWidth * scale);
        height = (int) Math.round(guiHeight * scale);
        cell = (int) Math.max(6, Math.round(window.getHeight() / 120D * SIZES[Zoom.index()]));
        mono.size(cell);
        row = mono.line();
        wrap();
        reveal();
    }

    // 排版

    private int cells(int codePoint) {
        if (codePoint == '\t') return TAB;
        return codePoint < 0x2E80 && mono.has(codePoint) ? 1 : 2;
    }

    private int span(int from, int to) {
        var total = 0;
        for (var i = from; i < to; i += Character.charCount(text.codePointAt(i))) total += cells(text.codePointAt(i));
        return total;
    }

    private void wrap() {
        var numbers = 1 + (int) text.chars().filter(c -> c == '\n').count();
        gutter = (Math.max(2, Integer.toString(numbers).length()) + 2) * cell;
        var room = Math.max(20, (width - gutter - cell) / cell);
        var result = new ArrayList<Wrapped>();
        var start = 0;
        for (var number = 1; ; number++) {
            var newline = text.indexOf('\n', start);
            var end = newline < 0 ? text.length() : newline;
            var leading = 0;
            while (start + leading < end && text.charAt(start + leading) == ' ') leading++;
            var from = start;
            var first = true;
            while (true) {
                var hang = first ? 0 : Math.min(leading, room / 2);
                var used = hang;
                var i = from;
                var breakAt = -1;
                while (i < end) {
                    var codePoint = text.codePointAt(i);
                    used += cells(codePoint);
                    if (used > room && i > from) break;
                    i += Character.charCount(codePoint);
                    // 优先在逗号、空格、括号后折行
                    if (codePoint == ',' || codePoint == ' ' || codePoint == ']' || codePoint == ')') breakAt = i;
                }
                var stop = i < end && breakAt > from ? breakAt : i;
                result.add(new Wrapped(from, stop, first ? number : 0, hang));
                first = false;
                if (stop >= end) break;
                from = stop;
            }
            if (newline < 0) break;
            start = newline + 1;
        }
        lines = result;
        scroll = Math.max(0, Math.min(scroll, lines.size() - 1));
    }

    private int visible() {
        return Math.max(1, height / row);
    }

    private int lineOf(int index) {
        for (var i = lines.size() - 1; i >= 0; i--)
            if (index >= lines.get(i).start()) return i;
        return 0;
    }

    private void reveal() {
        if (lines.isEmpty()) return;
        var line = lineOf(cursor);
        if (line < scroll) scroll = line;
        if (line >= scroll + visible()) scroll = line - visible() + 1;
    }

    void scrollBy(int delta) {
        scroll = Math.max(0, Math.min(scroll + delta, Math.max(0, lines.size() - visible())));
    }

    /** 字符前沿在屏上的横坐标（像素）。 */
    private int xOf(Wrapped line, int index) {
        return left + gutter + (line.hang() + span(line.start(), index)) * cell;
    }

    private int yOf(int line) {
        return top + (line - scroll) * row;
    }

    // 错误与查找

    /** 标出解析出错的范围；start 为负表示清掉。jump 为真时光标移过去。 */
    void mark(int start, int end, boolean jump) {
        errorStart = start < 0 ? -1 : Math.min(start, text.length());
        errorEnd = start < 0 ? -1 : Math.max(errorStart + 1, Math.min(end, text.length()));
        if (errorStart >= 0 && jump) {
            cursor = anchor = errorStart;
            reveal();
        }
    }

    boolean onError(double x, double y) {
        if (errorStart < 0) return false;
        var index = under(x, y);
        return index >= errorStart && index <= errorEnd;
    }

    /** 高亮所有匹配处；空串为不高亮。 */
    void seek(String query) {
        sought = query;
    }

    private int next(String query, int from, boolean forward) {
        var haystack = text.toLowerCase(Locale.ROOT);
        var needle = query.toLowerCase(Locale.ROOT);
        if (forward) {
            var at = haystack.indexOf(needle, from);
            return at >= 0 ? at : haystack.indexOf(needle);
        }
        var at = from < needle.length() ? -1 : haystack.lastIndexOf(needle, from - needle.length());
        return at >= 0 ? at : haystack.lastIndexOf(needle);
    }

    /** 选中下一处或上一处匹配；没有时返回 false。 */
    boolean find(String query, boolean forward) {
        if (query.isEmpty()) return false;
        var at = next(query, forward ? Math.max(cursor, anchor) : Math.min(cursor, anchor), forward);
        if (at < 0) return false;
        anchor = at;
        cursor = at + query.length();
        typedAt = -1;
        reveal();
        return true;
    }

    int count(String query) {
        if (query.isEmpty()) return 0;
        var haystack = text.toLowerCase(Locale.ROOT);
        var needle = query.toLowerCase(Locale.ROOT);
        var total = 0;
        for (var at = haystack.indexOf(needle); at >= 0; at = haystack.indexOf(needle, at + needle.length())) total++;
        return total;
    }

    /** 当前选中的正是匹配处时换掉它，然后跳到下一处。 */
    void replaceFound(String query, String replacement) {
        if (!writable || query.isEmpty()) return;
        if (selection().equalsIgnoreCase(query)) insert(replacement);
        find(query, true);
    }

    void replaceAll(String query, String replacement) {
        if (!writable || count(query) == 0) return;
        var result = Pattern.compile(Pattern.quote(query), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
                .matcher(text).replaceAll(java.util.regex.Matcher.quoteReplacement(replacement));
        change(result, Math.min(cursor, result.length()), Math.min(cursor, result.length()));
    }

    /** 整理格式：只动分隔符和空白，光标留在原来那个记号后面。 */
    void format() {
        if (!writable) return;
        var result = CodeText.format(text);
        if (result.equals(text)) return;
        var passed = (int) tokens.stream().filter(token -> solid(token) && token.start() < cursor).count();
        var at = 0;
        for (var token : CodeText.tokens(result)) {
            if (passed == 0) break;
            if (!solid(token)) continue;
            at = token.end();
            passed--;
        }
        change(result, at, at);
    }

    private static boolean solid(CodeText.Token token) {
        return token.kind() != CodeText.Kind.SEPARATOR && token.kind() != CodeText.Kind.NEWLINE;
    }

    // 词

    private String piece(CodeText.Token token) {
        return text.substring(token.start(), token.end());
    }

    /** 光标正跟在后面的那个词（只到光标处），不在词后时为 null。 */
    @Nullable Range typingWord() {
        if (cursor != anchor) return null;
        for (var token : tokens)
            if (token.kind() == CodeText.Kind.WORD && token.start() < cursor && cursor <= token.end())
                return new Range(token.start(), cursor);
        return null;
    }

    /** 光标在字符串的引号里面时，引号之间的内容；否则为 null。 */
    @Nullable Range stringContent() {
        if (cursor != anchor) return null;
        for (var token : tokens) {
            if (token.kind() != CodeText.Kind.STRING) continue;
            var end = token.closed() ? token.end() - 1 : token.end();
            if (token.start() < cursor && cursor <= end) return new Range(token.start() + 1, end);
        }
        return null;
    }

    /** 把一段换成选中的内容；引号后面紧跟收尾引号时光标越过它。 */
    void fill(Range range, String code) {
        if (!writable) return;
        var at = range.start() + code.length();
        var closing = range.end() < text.length() && text.charAt(range.end()) == '"' ? 1 : 0;
        change(text.substring(0, range.start()) + code + text.substring(range.end()), at + closing, at + closing);
    }

    /** 光标处或紧挨着光标的词和括号。 */
    @Nullable String wordAtCursor() {
        CodeText.Token best = null;
        for (var token : tokens)
            if (named(token) && token.start() <= cursor && cursor <= token.end()
                    && (best == null || token.kind() == CodeText.Kind.WORD)) best = token;
        return best == null ? null : piece(best);
    }

    private static boolean named(CodeText.Token token) {
        return switch (token.kind()) {
            case WORD, OPEN, CLOSE, ESCAPE -> true;
            default -> false;
        };
    }

    /** 鼠标所指的词或括号。 */
    @Nullable Range wordUnder(double x, double y) {
        var index = under(x, y);
        if (index < 0) return null;
        for (var token : tokens)
            if (named(token) && token.start() <= index && index < token.end()) return new Range(token.start(), token.end());
        return null;
    }

    String substring(Range range) {
        return text.substring(range.start(), range.end());
    }

    /** 鼠标所指的保留记号，没有时为 null。 */
    @Nullable String keptAt(double x, double y) {
        var range = wordUnder(x, y);
        return range != null && kept.contains(substring(range)) ? substring(range) : null;
    }

    // 模板

    /** 速查表和取值：把选区换成这段代码，和前后的词隔开。 */
    void place(String code, boolean template) {
        if (!writable) return;
        var from = Math.min(cursor, anchor);
        var to = Math.max(cursor, anchor);
        var before = from > 0 && " \n\t,;([{".indexOf(text.charAt(from - 1)) < 0 ? ", " : "";
        expand(from, to, before, code, template);
    }

    /** 把正在打的词换成模板，选中第一个参数。 */
    void template(Range range, String code) {
        if (writable) expand(range.start(), range.end(), "", code, true);
    }

    private void expand(int from, int to, String before, String code, boolean template) {
        var made = new StringBuilder();
        var found = new ArrayList<int[]>();
        var base = from + before.length();
        var open = -1;
        for (var i = 0; i < code.length(); i++) {
            var c = code.charAt(i);
            if (template && c == '{') {
                open = base + made.length();
            } else if (template && c == '}' && open >= 0) {
                found.add(new int[] {open, base + made.length()});
                open = -1;
            } else {
                made.append(c);
            }
        }
        var rest = text.substring(to, lineEnd(to));
        var after = "";
        // 行注释会吃掉同一行后面的内容，另起一行
        if (code.startsWith("//")) after = rest.isBlank() ? "" : "\n";
        else if (!rest.isEmpty() && (CodeText.wordPart(rest.charAt(0)) || "([{\"".indexOf(rest.charAt(0)) >= 0))
            after = ", ";
        var end = base + made.length();
        change(text.substring(0, from) + before + made + after + text.substring(to), end, end);
        if (found.isEmpty()) return;
        stops = found;
        exit = end;
        select(0);
    }

    private void select(int index) {
        stop = index;
        anchor = stops.get(index)[0];
        cursor = stops.get(index)[1];
        typedAt = -1;
        reveal();
    }

    /** 光标还在当前参数里时跳到下一个或上一个参数；返回是否跳了。 */
    private boolean jump(boolean back) {
        if (stops == null) return false;
        var range = stops.get(stop);
        if (Math.min(cursor, anchor) < range[0] || Math.max(cursor, anchor) > range[1]) {
            stops = null;
            return false;
        }
        if (back) {
            select(Math.max(0, stop - 1));
        } else if (stop + 1 < stops.size()) {
            select(stop + 1);
        } else {
            cursor = anchor = exit;
            stops = null;
            reveal();
        }
        return true;
    }

    /** from 到 to 之间换成长度差 delta 的文字后，参数范围跟着挪；改到当前参数外面时放弃。 */
    private @Nullable List<int[]> moved(int from, int to, int delta) {
        if (stops == null) return null;
        var current = stops.get(stop);
        if (from < current[0] || to > current[1]) return null;
        var result = new ArrayList<int[]>();
        for (var i = 0; i < stops.size(); i++) {
            var range = stops.get(i);
            if (i == stop) result.add(new int[] {range[0], range[1] + delta});
            else if (range[0] >= to) result.add(new int[] {range[0] + delta, range[1] + delta});
            else result.add(range);
        }
        exit += delta;
        return result;
    }

    /** 把一段换成补全选中的代码。 */
    void complete(Range range, String code) {
        if (!writable) return;
        var after = range.end() < text.length() && CodeText.wordPart(text.charAt(range.end())) ? ", " : "";
        var opening = code.equals("(") || code.equals("{");
        var closing = opening && after.isEmpty() && freeAfter(range.end()) && !escaped(range.start())
                ? code.equals("(") ? ")" : "}" : "";
        var result = text.substring(0, range.start()) + code + closing + after + text.substring(range.end());
        var at = range.start() + code.length();
        change(result, at, at);
    }

    // 绘制

    void render(GuiGraphics graphics) {
        graphics.enableScissor((int) Math.floor(left / scale), (int) Math.floor(top / scale),
                (int) Math.ceil((left + width) / scale), (int) Math.ceil((top + height) / scale));
        graphics.pose().pushPose();
        var unit = (float) (1 / scale);
        graphics.pose().scale(unit, unit, 1);
        var shownTo = Math.min(lines.size(), scroll + visible() + 1);
        var from = Math.min(cursor, anchor);
        var to = Math.max(cursor, anchor);
        var textLeft = left + gutter;
        graphics.fill(textLeft - cell, top, textLeft - cell + 1, top + height, Skin.GUIDE);
        var caretLine = lineOf(cursor);
        if (writable && caretLine >= scroll && caretLine < shownTo)
            graphics.fill(textLeft - cell + 1, yOf(caretLine), left + width, yOf(caretLine) + row, CURRENT);
        for (var index = scroll; index < shownTo; index++) {
            var line = lines.get(index);
            var y = yOf(index);
            guides(graphics, line, y);
            if (!sought.isEmpty()) {
                var haystack = text.toLowerCase(Locale.ROOT);
                var needle = sought.toLowerCase(Locale.ROOT);
                for (var at = haystack.indexOf(needle, Math.max(0, line.start() - needle.length() + 1));
                        at >= 0 && at < line.end(); at = haystack.indexOf(needle, at + needle.length()))
                    highlight(graphics, line, y, at, at + needle.length(), FOUND);
            }
            if (from != to) highlight(graphics, line, y, from, to, Skin.SELECT);
        }
        for (var bracket : matched()) {
            var index = lineOf(bracket);
            if (index < scroll || index >= shownTo) continue;
            var x = xOf(lines.get(index), bracket);
            var y = yOf(index);
            graphics.fill(x, y, x + cell, y + row, MATCH);
            graphics.fill(x, y + row - 2, x + cell, y + row, Skin.BRACKET);
        }
        glyphs(graphics, shownTo);
        if (errorStart >= 0)
            for (var index = scroll; index < shownTo; index++) underline(graphics, lines.get(index), yOf(index));
        if (writable && Util.getMillis() / 500 % 2 == 0 && caretLine >= scroll && caretLine < shownTo) {
            var x = xOf(lines.get(caretLine), cursor);
            graphics.fill(x, yOf(caretLine) + 1, x + 2, yOf(caretLine) + row - 1, Skin.INSERT);
        }
        if (lines.size() > visible()) {
            var wide = Math.max(4, cell / 2);
            var x = left + width - wide;
            var thumb = Math.max(row, height * visible() / lines.size());
            var offset = (height - thumb) * scroll / Math.max(1, lines.size() - visible());
            graphics.fill(x + wide / 2, top, x + wide / 2 + 1, top + height, Skin.BRASS_DARK);
            graphics.fill(x, top + offset, x + wide, top + offset + thumb, Skin.BRASS_DARK);
            graphics.fill(x + 1, top + offset + 1, x + wide - 1, top + offset + thumb - 1, Skin.BRASS);
        }
        graphics.pose().popPose();
        graphics.disableScissor();
    }

    /** 缩进引导线；空行沿用上下两边较浅的缩进。 */
    private void guides(GuiGraphics graphics, Wrapped line, int y) {
        var depth = leading(line.start());
        if (depth < 0) {
            var before = line.start();
            var above = -1;
            while (above < 0 && before > 0) {
                before = lineStart(before - 1);
                above = leading(before);
            }
            var after = lineEnd(line.start());
            var below = -1;
            while (below < 0 && after < text.length()) {
                below = leading(after + 1);
                after = lineEnd(after + 1);
            }
            depth = Math.max(0, Math.min(above, below));
        }
        for (var column = 0; column < depth; column += TAB) {
            var x = left + gutter + column * cell + 1;
            graphics.fill(x, y, x + 1, y + row, Skin.GUIDE);
        }
    }

    /** index 所在行开头的空格数；整行空白时为 -1。 */
    private int leading(int index) {
        var begin = lineStart(index);
        var i = begin;
        while (i < text.length() && text.charAt(i) == ' ') i++;
        return i >= text.length() || text.charAt(i) == '\n' ? -1 : i - begin;
    }

    private void glyphs(GuiGraphics graphics, int shownTo) {
        var colors = colors();
        var batch = mono.new Batch();
        Font game = Minecraft.getInstance().font;
        // 游戏字体的汉字占两格宽
        var enlarge = Math.round(cell * 4 / 9F) / 2F;
        enlarge = Math.max(1, enlarge);
        for (var index = scroll; index < shownTo; index++) {
            var line = lines.get(index);
            var y = yOf(index);
            if (line.number() > 0) {
                var number = Integer.toString(line.number());
                var x = left + gutter - 2 * cell - number.length() * cell;
                for (var i = 0; i < number.length(); i++)
                    batch.add(number.charAt(i), x + i * cell, y, index == lineOf(cursor) ? Skin.INK : Skin.FAINT);
            }
            var x = left + gutter + line.hang() * cell;
            for (var i = line.start(); i < line.end(); i += Character.charCount(text.codePointAt(i))) {
                var codePoint = text.codePointAt(i);
                var wide = cells(codePoint);
                if (codePoint != ' ' && codePoint != '\t') {
                    if (codePoint < 0x2E80 && mono.has(codePoint)) {
                        batch.add(codePoint, x, y, colors[i]);
                    } else {
                        var glyph = new String(Character.toChars(codePoint));
                        graphics.pose().pushPose();
                        graphics.pose().translate(x + Math.max(0, (wide * cell - game.width(glyph) * enlarge) / 2),
                                y + Math.round((row - 8 * enlarge) / 2), 0);
                        graphics.pose().scale(enlarge, enlarge, 1);
                        graphics.drawString(game, glyph, 0, 0, colors[i], false);
                        graphics.pose().popPose();
                    }
                }
                x += wide * cell;
            }
        }
        batch.draw(graphics);
    }

    private void highlight(GuiGraphics graphics, Wrapped line, int y, int from, int to, int color) {
        if (to <= line.start() || from > line.end()) return;
        var start = Math.max(from, line.start());
        var end = Math.max(start, Math.min(to, line.end()));
        // 选到换行处时多涂半格
        var extra = to > line.end() && line.end() < text.length() && text.charAt(line.end()) == '\n' ? cell / 2 : 0;
        graphics.fill(xOf(line, start), y, xOf(line, end) + extra, y + row, color);
    }

    private void underline(GuiGraphics graphics, Wrapped line, int y) {
        if (errorEnd <= line.start() || errorStart > line.end()) return;
        var start = Math.max(errorStart, line.start());
        var end = Math.max(start, Math.min(errorEnd, line.end()));
        var from = xOf(line, start);
        var to = Math.max(from + cell, xOf(line, end));
        for (var x = from; x < to; x++) {
            var phase = (x - from) % 6;
            var lift = phase < 3 ? phase : 6 - phase;
            graphics.fill(x, y + row - 2 - lift, x + 1, y + row - lift, Skin.ERROR);
        }
    }

    /** 光标旁的括号和与它配对的那个；没有时为空。 */
    private List<Integer> matched() {
        if (cursor != anchor) return List.of();
        var brackets = new ArrayList<CodeText.Token>();
        for (var token : tokens)
            if ((token.kind() == CodeText.Kind.OPEN || token.kind() == CodeText.Kind.CLOSE) && !escaped(token.start()))
                brackets.add(token);
        var at = -1;
        for (var i = 0; i < brackets.size(); i++) {
            var start = brackets.get(i).start();
            if (start == cursor - 1) at = i;
            else if (start == cursor && at < 0) at = i;
        }
        if (at < 0) return List.of();
        var step = brackets.get(at).kind() == CodeText.Kind.OPEN ? 1 : -1;
        var depth = 0;
        for (var i = at; i >= 0 && i < brackets.size(); i += step) {
            depth += brackets.get(i).kind() == CodeText.Kind.OPEN ? 1 : -1;
            if (depth == 0) return List.of(brackets.get(at).start(), brackets.get(i).start());
        }
        return List.of();
    }

    /** 这处括号前面是考察，它只是个图案，不开合层级。列表括号除外。 */
    private boolean escaped(int index) {
        if (index < text.length() && "[]".indexOf(text.charAt(index)) >= 0) return false;
        var i = index - 1;
        while (i >= 0 && (text.charAt(i) == ' ' || text.charAt(i) == ',' || text.charAt(i) == '\n')) i--;
        return i >= 0 && text.charAt(i) == '\\';
    }

    /** 每个字符的墨色。 */
    private int[] colors() {
        var colors = new int[text.length()];
        for (var token : tokens) {
            var color = switch (token.kind()) {
                case LINE_COMMENT, BLOCK_COMMENT -> Skin.FAINT;
                case STRING -> STRING;
                case OPEN, CLOSE, ESCAPE -> Skin.BRACKET;
                case WORD -> kept.contains(piece(token)) ? Skin.KEPT
                        : NUMERAL.matcher(piece(token)).matches() ? Skin.NUMBER : Skin.INK;
                default -> Skin.INK;
            };
            for (var i = token.start(); i < token.end(); i++) colors[i] = color;
        }
        return colors;
    }

    // 位置换算

    boolean contains(double x, double y) {
        var px = x * scale;
        var py = y * scale;
        return px >= left && px < left + width && py >= top && py < top + height;
    }

    /** 光标在界面坐标里的左沿、行顶和行底，供候选框定位；滚出视野时为 null。 */
    int @Nullable [] caret(int index) {
        var line = lineOf(index);
        if (line < scroll || line >= scroll + visible()) return null;
        return new int[] {(int) Math.round(xOf(lines.get(line), index) / scale), (int) Math.floor(yOf(line) / scale),
                (int) Math.ceil((yOf(line) + row) / scale)};
    }

    private int indexIn(Wrapped line, float column) {
        var used = (float) line.hang();
        var i = line.start();
        while (i < line.end()) {
            var codePoint = text.codePointAt(i);
            var wide = cells(codePoint);
            if (used + wide / 2F > column) return i;
            used += wide;
            i += Character.charCount(codePoint);
        }
        return line.end();
    }

    private int indexAt(double x, double y) {
        var line = scroll + (int) Math.floor((y * scale - top) / row);
        line = Math.max(0, Math.min(line, lines.size() - 1));
        return indexIn(lines.get(line), (float) ((x * scale - left - gutter) / cell));
    }

    /** 鼠标正下方的字符下标；没指着字时为 -1。 */
    private int under(double x, double y) {
        if (!contains(x, y)) return -1;
        var line = scroll + (int) Math.floor((y * scale - top) / row);
        if (line < 0 || line >= lines.size()) return -1;
        var wrapped = lines.get(line);
        var column = (x * scale - left - gutter) / cell - wrapped.hang();
        if (column < 0) return -1;
        var used = 0;
        for (var i = wrapped.start(); i < wrapped.end(); i += Character.charCount(text.codePointAt(i))) {
            used += cells(text.codePointAt(i));
            if (column < used) return i;
        }
        return -1;
    }

    /** 第几行第几列，从 1 起。 */
    int[] position(int index) {
        var line = 1;
        var column = 1;
        for (var i = 0; i < Math.min(index, text.length()); i += Character.charCount(text.codePointAt(i))) {
            if (text.charAt(i) == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
        }
        return new int[] {line, column};
    }

    // 鼠标

    void click(double x, double y) {
        var index = indexAt(x, y);
        var twice = index == clickedIndex && Util.getMillis() - clickedAt < 300;
        clickedIndex = index;
        clickedAt = Util.getMillis();
        selecting = true;
        wantedX = -1;
        typedAt = -1;
        if (twice) {
            anchor = wordStart(index);
            cursor = wordEnd(index);
            return;
        }
        cursor = index;
        if (!Screen.hasShiftDown()) anchor = index;
    }

    void drag(double x, double y) {
        if (!selecting) return;
        if (y * scale < top) scrollBy(-1);
        else if (y * scale > top + height) scrollBy(1);
        cursor = indexAt(x, y);
    }

    void release() {
        selecting = false;
    }

    // 改动

    private int wordStart(int index) {
        while (index > 0 && CodeText.wordPart(text.charAt(index - 1))) index--;
        return index;
    }

    private int wordEnd(int index) {
        while (index < text.length() && CodeText.wordPart(text.charAt(index))) index++;
        return index;
    }

    private int lineStart(int index) {
        return text.lastIndexOf('\n', index - 1) + 1;
    }

    private int lineEnd(int index) {
        var newline = text.indexOf('\n', index);
        return newline < 0 ? text.length() : newline;
    }

    private void remember() {
        undo.push(new State(text, cursor, anchor));
        if (undo.size() > HISTORY) undo.removeLast();
        redo.clear();
    }

    private void apply(String next, int nextCursor, int nextAnchor) {
        text = next;
        cursor = nextCursor;
        anchor = nextAnchor;
        tokens = CodeText.tokens(text);
        stops = null;
        errorStart = errorEnd = -1;
        wantedX = -1;
        version++;
        wrap();
        reveal();
    }

    /** 记一步撤销后改文字。 */
    private void change(String next, int nextCursor, int nextAnchor) {
        remember();
        apply(next, nextCursor, nextAnchor);
        typedAt = -1;
    }

    private void replace(String added) {
        var from = Math.min(cursor, anchor);
        var to = Math.max(cursor, anchor);
        var at = from + added.length();
        var following = moved(from, to, added.length() - (to - from));
        apply(text.substring(0, from) + added + text.substring(to), at, at);
        stops = following;
    }

    private void insert(String added) {
        if (!writable) return;
        remember();
        replace(added.replace("\r", ""));
        typedAt = -1;
    }

    private void delete(int from, int to) {
        if (!writable || from == to) return;
        remember();
        cursor = from;
        anchor = to;
        replace("");
        typedAt = -1;
    }

    /** index 落在字符串或注释里面。 */
    private boolean literal(int index) {
        for (var token : tokens) {
            if (token.start() >= index) return false;
            var inside = switch (token.kind()) {
                case STRING, BLOCK_COMMENT -> index < token.end() || !token.closed();
                case LINE_COMMENT -> index <= token.end();
                default -> false;
            };
            if (inside) return true;
        }
        return false;
    }

    private boolean freeAfter(int index) {
        return index >= text.length() || " ,;\n\t)]}".indexOf(text.charAt(index)) >= 0;
    }

    private int unmatched(char open, char close) {
        var total = 0;
        for (var token : tokens) {
            if (token.kind() != CodeText.Kind.OPEN && token.kind() != CodeText.Kind.CLOSE) continue;
            if (token.end() - token.start() != 1 || escaped(token.start())) continue;
            if (text.charAt(token.start()) == open) total++;
            else if (text.charAt(token.start()) == close) total--;
        }
        return total;
    }

    void type(char character) {
        if (!writable || character < ' ' || character == 127) return;
        var from = Math.min(cursor, anchor);
        var opening = "([{".indexOf(character);
        if (opening >= 0 && !literal(from) && !escaped(from)) {
            var close = ")]}".charAt(opening);
            var to = Math.max(cursor, anchor);
            if (from != to) {
                // 选中一段时打左括号是把它括起来
                change(text.substring(0, from) + character + text.substring(from, to) + close + text.substring(to),
                        cursor + 1, anchor + 1);
                return;
            }
            if (freeAfter(from)) {
                change(text.substring(0, from) + character + close + text.substring(from), from + 1, from + 1);
                return;
            }
        }
        var closing = ")]}".indexOf(character);
        if (closing >= 0 && cursor == anchor && !literal(cursor)) {
            // 后面已经是它、且括号本就配齐时只越过去
            if (cursor < text.length() && text.charAt(cursor) == character && unmatched("([{".charAt(closing), character) <= 0) {
                move(cursor + 1, false);
                return;
            }
            dedent();
        }
        var joined = cursor == typedAt && cursor == anchor && Util.getMillis() - typedWhen < 1000;
        if (!joined) remember();
        else redo.clear();
        replace(String.valueOf(character));
        typedAt = cursor;
        typedWhen = Util.getMillis();
    }

    /** 在只有缩进的行上打右括号前，退一级缩进。 */
    private void dedent() {
        var begin = lineStart(cursor);
        if (cursor - begin < TAB || !text.substring(begin, cursor).isBlank()) return;
        change(text.substring(0, cursor - TAB) + text.substring(cursor), cursor - TAB, cursor - TAB);
    }

    private void newline() {
        var from = Math.min(cursor, anchor);
        var begin = lineStart(from);
        var end = begin;
        while (end < from && (text.charAt(end) == ' ' || text.charAt(end) == '\t')) end++;
        var indent = text.substring(begin, end);
        var before = from - 1;
        while (before >= begin && text.charAt(before) == ' ') before--;
        var opening = before >= begin && !literal(from) && !escaped(before) ? "([{".indexOf(text.charAt(before)) : -1;
        if (opening < 0) {
            insert("\n" + indent);
            return;
        }
        var after = Math.max(cursor, anchor);
        while (after < text.length() && text.charAt(after) == ' ') after++;
        var inner = "\n" + indent + INDENT;
        if (after < text.length() && text.charAt(after) == ")]}".charAt(opening)) {
            change(text.substring(0, from) + inner + "\n" + indent + text.substring(after), from + inner.length(),
                    from + inner.length());
        } else {
            insert(inner);
        }
    }

    /** 选区覆盖的整行范围。 */
    private Range block() {
        var from = Math.min(cursor, anchor);
        var to = Math.max(cursor, anchor);
        if (to > from && text.charAt(to - 1) == '\n') to--;
        return new Range(lineStart(from), lineEnd(to));
    }

    /** 逐行改写选区覆盖的行，选区跟着文字走。 */
    private void rewrite(java.util.function.UnaryOperator<String> line) {
        if (!writable) return;
        var block = block();
        var old = substring(block).split("\n", -1);
        var made = new String[old.length];
        for (var i = 0; i < old.length; i++) made[i] = line.apply(old[i]);
        var joined = String.join("\n", made);
        if (joined.equals(substring(block))) return;
        var result = text.substring(0, block.start()) + joined + text.substring(block.end());
        change(result, shifted(cursor, block, old, made), shifted(anchor, block, old, made));
    }

    private static int shifted(int index, Range block, String[] old, String[] made) {
        var oldStart = block.start();
        var newStart = block.start();
        for (var i = 0; i < old.length; i++) {
            if (index <= oldStart + old[i].length()) {
                // 行首的增减让光标同样挪动
                var column = index - oldStart + made[i].length() - old[i].length();
                return newStart + Math.max(0, Math.min(column, made[i].length()));
            }
            oldStart += old[i].length() + 1;
            newStart += made[i].length() + 1;
        }
        return index + newStart - oldStart;
    }

    private static String outdented(String line) {
        if (line.startsWith("\t")) return line.substring(1);
        var spaces = 0;
        while (spaces < TAB && spaces < line.length() && line.charAt(spaces) == ' ') spaces++;
        return line.substring(spaces);
    }

    private void tab(boolean back) {
        if (jump(back)) return;
        if (back) {
            rewrite(CodeEditor::outdented);
        } else if (substring(new Range(Math.min(cursor, anchor), Math.max(cursor, anchor))).contains("\n")) {
            rewrite(line -> line.isEmpty() ? line : INDENT + line);
        } else {
            var from = Math.min(cursor, anchor);
            insert(" ".repeat(TAB - (from - lineStart(from)) % TAB));
        }
    }

    /** 选中的行整体上移或下移一行。 */
    private void shift(boolean up) {
        if (!writable) return;
        var block = block();
        if (up ? block.start() == 0 : block.end() == text.length()) return;
        var moved = substring(block);
        String result;
        int offset;
        if (up) {
            var above = lineStart(block.start() - 1);
            var other = text.substring(above, block.start() - 1);
            result = text.substring(0, above) + moved + "\n" + other + text.substring(block.end());
            offset = above - block.start();
        } else {
            var below = lineEnd(block.end() + 1);
            var other = text.substring(block.end() + 1, below);
            result = text.substring(0, block.start()) + other + "\n" + moved + text.substring(below);
            offset = other.length() + 1;
        }
        change(result, Math.min(result.length(), cursor + offset), Math.min(result.length(), anchor + offset));
    }

    private void backspace(boolean word) {
        if (cursor != anchor) {
            delete(Math.min(cursor, anchor), Math.max(cursor, anchor));
            return;
        }
        if (cursor == 0) return;
        if (!word) {
            // 空的一对括号一起删
            var opening = "([{".indexOf(text.charAt(cursor - 1));
            if (opening >= 0 && cursor < text.length() && text.charAt(cursor) == ")]}".charAt(opening)) {
                delete(cursor - 1, cursor + 1);
                return;
            }
            var begin = lineStart(cursor);
            if (cursor > begin && text.substring(begin, cursor).chars().allMatch(c -> c == ' ')) {
                delete(begin + (cursor - begin - 1) / TAB * TAB, cursor);
                return;
            }
        }
        delete(previous(cursor, word), cursor);
    }

    private void restore(Deque<State> from, Deque<State> to) {
        if (!writable || from.isEmpty()) return;
        to.push(new State(text, cursor, anchor));
        var state = from.pop();
        typedAt = -1;
        apply(state.text(), state.cursor(), state.anchor());
    }

    private void move(int index, boolean extend) {
        cursor = Math.max(0, Math.min(index, text.length()));
        if (!extend) anchor = cursor;
        typedAt = -1;
        wantedX = -1;
        reveal();
    }

    private int previous(int index, boolean word) {
        if (index <= 0) return 0;
        if (!word) return text.offsetByCodePoints(index, -1);
        while (index > 0 && !CodeText.wordPart(text.charAt(index - 1))) index--;
        return wordStart(index);
    }

    private int following(int index, boolean word) {
        if (index >= text.length()) return text.length();
        if (!word) return text.offsetByCodePoints(index, 1);
        while (index < text.length() && !CodeText.wordPart(text.charAt(index))) index++;
        return wordEnd(index);
    }

    private void vertical(int delta, boolean extend) {
        var line = lineOf(cursor);
        var column = wantedX >= 0 ? wantedX : lines.get(line).hang() + span(lines.get(line).start(), cursor);
        var target = Math.max(0, Math.min(line + delta, lines.size() - 1));
        move(indexIn(lines.get(target), column), extend);
        wantedX = column;
    }

    private String selection() {
        return text.substring(Math.min(cursor, anchor), Math.max(cursor, anchor));
    }

    /** 选中的单行文字，没选或跨行时为空串。 */
    String picked() {
        var selected = selection();
        return selected.contains("\n") ? "" : selected;
    }

    /** 返回是否处理了按键。 */
    boolean key(int key) {
        var shift = Screen.hasShiftDown();
        var control = Screen.hasControlDown();
        var keyboard = Minecraft.getInstance().keyboardHandler;
        if (Screen.isSelectAll(key)) {
            anchor = 0;
            cursor = text.length();
            return true;
        }
        if (Screen.isCopy(key)) {
            if (cursor != anchor) keyboard.setClipboard(selection());
            return true;
        }
        if (Screen.isCut(key)) {
            if (cursor != anchor) {
                keyboard.setClipboard(selection());
                delete(Math.min(cursor, anchor), Math.max(cursor, anchor));
            }
            return true;
        }
        if (Screen.isPaste(key)) {
            insert(keyboard.getClipboard());
            return true;
        }
        if (control && key == GLFW.GLFW_KEY_Z) {
            if (shift) restore(redo, undo);
            else restore(undo, redo);
            return true;
        }
        if (control && key == GLFW.GLFW_KEY_Y) {
            restore(redo, undo);
            return true;
        }
        if (Screen.hasAltDown() && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
            shift(key == GLFW.GLFW_KEY_UP);
            return true;
        }
        var line = lines.get(lineOf(cursor));
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> move(!shift && cursor != anchor ? Math.min(cursor, anchor)
                    : previous(cursor, control), shift);
            case GLFW.GLFW_KEY_RIGHT -> move(!shift && cursor != anchor ? Math.max(cursor, anchor)
                    : following(cursor, control), shift);
            case GLFW.GLFW_KEY_UP -> vertical(-1, shift);
            case GLFW.GLFW_KEY_DOWN -> vertical(1, shift);
            case GLFW.GLFW_KEY_PAGE_UP -> vertical(-visible(), shift);
            case GLFW.GLFW_KEY_PAGE_DOWN -> vertical(visible(), shift);
            case GLFW.GLFW_KEY_HOME -> {
                // 先到缩进后面，再按一次到行首
                var indented = line.start();
                while (indented < line.end() && text.charAt(indented) == ' ') indented++;
                move(control ? 0 : cursor == indented ? line.start() : indented, shift);
            }
            case GLFW.GLFW_KEY_END -> move(control ? text.length() : line.end(), shift);
            case GLFW.GLFW_KEY_BACKSPACE -> backspace(control);
            case GLFW.GLFW_KEY_DELETE -> {
                if (cursor != anchor) delete(Math.min(cursor, anchor), Math.max(cursor, anchor));
                else delete(cursor, following(cursor, control));
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> newline();
            case GLFW.GLFW_KEY_TAB -> tab(shift);
            default -> {
                return false;
            }
        }
        return true;
    }
}
