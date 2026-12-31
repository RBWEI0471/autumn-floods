package com.yhy.autumnfloods.editor.client;

import at.petrak.hexcasting.api.casting.iota.IotaType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.yhy.autumnfloods.editor.CodeForms;
import com.yhy.autumnfloods.editor.CodeMessages;
import com.yhy.autumnfloods.editor.CodeText;
import com.yhy.autumnfloods.editor.EditorNetwork;
import com.yhy.autumnfloods.editor.IotaTree;
import com.yhy.autumnfloods.patternsearch.Tooltips;
import com.yhy.autumnfloods.staff.StaffClient;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** 代码视图：编辑框、补全候选、查找替换、状态栏，以及和服务端的写回与试解析。 */
final class CodeView {
    /** 停下输入这么久后请服务端试解析。 */
    private static final long PAUSE = 600;
    private static final int ENTRY = 13;
    private static final int ENTRIES = 7;
    private static final int BAR = 17;
    private static final int SHEET_ROW = 13;

    /** 查找条上的一个单行输入框。 */
    private static final class Field {
        private final StringBuilder text = new StringBuilder();
        private int caret;
        int left;
        int width;

        void set(String value) {
            text.setLength(0);
            text.append(value);
            caret = text.length();
        }

        String value() {
            return text.toString();
        }

        void type(char character) {
            if (character < ' ' || character == 127 || text.length() >= 200) return;
            text.insert(caret++, character);
        }

        boolean key(int key) {
            if (Screen.isPaste(key)) {
                for (var c : Minecraft.getInstance().keyboardHandler.getClipboard().toCharArray()) type(c);
            } else if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (Screen.hasControlDown()) {
                    text.delete(0, caret);
                    caret = 0;
                } else if (caret > 0) text.deleteCharAt(--caret);
            } else if (key == GLFW.GLFW_KEY_DELETE) {
                if (caret < text.length()) text.deleteCharAt(caret);
            } else if (key == GLFW.GLFW_KEY_LEFT) caret = Math.max(0, caret - 1);
            else if (key == GLFW.GLFW_KEY_RIGHT) caret = Math.min(text.length(), caret + 1);
            else if (key == GLFW.GLFW_KEY_HOME) caret = 0;
            else if (key == GLFW.GLFW_KEY_END) caret = text.length();
            else return false;
            return true;
        }

        void render(GuiGraphics graphics, Font font, int top, boolean focused, Component placeholder) {
            graphics.fill(left, top, left + width, top + 13, focused ? Skin.BRASS_DARK : Skin.GUIDE);
            graphics.fill(left + 1, top + 1, left + width - 1, top + 12, 0xFFFBF3DF);
            var shown = value();
            var before = shown.substring(0, caret);
            var skip = Math.max(0, font.width(before) - (width - 8));
            graphics.enableScissor(left + 2, top + 1, left + width - 2, top + 12);
            if (shown.isEmpty()) graphics.drawString(font, placeholder, left + 4, top + 3, Skin.FAINT, false);
            else graphics.drawString(font, shown, left + 4 - skip, top + 3, Skin.INK, false);
            if (focused && Util.getMillis() / 500 % 2 == 0) {
                var x = left + 4 - skip + font.width(before);
                graphics.fill(x, top + 2, x + 1, top + 11, Skin.INSERT);
            }
            graphics.disableScissor();
        }
    }

    private record Button(String name, int left, int width) {}

    private final EditorScreen screen;
    private @Nullable CodeEditor editor;
    private @Nullable CodeMessages.Document document;
    private @Nullable CodeWords words;
    private int left;
    private int top;
    private int right;
    private int bottom;

    /** 已和物品一致的文字。 */
    private String saved = "";
    /** 正在写回的文字，非 null 时暂不接受输入。 */
    private @Nullable String saving;
    private @Nullable Runnable afterSave;
    private boolean closing;
    /** 关界面时写回失败的文字；原样再关一次就放弃改动。 */
    private @Nullable String refused;
    private @Nullable Component error;
    private @Nullable Component notice;
    private long noticeUntil;

    private int seenVersion;
    private long changedAt;
    private boolean unchecked;
    private int probe;
    private int probed = -1;

    private CodeWords.Offer offer = CodeWords.Offer.NONE;
    private int chosen;
    private int firstShown;
    /** 画出的候选框：左、上、宽。 */
    private int popupLeft;
    private int popupTop;
    private int popupWidth;
    /** 正在向服务端取值：回来时换掉这个范围，文字在这期间变过就作罢。 */
    private CodeEditor.@Nullable Range pending;
    private int pendingVersion;
    private boolean pendingFill;
    /** 正在字符串里搜哪种注册项（item、block、entity），null 为没在搜。 */
    private @Nullable String lookup;
    private int fetches;

    /** 写法速查表开着。 */
    private boolean sheet;
    private int sheetScroll;

    private boolean finding;
    /** 0 键盘归编辑框，1 查找框，2 替换框。 */
    private int focus;
    private final Field needle = new Field();
    private final Field replacement = new Field();
    private final List<Button> buttons = new ArrayList<>();
    /** 键盘动过后，鼠标再动才弹悬停框。 */
    private boolean hovering = true;

    CodeView(EditorScreen screen) {
        this.screen = screen;
    }

    private static Font font() {
        return Minecraft.getInstance().font;
    }

    boolean ready() {
        return editor != null;
    }

    String text() {
        return editor == null ? "" : editor.text();
    }

    boolean writable() {
        return document != null && document.writable();
    }

    void open(CodeMessages.Document next) {
        if (editor != null) return;
        document = next;
        words = new CodeWords(next.codes(), next.forms());
        editor = new CodeEditor(next.text(), next.writable(), next.kept().getAllKeys());
        saved = next.text();
        layout(left, top, right, bottom);
    }

    /** 编辑区与状态栏所占的范围。 */
    void layout(int newLeft, int newTop, int newRight, int newBottom) {
        left = newLeft;
        top = newTop;
        right = newRight;
        bottom = newBottom;
        dismiss();
        if (editor == null) return;
        var body = finding ? top + BAR : top;
        editor.layout(left, body, right - left, bottom - 13 - body);
    }

    private boolean dirty() {
        return editor != null && !editor.text().equals(saved);
    }

    void show(Component text) {
        notice = text;
        noticeUntil = Util.getMillis() + 4000;
    }

    // 写回

    /** 离开当前文字前先写回；写不回就留在原地，action 不执行。 */
    void afterWriting(Runnable action, boolean closingScreen) {
        if (saving != null) return;
        if (!dirty()) {
            action.run();
            return;
        }
        dismiss();
        saving = editor.text();
        afterSave = action;
        closing = closingScreen;
        if (!EditorNetwork.sendCode(document.id(), false, saving, ++probe)) {
            saving = null;
            error = Component.translatable("autumnfloods.editor.message.too_large");
            if (closingScreen) {
                refused = editor.text();
                error = Component.empty().append(error).append("，")
                        .append(Component.translatable("autumnfloods.editor.code.discard"));
            }
        }
    }

    void accept(CodeMessages.Result result) {
        if (document == null || result.id() != document.id()) return;
        if (result.check()) {
            // 文字在回应到达前又改过的话，这份结论已经过时
            if (result.sequence() == probe && editor.version() == probed && saving == null) report(result, false);
            return;
        }
        if (saving == null) return;
        var sent = saving;
        saving = null;
        var action = afterSave;
        afterSave = null;
        if (result.notice() != null) show(result.notice());
        if (result.error() == null) {
            saved = sent;
            refused = null;
            report(result, false);
            if (action != null) action.run();
            return;
        }
        report(result, true);
        if (closing) {
            refused = sent;
            // 这时再按一次 Esc 才是放弃，别的保存失败再按 Esc 会先重试
            error = Component.empty().append(error).append("，").append(Component.translatable("autumnfloods.editor.code.discard"));
        }
    }

    private void report(CodeMessages.Result result, boolean jump) {
        if (result.error() == null) {
            error = null;
            editor.mark(-1, -1, false);
        } else if (result.start() >= 0) {
            editor.mark(result.start(), result.end(), jump);
            var at = editor.position(result.start());
            error = Component.translatable("autumnfloods.editor.code.at", at[0], at[1], result.error());
        } else {
            error = result.error();
        }
    }

    void leave(Runnable close) {
        if (saving != null) return;
        // 上次关不掉、文字也没再改过：这次放弃改动
        if (!dirty() || editor.text().equals(refused)) close.run();
        else afterWriting(close, true);
    }

    /** 文字改过后清掉旧结论；停下一会儿就请服务端试解析。 */
    private void watch() {
        if (editor.version() != seenVersion) {
            seenVersion = editor.version();
            changedAt = Util.getMillis();
            unchecked = true;
            error = null;
            editor.mark(-1, -1, false);
        }
        if (!unchecked || saving != null || !writable() || Util.getMillis() - changedAt < PAUSE) return;
        unchecked = false;
        if (!dirty()) return;
        probed = editor.version();
        EditorNetwork.sendCode(document.id(), true, editor.text(), ++probe);
    }

    // 补全

    private List<CodeWords.Candidate> candidates() {
        return offer.candidates();
    }

    /** 关掉候选，也结束字符串里的注册项搜索。 */
    private void dismiss() {
        offer = CodeWords.Offer.NONE;
        lookup = null;
    }

    /** 候选作用的那段文字：搜注册项时是引号里的内容，否则是正在打的词。 */
    private CodeEditor.@Nullable Range target() {
        if (!editor.writable()) return null;
        return lookup != null ? editor.stringContent() : editor.typingWord();
    }

    private void suggest() {
        var range = target();
        if (range == null) lookup = null;
        offer = range == null ? CodeWords.Offer.NONE : lookup != null
                ? words.search(lookup, editor.substring(range)) : words.offer(editor.substring(range));
        chosen = 0;
        firstShown = 0;
    }

    private void choose(int index) {
        chosen = Math.floorMod(index, candidates().size());
        if (chosen < firstShown) firstShown = chosen;
        if (chosen >= firstShown + ENTRIES) firstShown = chosen - ENTRIES + 1;
    }

    private void accept(int index) {
        var range = target();
        var candidate = candidates().get(index);
        var inString = lookup != null;
        dismiss();
        if (range == null) return;
        switch (candidate.pick()) {
            case TEXT -> {
                if (inString) editor.fill(range, candidate.insert());
                else editor.complete(range, candidate.insert());
            }
            case TEMPLATE -> editor.template(range, candidate.insert());
            case VALUE -> {
                pending = range;
                pendingFill = inString;
                pendingVersion = editor.version();
                EditorNetwork.fetch(candidate.source(), ++fetches);
            }
            default -> {
            }
        }
    }

    void accept(CodeMessages.Value value) {
        var range = pending;
        if (editor == null || range == null || value.sequence() != fetches) return;
        pending = null;
        if (value.error() != null) show(value.error());
        else if (editor.version() == pendingVersion && saving == null) {
            if (pendingFill) editor.fill(range, value.text());
            else editor.complete(range, value.text());
        }
    }

    /** 候选框开着时它先处理按键；返回是否用掉了。 */
    private boolean popupKey(int key) {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            dismiss();
            return true;
        }
        if (candidates().isEmpty()) return false;
        switch (key) {
            case GLFW.GLFW_KEY_UP -> choose(chosen - 1);
            case GLFW.GLFW_KEY_DOWN -> choose(chosen + 1);
            case GLFW.GLFW_KEY_TAB -> accept(chosen);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                var range = target();
                // 词已经打全时回车照常换行
                if (range != null && editor.substring(range).equals(candidates().get(chosen).insert())) {
                    dismiss();
                    return false;
                }
                accept(chosen);
            }
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_HOME, GLFW.GLFW_KEY_END,
                    GLFW.GLFW_KEY_PAGE_UP, GLFW.GLFW_KEY_PAGE_DOWN -> {
                dismiss();
                return false;
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private int hintHeight() {
        return offer.hint() == null ? 0 : Wrap.split(font(), offer.hint(), Math.max(40, popupWidth - 10)).size() * 10 + 2;
    }

    private int shownEntries() {
        return Math.max(0, Math.min(ENTRIES, candidates().size() - firstShown));
    }

    private boolean onPopup(double x, double y) {
        return !offer.empty() && x >= popupLeft && x < popupLeft + popupWidth && y >= popupTop
                && y < popupTop + hintHeight() + shownEntries() * ENTRY + 4;
    }

    private int popupRow(double x, double y) {
        if (!onPopup(x, y) || y < popupTop + 2 + hintHeight()) return -1;
        var row = (int) ((y - popupTop - 2 - hintHeight()) / ENTRY);
        return row < shownEntries() ? firstShown + row : -1;
    }

    // 写法速查表

    void toggleSheet() {
        if (editor == null || !editor.writable() || saving != null) return;
        sheet = !sheet;
        sheetScroll = 0;
        dismiss();
    }

    private List<FormattedCharSequence> sheetNote() {
        return Wrap.split(font(), Component.translatable("autumnfloods.editor.sheet.note"), right - left - 24);
    }

    private int sheetTop() {
        return top + 8 + sheetNote().size() * 10;
    }

    private int sheetRows() {
        return Math.max(1, (bottom - 18 - sheetTop()) / SHEET_ROW);
    }

    private void scrollSheet(int delta) {
        sheetScroll = Math.max(0, Math.min(sheetScroll + delta, words.sheet().size() - sheetRows()));
    }

    private int sheetRow(double x, double y) {
        if (x < left || x >= right || y < sheetTop()) return -1;
        var row = (int) ((y - sheetTop()) / SHEET_ROW);
        var index = sheetScroll + row;
        return row < sheetRows() && index < words.sheet().size() ? index : -1;
    }

    private void clickSheet(double x, double y) {
        if (x >= right - 16 && y < top + 16) {
            sheet = false;
            return;
        }
        var index = sheetRow(x, y);
        if (index < 0) return;
        var candidate = CodeWords.candidate(words.sheet().get(index));
        sheet = false;
        focus = 0;
        var form = words.sheet().get(index);
        editor.place(candidate.insert(), candidate.pick() != CodeWords.Pick.TEXT);
        if (form.registry() != null) {
            lookup = form.registry();
            suggest();
        }
    }

    /** 子选项在名称列里缩进。 */
    private static int indent(CodeForms.Form form) {
        return form.registry() != null ? 8 : 0;
    }

    private static Component explain(CodeForms.Form form) {
        return Component.translatable("autumnfloods.editor.form." + form.key() + ".desc");
    }

    private void drawSheet(GuiGraphics graphics, int x, int y) {
        var font = font();
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        Skin.floating(graphics, left, top, right - left, bottom - 15 - top);
        var line = top + 6;
        for (var part : sheetNote()) {
            graphics.drawString(font, part, left + 7, line, Skin.DIM, false);
            line += 10;
        }
        graphics.drawString(font, "×", right - 12, top + 6, Skin.INK, false);
        var forms = words.sheet();
        var names = 0;
        var examples = 0;
        for (var form : forms) {
            names = Math.max(names, font.width(CodeWords.name(form)) + indent(form));
            examples = Math.max(examples, font.width(form.shown()));
        }
        var shapeLeft = left + 7 + Math.min(names, 80) + 8;
        var restLeft = shapeLeft + Math.min(examples, 130) + 8;
        var hovered = sheetRow(x, y);
        for (var index = sheetScroll; index < Math.min(forms.size(), sheetScroll + sheetRows()); index++) {
            var form = forms.get(index);
            var at = sheetTop() + (index - sheetScroll) * SHEET_ROW;
            if (index == hovered) graphics.fill(left + 3, at, right - 6, at + SHEET_ROW, Skin.SELECT);
            line(graphics, CodeWords.name(form), left + 7 + indent(form), at + 3,
                    shapeLeft - left - 15 - indent(form), Skin.INK);
            line(graphics, Component.literal(form.shown()), shapeLeft, at + 3, restLeft - shapeLeft - 8,
                    Skin.BRACKET);
            line(graphics, explain(form), restLeft, at + 3, right - 9 - restLeft, Skin.DIM);
        }
        if (forms.size() > sheetRows()) {
            var tall = sheetRows() * SHEET_ROW;
            var thumb = Math.max(8, tall * sheetRows() / forms.size());
            var offset = (tall - thumb) * sheetScroll / (forms.size() - sheetRows());
            graphics.fill(right - 5, sheetTop() + offset, right - 3, sheetTop() + offset + thumb, Skin.BRASS_DARK);
        }
        graphics.pose().popPose();
    }

    // 输入

    void key(int key, Runnable close) {
        hovering = false;
        if (editor == null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) close.run();
            return;
        }
        if (saving != null) return;
        var control = Screen.hasControlDown();
        if (sheet) {
            if (key == GLFW.GLFW_KEY_ESCAPE) sheet = false;
            else if (key == GLFW.GLFW_KEY_UP) scrollSheet(-1);
            else if (key == GLFW.GLFW_KEY_DOWN) scrollSheet(1);
            return;
        }
        if (!offer.empty() && popupKey(key)) return;
        if (control && key == GLFW.GLFW_KEY_N) {
            manual();
        } else if (control && key == GLFW.GLFW_KEY_S) {
            afterWriting(() -> {}, false);
        } else if (control && key == GLFW.GLFW_KEY_F) {
            openFind();
        } else if (key == GLFW.GLFW_KEY_F3) {
            editor.find(needle.value(), !Screen.hasShiftDown());
        } else if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (finding) closeFind();
            else leave(close);
        } else if (focus > 0) {
            findKey(key);
        } else if (editor.key(key)) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !offer.empty() || lookup != null && key != GLFW.GLFW_KEY_ENTER)
                suggest();
            else dismiss();
        }
    }

    void type(char character) {
        hovering = false;
        if (editor == null || saving != null || sheet) return;
        if (focus == 1) {
            needle.type(character);
            editor.seek(needle.value());
        } else if (focus == 2) {
            replacement.type(character);
        } else {
            editor.type(character);
            if (lookup != null || CodeText.wordPart(character)) suggest();
            else dismiss();
        }
    }

    boolean click(double x, double y) {
        if (editor == null || saving != null) return false;
        if (sheet) {
            // 表外的点击留给标题栏和竖栏
            if (x < left || x >= right || y < top || y >= bottom - 15) return false;
            clickSheet(x, y);
            return true;
        }
        if (onPopup(x, y)) {
            var picked = popupRow(x, y);
            if (picked >= 0) accept(picked);
            return true;
        }
        dismiss();
        if (finding && y >= top && y < top + BAR) {
            clickBar(x);
            return true;
        }
        if (!editor.contains(x, y)) return false;
        focus = 0;
        editor.click(x, y);
        return true;
    }

    void drag(double x, double y) {
        if (editor != null) editor.drag(x, y);
    }

    void release() {
        if (editor != null) editor.release();
    }

    void moved() {
        hovering = true;
    }

    void scroll(double x, double y, int step) {
        if (editor == null) return;
        if (sheet) {
            scrollSheet(-step);
            return;
        }
        if (onPopup(x, y) && !candidates().isEmpty()) {
            choose(Math.max(0, Math.min(chosen - step, candidates().size() - 1)));
            return;
        }
        dismiss();
        editor.scrollBy(-step * 3);
    }

    void format() {
        if (editor == null || saving != null) return;
        sheet = false;
        dismiss();
        editor.format();
    }

    // 查找替换

    private void openFind() {
        var selected = editor.picked();
        if (!selected.isEmpty()) needle.set(selected);
        var was = finding;
        finding = true;
        focus = 1;
        if (!was) layout(left, top, right, bottom);
        editor.seek(needle.value());
    }

    private void closeFind() {
        finding = false;
        focus = 0;
        editor.seek("");
        layout(left, top, right, bottom);
    }

    private void findKey(int key) {
        if (key == GLFW.GLFW_KEY_TAB) {
            focus = 3 - focus;
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (focus == 1) editor.find(needle.value(), !Screen.hasShiftDown());
            else editor.replaceFound(needle.value(), replacement.value());
        } else if (Screen.hasControlDown() && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y)) {
            editor.key(key);
        } else if ((focus == 1 ? needle : replacement).key(key) && focus == 1) {
            editor.seek(needle.value());
        }
    }

    /** 排查找条：两个输入框和几个按钮，窄屏时输入框收窄。 */
    private void arrangeBar() {
        var font = font();
        buttons.clear();
        var x = right;
        var names = editor.writable() ? new String[] {"close", "all", "replace", "next", "previous"}
                : new String[] {"close", "next", "previous"};
        for (var name : names) {
            var wide = name.equals("close") ? 13 : font.width(label(name)) + 8;
            x -= wide;
            buttons.add(new Button(name, x, wide));
            x -= 2;
        }
        var counted = 44;
        var room = Math.max(60, x - left - counted - 4);
        needle.left = left;
        needle.width = editor.writable() ? room / 2 : room;
        replacement.left = left + needle.width + 3;
        replacement.width = editor.writable() ? room - needle.width - 3 : 0;
    }

    private static Component label(String name) {
        return name.equals("close") ? Component.literal("×") : Component.translatable("autumnfloods.editor.find." + name);
    }

    private void clickBar(double x) {
        arrangeBar();
        if (x >= needle.left && x < needle.left + needle.width) focus = 1;
        else if (x >= replacement.left && x < replacement.left + replacement.width) focus = 2;
        else for (var button : buttons) {
            if (x < button.left() || x >= button.left() + button.width()) continue;
            switch (button.name()) {
                case "close" -> closeFind();
                case "all" -> editor.replaceAll(needle.value(), replacement.value());
                case "replace" -> editor.replaceFound(needle.value(), replacement.value());
                default -> editor.find(needle.value(), button.name().equals("next"));
            }
            return;
        }
    }

    private void bar(GuiGraphics graphics, int x, int y) {
        var font = font();
        arrangeBar();
        needle.render(graphics, font, top + 1, focus == 1, Component.translatable("autumnfloods.editor.find.what"));
        if (editor.writable())
            replacement.render(graphics, font, top + 1, focus == 2,
                    Component.translatable("autumnfloods.editor.find.with"));
        for (var button : buttons) {
            var hovered = x >= button.left() && x < button.left() + button.width() && y >= top && y < top + 14;
            Skin.draw(graphics, hovered ? Skin.Piece.BUTTON_HOVER : Skin.Piece.BUTTON, button.left(), top,
                    button.width(), 15);
            var text = label(button.name());
            graphics.drawString(font, text, button.left() + (button.width() - font.width(text) + 1) / 2, top + 4,
                    Skin.BUTTON_INK, false);
        }
        var after = editor.writable() ? replacement.left + replacement.width : needle.left + needle.width;
        graphics.drawString(font, Component.translatable("autumnfloods.editor.find.count",
                editor.count(needle.value())), after + 4, top + 4, Skin.DIM, false);
    }

    // 手册

    private CodeWords.@Nullable Meaning meaning(@Nullable String word) {
        return word == null || words == null ? null : words.meaning(word);
    }

    /** Ctrl+N：翻开鼠标所指（没指着词时是光标处）图案的手册页，关掉回到这里，文字原样还在。 */
    private void manual() {
        var range = editor.wordUnder(screen.mouseX(), screen.mouseY());
        var meaning = meaning(range != null ? editor.substring(range) : editor.wordAtCursor());
        if (meaning == null || meaning.info() == null || meaning.info().pages().isEmpty()) {
            show(Component.translatable("autumnfloods.editor.code.no_manual"));
            return;
        }
        editor.release();
        StaffClient.openManual(screen, meaning.info().pages().get(0));
    }

    // 绘制

    void render(GuiGraphics graphics, int x, int y) {
        if (editor == null) return;
        watch();
        if (finding) bar(graphics, x, y);
        editor.render(graphics);
        status(graphics);
    }

    private @Nullable Component shownError() {
        if (error != null) return error;
        return notice != null && Util.getMillis() < noticeUntil ? notice : null;
    }

    private void status(GuiGraphics graphics) {
        var font = font();
        var y = bottom - 9;
        graphics.fill(left, y - 3, right, y - 2, Skin.GUIDE);
        var at = editor.position(editor.cursor());
        var place = Component.translatable("autumnfloods.editor.status.at", at[0], at[1]);
        graphics.drawString(font, place, left, y, Skin.DIM, false);
        var x = left + Math.max(62, font.width(place) + 10);
        var state = !writable() ? "readonly" : saving != null ? "saving" : dirty() ? "unsaved" : "saved";
        var told = Component.translatable("autumnfloods.editor.status." + state);
        graphics.drawString(font, told, x, y, state.equals("unsaved") ? Skin.INSERT : Skin.DIM, false);
        x += font.width(told) + 10;
        var problem = shownError();
        if (problem != null) {
            line(graphics, problem, x, y, right - x, Skin.ERROR);
            return;
        }
        var end = right;
        var word = editor.wordAtCursor();
        var meaning = meaning(word);
        Component name = null;
        if (word != null && document.kept().contains(word)) name = IotaType.getDisplay(document.kept().getCompound(word));
        else if (meaning != null && meaning.info() != null) name = meaning.info().name();
        if (name != null) line(graphics, name, x, y, end - x, Skin.INK);
    }

    private void line(GuiGraphics graphics, FormattedText text, int x, int y, int space, int color) {
        var font = font();
        graphics.drawString(font, Language.getInstance().getVisualOrder(font.substrByWidth(text, Math.max(0, space))), x,
                y, color, false);
    }

    /** 速查表、候选框和悬停框，画在其他内容之上。须在书页提示框样式下调用。 */
    void overlays(GuiGraphics graphics, int x, int y) {
        if (editor == null) return;
        var font = font();
        if (sheet) {
            drawSheet(graphics, x, y);
            var row = sheetRow(x, y);
            if (row >= 0 && hovering)
                Tooltips.box(graphics, Wrap.split(font, explain(words.sheet().get(row)), 220), x + 10, y + 12);
            return;
        }
        if (!offer.empty()) popup(graphics);
        if (!hovering || onPopup(x, y)) return;
        var problem = shownError();
        if (problem != null && (editor.onError(x, y) || y >= bottom - 12 && y < bottom && x >= left && x < right)) {
            Tooltips.box(graphics, Wrap.split(font, problem, 220), x + 10, y - 24);
            return;
        }
        var token = editor.keptAt(x, y);
        if (token != null) {
            var lines = new ArrayList<>(font.split(IotaType.getDisplay(document.kept().getCompound(token)), 200));
            lines.addAll(font.split(Component.translatable("autumnfloods.editor.code.kept"), 200));
            Tooltips.box(graphics, lines, x + 10, y + 8);
            return;
        }
        if (!offer.empty()) return;
        var range = editor.wordUnder(x, y);
        var meaning = range == null ? null : meaning(editor.substring(range));
        if (meaning != null)
            RowTooltips.render(graphics, x + 12, y + 30, x, y, IotaTree.patternIota(meaning.pattern()),
                    new CompoundTag(), screen.width, screen.height);
    }

    private void popup(GuiGraphics graphics) {
        var range = target();
        var place = range == null ? null : editor.caret(range.start());
        if (place == null) {
            dismiss();
            return;
        }
        var font = font();
        var shown = candidates().subList(firstShown, firstShown + shownEntries());
        var codes = 0;
        var names = 0;
        for (var candidate : shown) {
            codes = Math.max(codes, font.width(candidate.shown()));
            names = Math.max(names, font.width(candidate.name()));
        }
        codes = Math.min(codes, 150);
        var wide = shown.isEmpty() ? 0 : 20 + codes + 10 + Math.min(names, 130) + 6;
        if (offer.hint() != null) wide = Math.max(wide, Math.min(240, font.width(offer.hint()) + 12));
        popupWidth = Math.min(screen.width - 8, wide);
        var hint = hintHeight();
        var height = hint + shown.size() * ENTRY + 4;
        popupLeft = Math.max(4, Math.min(place[0] - 4, screen.width - 4 - popupWidth));
        popupTop = place[2] + 2 + height <= screen.height - 4 ? place[2] + 2 : Math.max(4, place[1] - 2 - height);
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 450);
        Skin.floating(graphics, popupLeft, popupTop, popupWidth, height);
        if (offer.hint() != null) {
            var y = popupTop + 3;
            for (var part : Wrap.split(font, offer.hint(), Math.max(40, popupWidth - 10))) {
                graphics.drawString(font, part, popupLeft + 5, y, Skin.DIM, false);
                y += 10;
            }
        }
        var first = popupTop + 2 + hint;
        for (var row = 0; row < shown.size(); row++) {
            var candidate = shown.get(row);
            var y = first + row * ENTRY;
            if (firstShown + row == chosen)
                graphics.fill(popupLeft + 2, y, popupLeft + popupWidth - 2, y + ENTRY, Skin.SELECT);
            line(graphics, Component.literal(candidate.shown()), popupLeft + 20, y + 3, codes, Skin.INK);
            line(graphics, candidate.name(), popupLeft + 30 + codes, y + 3, popupWidth - codes - 34, Skin.DIM);
            if (candidate.icon().isEmpty()) continue;
            graphics.pose().pushPose();
            graphics.pose().translate(popupLeft + 5, y + 1, 0);
            graphics.pose().scale(0.7F, 0.7F, 0.7F);
            graphics.renderItem(candidate.icon(), 0, 0);
            graphics.pose().popPose();
        }
        graphics.flush();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        for (var row = 0; row < shown.size(); row++) {
            var info = shown.get(row).info();
            if (info != null)
                RowTooltips.thumbnail(graphics.pose().last().pose(), info.pattern(info.startDir()), popupLeft + 5,
                        first + 1 + row * ENTRY, 11);
        }
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        if (candidates().size() > ENTRIES) {
            var tall = shown.size() * ENTRY;
            var thumb = Math.max(6, tall * ENTRIES / candidates().size());
            var offset = (tall - thumb) * firstShown / (candidates().size() - ENTRIES);
            graphics.fill(popupLeft + popupWidth - 3, first + offset, popupLeft + popupWidth - 2,
                    first + offset + thumb, Skin.BRASS_DARK);
        }
        graphics.pose().popPose();
    }
}
