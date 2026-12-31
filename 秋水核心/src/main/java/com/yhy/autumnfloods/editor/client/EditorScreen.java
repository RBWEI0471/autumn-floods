package com.yhy.autumnfloods.editor.client;

import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.client.gui.GuiSpellcasting;
import at.petrak.hexcasting.client.render.RenderLib;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.yhy.autumnfloods.editor.CodeMessages;
import com.yhy.autumnfloods.editor.EditorNetwork;
import com.yhy.autumnfloods.editor.EditorView;
import com.yhy.autumnfloods.editor.Edits;
import com.yhy.autumnfloods.editor.IotaTree;
import com.yhy.autumnfloods.patternsearch.GridSearch;
import com.yhy.autumnfloods.patternsearch.Manuals;
import com.yhy.autumnfloods.patternsearch.PatternCatalog;
import com.yhy.autumnfloods.patternsearch.Tooltips;
import com.yhy.autumnfloods.staff.StaffAccess;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.locale.Language;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import vazkii.patchouli.api.PatchouliAPI;
import vazkii.patchouli.client.book.gui.GuiBook;
import vazkii.patchouli.common.book.BookRegistry;

/**
 * 整屏代码编辑器：最左是物品竖栏，中间主核心内容，右页在法杖网格和副核心内容间切换。
 * 编辑先在本地显示，再以服务端发回的内容为准。
 */
final class EditorScreen extends Screen {
    private static final int MARGIN = 4;
    private static final int RAIL = 28;
    private static final int SLOT = 22;
    private static final int SLIDER = 24;
    private static final String[] ARROW = {"..x......", ".xx......", "xxxxxxx..", ".xx....x.", "..x.....x",
            "........x", ".......x."};
    private static final String[] KNOB = {"...o...", "..oHo..", ".oHllo.", "oHllldo", "olllddo", ".olddo.",
            "..odo..", "...o..."};
    private static final int PAGER = 9;
    /** 右页标题行末尾的“?”按钮。 */
    private static final int HELP = 14;
    /** 左页最窄宽度：放得下“咒术笔记”、翻页钮和刻尺。 */
    private static final int NARROWEST = 136;

    /** 右页正文区的内容：网格（或副核心列表）、用法说明、内嵌手册。 */
    private enum Panel { GRID, HELP, BOOK }

    /** 在列表上按下左键后的动作，拖开几个像素才算拖动。 */
    private static final class Press {
        final ListView list;
        final int row;
        final int gap;
        final double x;
        final double y;
        /** 按在缩略图或名字上，拖动是搬动；否则是框选。 */
        final boolean item;
        boolean dragging;
        Edits.@Nullable Span moving;

        Press(ListView list, int row, int gap, double x, double y, boolean item) {
            this.list = list;
            this.row = row;
            this.gap = gap;
            this.x = x;
            this.y = y;
            this.item = item;
        }
    }

    private final GuiSpellcasting grid;
    private final StaffAccess gridAccess;
    private final GridSearch search;
    private final ListView[] lists = {new ListView(Edits.MAIN), new ListView(Edits.SECONDARY)};
    private EditorView view;
    private ListTag clipboard;
    /** 键盘操作作用的一侧：最后点过的列表。 */
    private int focused = Edits.MAIN;
    /** 右页显示副核心内容而不是网格。 */
    private boolean secondaryPage;
    private int sequence;
    private boolean drawing;
    private float zoom = 1;
    private boolean sliding;
    private @Nullable Press press;
    private long scrolled;
    private int mouseX;
    private int mouseY;
    private boolean shown;
    private @Nullable Component message;
    private long messageUntil;

    private final boolean hexParse = ModList.get().isLoaded("hexparse");
    /** 玩家选的右页内容。null 时看主核心，没选主核心就显示说明。 */
    private @Nullable Panel chosen;
    private final ManualPanel manual = new ManualPanel();
    private final CollectedBar collected = new CollectedBar();
    private int guideScroll;
    /** 代码视图开着时非 null。 */
    private @Nullable CodeView code;

    EditorScreen(EditorView view) {
        super(Component.translatable("autumnfloods.editor.title"));
        grid = new GuiSpellcasting(InteractionHand.MAIN_HAND, new ArrayList<>(), List.of(), null, 0);
        gridAccess = (StaffAccess) (Object) grid;
        gridAccess.autumnfloods$embed(this::drawn, Skin.PATTERN, Skin.GRID_DOT);
        search = new GridSearch(grid, (info, spot) -> drawn(info.pattern(info.startDir())));
        this.view = view;
        clipboard = view.clipboard();
        for (var list : lists) {
            list.content(view.target(list.side).content());
            list.reset();
        }
    }

    @Override
    protected void init() {
        grid.init(minecraft, width, height);
        zoom = Zoom.current();
        layoutLists();
        layoutCode();
        manual.layout(pageBox());
        // 从手册返回时保留滚动位置
        if (!shown)
            for (var list : lists) list.reveal();
        shown = true;
    }

    @Override
    public void tick() {
        if (code == null && panel() == Panel.BOOK) manual.tick();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // 版面

    private int listLeft() {
        return MARGIN + RAIL + MARGIN;
    }

    /** 左页宽度，任何缩放档都不变；右页优先让内嵌手册按原尺寸放下。 */
    private int listRight() {
        var usual = Math.max(150, Math.min(230, (int) ((width - RAIL - 3 * MARGIN) * 0.38)));
        // 右页正文区比整屏少掉左页和四道边距
        var roomForBook = width - listLeft() - 2 * MARGIN - 12 - ManualPanel.WIDE;
        return listLeft() + Math.max(NARROWEST, Math.min(usual, roomForBook));
    }

    private int gridLeft() {
        return listRight() + MARGIN;
    }

    private Panel panel() {
        return chosen != null ? chosen : view.main().slot() < 0 ? Panel.HELP : Panel.GRID;
    }

    private boolean inPanel(double x, double y) {
        var box = panel() == Panel.BOOK ? pageBox() : guideBox();
        return panel() != Panel.GRID && inside(x, y, box[0], box[1], box[2] - box[0], box[3] - box[1]);
    }

    private boolean inBook(double x, double y) {
        return panel() == Panel.BOOK && inPanel(x, y);
    }

    boolean hostsBook() {
        return code == null;
    }

    void showBook(GuiBook gui, boolean push) {
        closeSearch();
        press = null;
        focused = Edits.MAIN;
        chosen = Panel.BOOK;
        manual.show(gui, push);
    }

    private void layoutLists() {
        var bar = height - MARGIN - 6 - CollectedBar.HEIGHT;
        collected.layout(listLeft() + 8, listRight() - 8, bar);
        lists[Edits.MAIN].layout(listLeft() + 4, listRight() - 4, MARGIN + 45, bar - 4, zoom);
        lists[Edits.SECONDARY].layout(gridLeft() + 4, width - MARGIN - 4, MARGIN + 29, height - MARGIN - 10, zoom);
    }

    /** 当前画在屏上的列表。 */
    private List<ListView> visibleLists() {
        return secondaryPage && panel() == Panel.GRID ? List.of(lists[Edits.MAIN], lists[Edits.SECONDARY])
                : List.of(lists[Edits.MAIN]);
    }

    int mouseX() {
        return mouseX;
    }

    int mouseY() {
        return mouseY;
    }

    private @Nullable ListView listAt(double x, double y) {
        for (var list : visibleLists())
            if (list.contains(x, y)) return list;
        return null;
    }

    private boolean inGrid(double x, double y) {
        return !secondaryPage && panel() == Panel.GRID && x >= gridLeft() + 6 && x < width - MARGIN - 6 && y >= MARGIN + 26
                && y < height - MARGIN - 6;
    }

    private double gridX(double x) {
        return Math.max(gridLeft() + 6, Math.min(x, width - MARGIN - 7));
    }

    private double gridY(double y) {
        return Math.max(MARGIN + 26, Math.min(y, height - MARGIN - 7));
    }

    private static boolean inside(double x, double y, int left, int top, int width, int height) {
        return x >= left && x < left + width && y >= top && y < top + height;
    }

    /** forward 为 false 是撤销按钮，为 true 是重做按钮。 */
    private int historyLeft(boolean forward) {
        return helpLeft() - (forward ? 19 : 37);
    }

    private boolean onHistory(double x, double y, boolean forward) {
        return inside(x, y, historyLeft(forward), MARGIN + 5, 16, 15);
    }

    private int sliderLeft() {
        return code != null ? formsLeft() - 7 - SLIDER : listRight() - 7 - SLIDER;
    }

    private boolean onSlider(double x, double y) {
        return inside(x, y, sliderLeft() - 3, MARGIN + 5, SLIDER + 6, 15);
    }

    /** 法术书的翻页钮；label 放不下时为 null。 */
    private record Pager(int previous, int next, @Nullable Component label, int labelLeft) {
        int left() {
            return previous;
        }
    }

    /** 标题栏里这一侧的翻页钮，不是法术书时为 null。 */
    private @Nullable Pager pager(int side) {
        var target = view.target(side);
        if (target.slot() < 0 || target.pages() < 0) return null;
        var right = side != Edits.MAIN ? historyLeft(false) - 2 : sliderLeft() - 6;
        var nameLeft = side == Edits.MAIN ? listLeft() + 8 : gridLeft() + 111;
        Component label = Component.literal(target.pages() == 0 ? "0/0" : target.page() + "/" + target.pages());
        var wide = 2 * PAGER + font.width(label) + 4;
        // 页码放下后核心名至少还能露出几个字母
        if (right - wide - nameLeft < 18) {
            label = null;
            wide = 2 * PAGER + 1;
        }
        var previous = right - wide;
        return new Pager(previous, right - PAGER, label, previous + PAGER + 2);
    }

    private boolean canTurn(int side, boolean forward) {
        var target = view.target(side);
        // 空书翻不了页，页码在 1 到 64 之间，与手持时一致
        return target.pages() > 0 && (forward ? target.page() < 64 : target.page() > 1);
    }

    private boolean clickPager(double x, double y) {
        for (var side : code != null ? new int[] {Edits.MAIN} : new int[] {Edits.MAIN, Edits.SECONDARY}) {
            var pager = pager(side);
            if (pager == null) continue;
            for (var forward : new boolean[] {false, true}) {
                if (!inside(x, y, forward ? pager.next() : pager.previous(), MARGIN + 6, PAGER, 13)) continue;
                closeSearch();
                if (!canTurn(side, forward)) return true;
                if (code == null) EditorNetwork.turn(side, forward, ++sequence);
                else code.afterWriting(() -> {
                    EditorNetwork.turn(side, forward, ++sequence);
                    openCode();
                }, false);
                return true;
            }
        }
        return false;
    }

    private void drawPager(GuiGraphics graphics, int side, int mouseX, int mouseY) {
        var pager = pager(side);
        if (pager == null) return;
        for (var forward : new boolean[] {false, true}) {
            var left = forward ? pager.next() : pager.previous();
            var active = canTurn(side, forward);
            var piece = !active ? Skin.Piece.BUTTON_OFF
                    : inside(mouseX, mouseY, left, MARGIN + 6, PAGER, 13) ? Skin.Piece.BUTTON_HOVER : Skin.Piece.BUTTON;
            Skin.draw(graphics, piece, left, MARGIN + 6, PAGER, 13);
            for (var step = 0; step < 3; step++) {
                var column = forward ? left + 3 + step : left + 5 - step;
                graphics.fill(column, MARGIN + 10 + step, column + 1, MARGIN + 15 - step,
                        active ? Skin.BUTTON_INK : Skin.OFF);
            }
        }
        if (pager.label() != null)
            graphics.drawString(font, pager.label(), pager.labelLeft(), MARGIN + 9, Skin.TITLE, false);
    }

    private void slide(double x) {
        if (!Zoom.choose((int) Math.round((x - sliderLeft() - 3) / (SLIDER - 6) * Zoom.STEPS))) return;
        zoom = Zoom.current();
        layoutLists();
        layoutCode();
        for (var list : lists) list.reveal();
    }

    // 内容

    void accept(EditorView next) {
        if (!next.message().isEmpty()) {
            message = Component.translatable(next.message());
            messageUntil = Util.getMillis() + 4000;
        }
        // 还有后续操作在路上时，本地内容比这份新
        if (next.revision() == view.revision() && next.sequence() < sequence) return;
        var before = view;
        view = next;
        clipboard = next.clipboard();
        for (var list : lists) {
            var now = next.target(list.side);
            var earlier = before.target(list.side);
            var switched = now.slot() != earlier.slot();
            list.content(now.content());
            if (!switched && now.page() == earlier.page()) continue;
            list.reset();
            list.reveal();
            press = null;
            if (switched && list.side == Edits.SECONDARY) secondaryPage = now.slot() >= 0;
        }
        if (!secondaryPage) focused = Edits.MAIN;
    }

    private boolean editable(int side) {
        var target = view.target(side);
        return target.slot() >= 0 && target.writable();
    }

    /** 先按同一套规则改本地内容，再把操作交给服务端。 */
    private boolean perform(Edits.Op op) {
        Edits.State next;
        try {
            next = Edits.apply(new Edits.State(lists[Edits.MAIN].content(), lists[Edits.SECONDARY].content(),
                    clipboard), op);
        } catch (IllegalArgumentException exception) {
            return false;
        }
        clipboard = next.clipboard();
        for (var list : lists) list.content(next.content(list.side));
        EditorNetwork.change(view.revision(), ++sequence, op);
        return true;
    }

    /** 网格上画出或搜出的图案写进主核心：插入、替换单个选中行，或插在多选之后。 */
    private void drawn(HexPattern pattern) {
        if (!editable(Edits.MAIN)) return;
        var list = lists[Edits.MAIN];
        var iota = IotaTree.patternIota(pattern);
        focused = Edits.MAIN;
        if (list.inserting()) {
            var spot = list.insertionSpot();
            if (perform(new Edits.Op(Edits.Kind.INSERT, null, spot, iota)))
                list.insertAt(spot.parent(), spot.index() + 1);
        } else {
            var span = list.selection();
            if (perform(new Edits.Op(Edits.Kind.REPLACE, span, null, iota)))
                list.selectItems(span.parent(), span.from(), 1);
        }
    }

    /**
     * 退格：有选区删选区，插入状态删插入处上面那一项。整块内容不一次删掉：
     * 紧跟在子列表结尾或收起的块后面时先选中它；在非空子列表开头时不删外层。
     */
    private void erase(ListView list) {
        if (!editable(list.side)) return;
        if (list.inserting()) {
            if (list.gap() == 0) return;
            var row = list.rows().get(list.gap() - 1);
            if (row.close() || row.folded()) {
                list.selectItems(row.parent(), row.index(), row.span());
                return;
            }
            if (IotaTree.isList(row.iota()) && !IotaTree.listItems(row.iota()).isEmpty()) return;
            var span = new Edits.Span(list.side, row.parent(), row.index(), row.span());
            if (perform(new Edits.Op(Edits.Kind.REMOVE, span, null, null))) list.insertAt(span.parent(), span.from());
        } else {
            var span = list.selection();
            if (perform(new Edits.Op(Edits.Kind.REMOVE, span, null, null))) selectAt(list, span);
        }
    }

    /** 删掉一段后选中补上来的那一行。 */
    private static void selectAt(ListView list, Edits.Span removed) {
        var gap = Rows.gapFor(list.rows(), removed.parent(), removed.from());
        if (list.rows().isEmpty()) list.insertAt(0);
        else list.select(Math.min(gap, list.rows().size() - 1));
    }

    /** 行末的叉：删这一行（收起的块整块删），原有的插入处或选区尽量不动。 */
    private void removeRow(ListView list, int index) {
        var row = list.rows().get(index);
        var span = new Edits.Span(list.side, row.parent(), row.index(), row.span());
        var inserting = list.inserting();
        var spot = inserting ? list.insertionSpot() : null;
        var selection = list.selection();
        if (!perform(new Edits.Op(Edits.Kind.REMOVE, span, null, null))) return;
        try {
            if (inserting) {
                var kept = Edits.settled(span, spot);
                list.insertAt(kept.parent(), kept.index());
            } else {
                var start = Edits.settled(span, new Edits.Spot(list.side, selection.parent(), selection.from()));
                var overlaps = Arrays.equals(selection.parent(), span.parent())
                        && span.from() < selection.from() + selection.count()
                        && selection.from() < span.from() + span.count();
                if (overlaps) selectAt(list, span);
                else list.selectItems(start.parent(), start.index(), selection.count());
            }
        } catch (IllegalArgumentException removedWithIt) {
            selectAt(list, span);
        }
    }

    private void copy(ListView list, boolean cut) {
        var span = list.selection();
        if (span == null || cut && !editable(list.side)) return;
        if (perform(new Edits.Op(cut ? Edits.Kind.CUT : Edits.Kind.COPY, span, null, null)) && cut)
            list.insertAt(span.parent(), span.from());
    }

    private void paste(ListView list) {
        if (!editable(list.side) || clipboard.isEmpty()) return;
        var count = clipboard.size();
        if (!list.inserting() && list.selection() != null) {
            // 选中一项或多项时粘贴换掉它们
            var span = list.selection();
            if (perform(new Edits.Op(Edits.Kind.PASTE, span, null, null)))
                list.selectItems(span.parent(), span.from(), count);
            return;
        }
        var spot = list.insertionSpot();
        if (perform(new Edits.Op(Edits.Kind.PASTE, null, spot, null)))
            list.insertAt(spot.parent(), spot.index() + count);
    }

    /** 拖到另一个核心默认复制，按住 Shift 为移动；同一核心内总是搬动。 */
    private boolean copying(ListView from, ListView to) {
        return from != to && !hasShiftDown();
    }

    private void drop(Press dropped, double x, double y) {
        var target = listAt(x, y);
        var source = dropped.list;
        var span = dropped.moving;
        if (target == null || span == null || !editable(target.side)) return;
        var spot = target.spot(target.dropGap(y));
        var copy = copying(source, target);
        if (!copy && !editable(source.side)) return;
        if (source == target && Arrays.equals(spot.parent(), span.parent()) && spot.index() >= span.from()
                && spot.index() <= span.from() + span.count()) return;
        Edits.Spot landed;
        try {
            landed = copy ? spot : Edits.settled(span, spot);
        } catch (IllegalArgumentException intoItself) {
            return;
        }
        var kind = copy ? Edits.Kind.DUPLICATE : Edits.Kind.MOVE;
        if (!perform(new Edits.Op(kind, span, spot, null))) return;
        if (!copy && source != target) source.insertAt(span.parent(), span.from());
        target.selectItems(landed.parent(), landed.index(), span.count());
        focused = target.side;
    }

    // 代码视图

    private void openCode() {
        closeSearch();
        chosen = null;
        press = null;
        code = new CodeView(this);
        layoutCode();
        EditorNetwork.openCode(++sequence);
    }

    private void closeCode() {
        code = null;
    }

    void accept(CodeMessages.Document next) {
        if (code == null || code.ready()) return;
        if (next.error() != null) {
            closeCode();
            show(next.error());
        } else {
            code.open(next);
        }
    }

    void accept(CodeMessages.Result result) {
        if (code != null) code.accept(result);
    }

    void accept(CodeMessages.Value value) {
        if (code != null) code.accept(value);
    }

    private void show(Component text) {
        message = text;
        messageUntil = Util.getMillis() + 4000;
    }

    private int copyLeft() {
        return width - MARGIN - 6 - buttonWidth("copy");
    }

    private int formatLeft() {
        return copyLeft() - 3 - buttonWidth("format");
    }

    /** 标题栏右上按钮的宽度，随文字定。 */
    private int buttonWidth(String name) {
        return Math.max(28, font.width(Component.translatable("autumnfloods.editor.code." + name)) + 10);
    }

    private int formsLeft() {
        return formatLeft() - 3 - buttonWidth("forms");
    }

    private void layoutCode() {
        if (code != null) code.layout(listLeft() + 7, MARGIN + 43, width - MARGIN - 7, height - MARGIN - 6);
    }

    private void history(boolean forward) {
        if (view.main().slot() >= 0) EditorNetwork.history(view.revision(), ++sequence, forward);
    }

    // 绘制

    @Override
    public void render(GuiGraphics graphics, int x, int y, float delta) {
        mouseX = x;
        mouseY = y;
        graphics.fill(0, 0, width, height, Skin.BACK);
        if (code != null) {
            renderCode(graphics, x, y);
            return;
        }
        var tall = height - 2 * MARGIN;
        var listWidth = listRight() - listLeft();
        var rightWidth = width - MARGIN - gridLeft();
        Skin.draw(graphics, Skin.Piece.COVER, MARGIN, MARGIN, RAIL, tall);
        Skin.draw(graphics, Skin.Piece.COVER, listLeft(), MARGIN, listWidth, tall);
        Skin.page(graphics, true, listLeft() + 4, MARGIN + 24, listWidth - 8, tall - 28);
        Skin.draw(graphics, Skin.Piece.COVER, gridLeft(), MARGIN, rightWidth, tall);
        // 开着手册时右页露出皮革
        if (panel() != Panel.BOOK)
            Skin.page(graphics, false, gridLeft() + 4, MARGIN + 24, rightWidth - 8, tall - 28);
        else ManualPanel.shade(graphics, gridLeft() + 4, MARGIN + 4, width - MARGIN - 4, height - MARGIN - 4);

        if (!secondaryPage && panel() == Panel.GRID) {
            graphics.enableScissor(gridLeft() + 6, MARGIN + 26, width - MARGIN - 6, height - MARGIN - 6);
            dots(graphics);
            grid.render(graphics, x, y, delta);
            graphics.disableScissor();
        }

        var dragging = press != null && press.dragging;
        if (dragging && Util.getMillis() - scrolled > 90) {
            scrolled = Util.getMillis();
            var under = press.moving == null ? press.list : listAt(x, y);
            if (under != null) under.autoScroll(y);
            if (press.moving == null && !press.list.rows().isEmpty()) press.list.extend(press.list.nearestRow(y));
        }
        header(graphics, x, y);
        for (var list : visibleLists()) {
            if (view.target(list.side).slot() < 0) continue;
            var drop = dragging && press.moving != null && list.contains(x, y) && editable(list.side)
                    ? list.dropGap(y) : -1;
            list.render(graphics, view.codes(), editable(list.side), x, y, !dragging && !search.open(), drop);
        }
        collected.render(graphics, x, y);
        if (panel() == Panel.HELP) {
            var box = guideBox();
            guideScroll = Guide.draw(graphics, box[0] + 4, box[1] + 4, box[2] - 4, box[3] - 4, guideScroll);
        } else if (panel() == Panel.BOOK) {
            manual.render(graphics, x, y, delta);
        }
        var hoveredSlot = rail(graphics, x, y);
        guideButton(graphics, x, y);

        if (!secondaryPage && panel() == Panel.GRID) {
            var drafting = gridAccess.autumnfloods$draft() != null;
            if (drafting) search.close();
            search.update(gridAccess.autumnfloods$clickedSpot(), !editable(Edits.MAIN) || drafting, x, y);
        }
        Tooltips.withSkin(Skin.INSTANCE, () -> {
            overlays(graphics, x, y, hoveredSlot);
            guideOverlay(graphics, x, y);
        });
    }

    /** 代码视图：左页占满整屏，网格收起。 */
    private void renderCode(GuiGraphics graphics, int x, int y) {
        var left = listLeft();
        var wide = width - MARGIN - left;
        var tall = height - 2 * MARGIN;
        Skin.draw(graphics, Skin.Piece.COVER, MARGIN, MARGIN, RAIL, tall);
        Skin.draw(graphics, Skin.Piece.COVER, left, MARGIN, wide, tall);
        Skin.page(graphics, true, left + 4, MARGIN + 24, wide - 8, tall - 28);
        var main = view.main();
        if (main.slot() >= 0) {
            var stack = stack(main.slot());
            var name = Component.empty().append(stack.getHoverName());
            if (!main.writable()) name.append(Component.translatable("autumnfloods.editor.readonly"));
            var pager = pager(Edits.MAIN);
            graphics.renderItem(stack, left + 6, MARGIN + 4);
            text(graphics, name, left + 26, MARGIN + 9, (pager == null ? sliderLeft() - 2 : pager.left()) - 4 - left - 26,
                    Skin.TITLE);
            drawPager(graphics, Edits.MAIN, x, y);
        }
        slider(graphics, x, y);
        button(graphics, "forms", formsLeft(), buttonWidth("forms"), code.ready() && code.writable(), x, y);
        button(graphics, "format", formatLeft(), buttonWidth("format"), code.ready() && code.writable(), x, y);
        button(graphics, "copy", copyLeft(), buttonWidth("copy"), code.ready(), x, y);
        tab(graphics, left + 5, MARGIN + 25, 38, "names", false, true);
        tab(graphics, left + 44, MARGIN + 25, 38, "code", true, true);
        if (message != null && Util.getMillis() < messageUntil) {
            text(graphics, message, left + 88, MARGIN + 29, width - MARGIN - 10 - left - 88, Skin.ERROR);
        } else {
            // 快捷键提示，放不下时从右往左省略
            var space = width - MARGIN - 10 - left - 88;
            var shown = "";
            for (var part : Component.translatable("autumnfloods.editor.code.keys").getString().split(" · ")) {
                var next = shown.isEmpty() ? part : shown + " · " + part;
                if (font.width(next) > space) break;
                shown = next;
            }
            graphics.drawString(font, shown, left + 88, MARGIN + 29, Skin.DIM, false);
        }
        code.render(graphics, x, y);
        var hoveredSlot = rail(graphics, x, y);
        Tooltips.withSkin(Skin.INSTANCE, () -> {
            if (hoveredSlot >= 0)
                Tooltips.box(graphics, List.of(stack(hoveredSlot).getHoverName().getVisualOrderText()),
                        MARGIN + RAIL + 6, y - 4);
            else code.overlays(graphics, x, y);
        });
    }

    private void button(GuiGraphics graphics, String name, int left, int wide, boolean usable, int x, int y) {
        var piece = !usable ? Skin.Piece.BUTTON_OFF
                : inside(x, y, left, MARGIN + 6, wide, 14) ? Skin.Piece.BUTTON_HOVER : Skin.Piece.BUTTON;
        Skin.draw(graphics, piece, left, MARGIN + 6, wide, 14);
        var label = Component.translatable("autumnfloods.editor.code." + name);
        graphics.drawString(font, label, left + (wide - font.width(label) + 1) / 2, MARGIN + 9,
                usable ? Skin.BUTTON_INK : Skin.OFF, false);
    }

    private void clickCode(double x, double y, int button) {
        var left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        // 候选框可能盖在别的控件上，先给代码区
        if (left && code.click(x, y)) return;
        var slot = slotAt(x, y);
        if (slot >= 0) {
            if (!left && button != GLFW.GLFW_MOUSE_BUTTON_RIGHT) return;
            var side = left ? Edits.MAIN : Edits.SECONDARY;
            var chosen = !left && slot == view.secondary().slot() ? -1 : slot;
            code.afterWriting(() -> {
                EditorNetwork.select(side, chosen, ++sequence);
                openCode();
            }, false);
        } else if (!left || clickPager(x, y)) {
            return;
        } else if (onSlider(x, y)) {
            sliding = true;
            slide(x);
        } else if (inside(x, y, listLeft() + 5, MARGIN + 25, 38, 14)) {
            code.afterWriting(this::closeCode, false);
        } else if (code.ready() && inside(x, y, formsLeft(), MARGIN + 6, buttonWidth("forms"), 14)) {
            code.toggleSheet();
        } else if (code.ready() && inside(x, y, formatLeft(), MARGIN + 6, buttonWidth("format"), 14)) {
            code.format();
        } else if (code.ready() && inside(x, y, copyLeft(), MARGIN + 6, buttonWidth("copy"), 14)) {
            minecraft.keyboardHandler.setClipboard(code.text());
            code.show(Component.translatable("autumnfloods.editor.code.copied"));
        }
    }

    /** 指南面板与按钮的悬停提示。 */
    private void guideOverlay(GuiGraphics graphics, int x, int y) {
        if (onGuide(x, y))
            Tooltips.box(graphics, List.of(Component.translatable("autumnfloods.editor.guide").getVisualOrderText()),
                    MARGIN + RAIL + 6, y - 4);
        else if (onHelp(x, y))
            Tooltips.box(graphics, List.of(Component.translatable("autumnfloods.editor.help").getVisualOrderText()),
                    x - 60, y + 10);
    }

    private void overlays(GuiGraphics graphics, int x, int y, int hoveredSlot) {
        if (!secondaryPage) search.render(graphics);
        if (press != null && press.dragging) {
            var target = listAt(x, y);
            if (press.moving != null && target != null) {
                var key = copying(press.list, target) ? "autumnfloods.editor.drag.copy"
                        : "autumnfloods.editor.drag.move";
                Tooltips.box(graphics, List.of(Component.translatable(key, press.moving.count()).getVisualOrderText()),
                        x + 12, y + 8);
            }
            return;
        }
        if (hoveredSlot >= 0) {
            Tooltips.box(graphics, List.of(stack(hoveredSlot).getHoverName().getVisualOrderText()),
                    MARGIN + RAIL + 6, y - 4);
            return;
        }
        if (search.open()) return;
        var picked = collected.at(x, y);
        if (picked != null) {
            var stack = Tooltips.stack("", picked, null, null, height - 8);
            Tooltips.draw(graphics, stack, collected.cellLeft(x), Math.max(4, collected.top() - stack.height() - 3));
            return;
        }
        if (inside(x, y, listLeft() + 44, MARGIN + 25, 38, 14) && !(hexParse && view.main().slot() >= 0)) {
            Tooltips.box(graphics, List.of(Component.translatable(hexParse ? "autumnfloods.editor.no_target_code"
                    : "autumnfloods.editor.no_hexparse").getVisualOrderText()), x + 10, y + 8);
            return;
        }
        var list = listAt(x, y);
        if (list == null || view.target(list.side).slot() < 0) return;
        var row = list.rowAt(y);
        if (row < 0 || list.gapAt(y) >= 0 || list.onRemove(x, y) || list.onFold(x, y)) return;
        var shownRow = list.rows().get(row);
        if (shownRow.close() || IotaTree.isList(shownRow.iota())) return;
        // 右页的悬停框放到左边，不盖住正看的行
        var left = list.side == Edits.MAIN ? listRight() + 2 : gridLeft() - 160;
        RowTooltips.render(graphics, left, list.rowTop(row), x, y, shownRow.iota(), view.codes(), width, height);
    }

    /** 整页铺一层淡格点；原版只画鼠标附近的，会盖在这层上面。 */
    private void dots(GuiGraphics graphics) {
        graphics.flush();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        var middle = new Vec2((gridLeft() + width) / 2F, height / 2F);
        var reach = (int) (Math.max(width - gridLeft(), height) / grid.hexSize()) + 1;
        var spots = grid.pxToCoord(middle).rangeAround(reach);
        while (spots.hasNext()) {
            var point = grid.coordToPx(spots.next());
            if (inGrid(point.x, point.y))
                RenderLib.drawSpot(graphics.pose().last().pose(), point, 0.8F, (Skin.GRID_DOT >> 16 & 255) / 255F,
                        (Skin.GRID_DOT >> 8 & 255) / 255F, (Skin.GRID_DOT & 255) / 255F, 0.5F);
        }
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private void header(GuiGraphics graphics, int x, int y) {
        var left = listLeft();
        var right = listRight();
        var main = view.main();
        if (main.slot() < 0) {
            text(graphics, Component.translatable("autumnfloods.editor.no_target"), left + 8, MARGIN + 9,
                    sliderLeft() - 6 - left - 8, Skin.ON_COVER);
        } else {
            var stack = stack(main.slot());
            var name = Component.empty().append(stack.getHoverName());
            if (!main.writable()) name.append(Component.translatable("autumnfloods.editor.readonly"));
            var pager = pager(Edits.MAIN);
            // 法术书要给翻页钮腾地方，标题栏不再画图标（竖栏里有）
            if (pager == null) {
                graphics.renderItem(stack, left + 6, MARGIN + 4);
                text(graphics, name, left + 26, MARGIN + 9, sliderLeft() - 6 - left - 26, Skin.TITLE);
            } else {
                text(graphics, name, left + 8, MARGIN + 9, pager.left() - 2 - left - 8, Skin.TITLE);
                drawPager(graphics, Edits.MAIN, x, y);
            }
        }
        slider(graphics, x, y);
        arrow(graphics, x, y, false, view.canUndo());
        arrow(graphics, x, y, true, view.canRedo());

        tab(graphics, left + 5, MARGIN + 25, 38, "names", true, true);
        tab(graphics, left + 44, MARGIN + 25, 38, "code", false, hexParse && main.slot() >= 0);
        if (main.slot() >= 0) {
            var count = Component.translatable("autumnfloods.editor.count",
                    lists[Edits.MAIN].rows().stream().filter(row -> !row.close()).count());
            graphics.drawString(font, count, right - 8 - font.width(count), MARGIN + 28, Skin.INK, false);
            if (message != null && Util.getMillis() < messageUntil)
                text(graphics, message, left + 88, MARGIN + 28, right - 8 - font.width(count) - 6 - left - 88,
                        Skin.ERROR);
        } else if (message != null && Util.getMillis() < messageUntil) {
            text(graphics, message, left + 88, MARGIN + 28, right - 8 - left - 88, Skin.ERROR);
        }
        var secondary = view.secondary();
        tab(graphics, gridLeft() + 6, MARGIN + 6, 38, "draw", !secondaryPage && panel() != Panel.BOOK, true);
        tab(graphics, gridLeft() + 45, MARGIN + 6, 62, "secondary", secondaryPage && panel() != Panel.BOOK,
                secondary.slot() >= 0);
        var nameLeft = gridLeft() + 111;
        if (secondary.slot() >= 0) {
            var stack = stack(secondary.slot());
            graphics.renderItem(stack, nameLeft, MARGIN + 5);
            var name = Component.empty().append(stack.getHoverName());
            if (!secondary.writable()) name.append(Component.translatable("autumnfloods.editor.readonly"));
            var pager = pager(Edits.SECONDARY);
            var end = pager == null ? historyLeft(false) - 3 : pager.left() - 3;
            text(graphics, name, nameLeft + 20, MARGIN + 9, end - nameLeft - 20, Skin.TITLE);
            drawPager(graphics, Edits.SECONDARY, x, y);
        } else {
            text(graphics, Component.translatable("autumnfloods.editor.pick_secondary"), nameLeft + 2, MARGIN + 9,
                    historyLeft(false) - 5 - nameLeft, Skin.OFF);
        }
        helpButton(graphics, x, y);
    }

    private int helpLeft() {
        return width - MARGIN - 6 - HELP;
    }

    private boolean onHelp(double x, double y) {
        return inside(x, y, helpLeft(), MARGIN + 6, HELP, HELP);
    }

    private void helpButton(GuiGraphics graphics, int x, int y) {
        var current = panel() == Panel.HELP;
        Skin.draw(graphics, current ? Skin.Piece.BUTTON_ON
                : onHelp(x, y) ? Skin.Piece.BUTTON_HOVER : Skin.Piece.BUTTON, helpLeft(), MARGIN + 6, HELP, HELP);
        graphics.drawString(font, "?", helpLeft() + (HELP - font.width("?") + 1) / 2, MARGIN + 9,
                current ? Skin.INK : Skin.BUTTON_INK, false);
    }

    private void tab(GuiGraphics graphics, int x, int y, int width, String name, boolean current, boolean usable) {
        var piece = current ? Skin.Piece.BUTTON_ON : usable ? Skin.Piece.BUTTON : Skin.Piece.BUTTON_OFF;
        Skin.draw(graphics, piece, x, y, width, 14);
        var label = Component.translatable("autumnfloods.editor.tab." + name);
        graphics.drawString(font, label, x + (width - font.width(label) + 1) / 2, y + 3,
                current ? Skin.INK : usable ? Skin.BUTTON_INK : Skin.OFF, false);
    }

    private void arrow(GuiGraphics graphics, int mouseX, int mouseY, boolean forward, boolean active) {
        var left = historyLeft(forward);
        var piece = !active ? Skin.Piece.BUTTON_OFF
                : onHistory(mouseX, mouseY, forward) ? Skin.Piece.BUTTON_HOVER : Skin.Piece.BUTTON;
        Skin.draw(graphics, piece, left, MARGIN + 5, 16, 15);
        for (var row = 0; row < ARROW.length; row++)
            for (var column = 0; column < ARROW[row].length(); column++)
                if (ARROW[row].charAt(column) == 'x') {
                    var px = left + 4 + (forward ? 8 - column : column);
                    graphics.fill(px, MARGIN + 9 + row, px + 1, MARGIN + 10 + row,
                            active ? Skin.BUTTON_INK : Skin.OFF);
                }
    }

    /** 黄铜刻尺：铜轨上三个大刻度，之间是细密小刻度，滑钮是一枚铜菱。 */
    private void slider(GuiGraphics graphics, int mouseX, int mouseY) {
        var left = sliderLeft();
        var top = MARGIN + 5;
        graphics.fill(left, top + 6, left + SLIDER, top + 7, 0xFFE5C377);
        graphics.fill(left, top + 7, left + SLIDER, top + 8, 0xFF8A672C);
        var span = SLIDER - 6;
        for (var tick = 0; tick <= span; tick += 2)
            graphics.fill(left + 3 + tick, top + 5, left + 4 + tick, top + 6, 0xFF9A7433);
        for (var step = 0; step <= Zoom.STEPS; step++) {
            var tick = left + 3 + span * step / Zoom.STEPS;
            graphics.fill(tick, top + 3, tick + 1, top + 6, Skin.GOLD);
            graphics.fill(tick, top + 8, tick + 1, top + 10, 0xFF8A672C);
        }
        var knob = left + 3 + span * Zoom.index() / Zoom.STEPS;
        var lit = sliding || onSlider(mouseX, mouseY);
        for (var row = 0; row < KNOB.length; row++)
            for (var column = 0; column < KNOB[row].length(); column++) {
                var color = switch (KNOB[row].charAt(column)) {
                    case 'o' -> 0xFF1C111B;
                    case 'H' -> 0xFFFDF0C4;
                    case 'l' -> lit ? 0xFFF3DC9C : 0xFFE5C377;
                    case 'd' -> 0xFF9A7433;
                    default -> 0;
                };
                if (color != 0)
                    graphics.fill(knob - 3 + column, top + 3 + row, knob - 2 + column, top + 4 + row, color);
            }
    }

    private void text(GuiGraphics graphics, Component text, int x, int y, int space, int color) {
        graphics.drawString(font, Language.getInstance().getVisualOrder(font.substrByWidth(text, space)), x, y, color,
                false);
    }

    // 物品竖栏

    private ItemStack stack(int slot) {
        return minecraft.player.getInventory().getItem(slot);
    }

    private static boolean storesIota(ItemStack stack) {
        return !stack.isEmpty()
                && IXplatAbstractions.INSTANCE.findDataHolder(stack) != null;
    }

    /** 竖栏里列出的槽位：副手在最上，其下是快捷栏里能存 iota 的物品。 */
    private List<Integer> railSlots() {
        var slots = new ArrayList<Integer>();
        if (storesIota(stack(Inventory.SLOT_OFFHAND))) slots.add(Inventory.SLOT_OFFHAND);
        for (var slot = 0; slot < 9; slot++)
            if (storesIota(stack(slot))) slots.add(slot);
        return slots;
    }

    private int railTop(List<Integer> slots, int index) {
        var step = Math.min(24, (height - 2 * MARGIN - 10) / Math.max(1, slots.size()));
        var gap = index > 0 && slots.get(0) == Inventory.SLOT_OFFHAND ? 5 : 0;
        return MARGIN + 5 + index * step + gap;
    }

    private int guideTop() {
        return height - MARGIN - 3 - SLOT;
    }

    private boolean onGuide(double x, double y) {
        return inside(x, y, MARGIN + 3, guideTop(), SLOT, SLOT);
    }

    /** 竖栏最下方的“指南”按钮，图标是本包手册的物品。 */
    private void guideButton(GuiGraphics graphics, int x, int y) {
        Skin.draw(graphics, panel() == Panel.BOOK ? Skin.Piece.SLOT_ON : Skin.Piece.SLOT, MARGIN + 3, guideTop(), SLOT, SLOT);
        graphics.renderItem(Guide.icon(), MARGIN + 6, guideTop() + 3);
        if (onGuide(x, y)) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 250);
            graphics.fill(MARGIN + 5, guideTop() + 2, MARGIN + 23, guideTop() + 20, 0x30FFFFFF);
            graphics.pose().popPose();
        }
    }

    /** 右页纸面，内嵌手册裁在这里面。 */
    private int[] pageBox() {
        return new int[] {gridLeft() + 4, MARGIN + 24, width - MARGIN - 4, height - MARGIN - 4};
    }

    boolean plainCategory(GuiGraphics graphics, AbstractWidget button) {
        return manual.plainCategory(graphics, button);
    }

    boolean bookPaper(GuiBook book, GuiGraphics graphics) {
        return manual.paper(book, graphics);
    }

    float ribbonShift(GuiBook book) {
        return manual.ribbonShift(book);
    }

    boolean bookTooltip(GuiBook book, GuiGraphics graphics, int x, int y, Operation<Void> original) {
        return manual.tooltip(book, graphics, x, y, original);
    }

    /** 说明占用的右页正文区。 */
    private int[] guideBox() {
        return new int[] {gridLeft() + 6, MARGIN + 26, width - MARGIN - 6, height - MARGIN - 6};
    }

    private int slotAt(double x, double y) {
        var slots = railSlots();
        for (var index = 0; index < slots.size(); index++)
            if (inside(x, y, MARGIN + 3, railTop(slots, index), SLOT, SLOT)) return slots.get(index);
        return -1;
    }

    /** 画物品竖栏，返回鼠标所指的槽位。主核心金色标记，副核心紫色标记。 */
    private int rail(GuiGraphics graphics, int x, int y) {
        var slots = railSlots();
        var hovered = slotAt(x, y);
        for (var index = 0; index < slots.size(); index++) {
            int slot = slots.get(index);
            var top = railTop(slots, index);
            var main = slot == view.main().slot();
            var secondary = slot == view.secondary().slot();
            Skin.draw(graphics, main ? Skin.Piece.SLOT_ON : Skin.Piece.SLOT, MARGIN + 3, top, SLOT, SLOT);
            if (secondary) graphics.renderOutline(MARGIN + 3, top, SLOT, SLOT, Skin.SECONDARY_MARK);
            graphics.renderItem(stack(slot), MARGIN + 6, top + 3);
            graphics.renderItemDecorations(font, stack(slot), MARGIN + 6, top + 3);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 250);
            if (slot == hovered) graphics.fill(MARGIN + 5, top + 2, MARGIN + 23, top + 20, 0x30FFFFFF);
            if (main) graphics.fill(MARGIN + 1, top + 4, MARGIN + 3, top + 18, Skin.BRIGHT_GOLD);
            if (secondary) graphics.fill(MARGIN + RAIL - 3, top + 4, MARGIN + RAIL - 1, top + 18, Skin.SECONDARY_MARK);
            if (slot == Inventory.SLOT_OFFHAND) {
                graphics.fill(MARGIN + 18, top + 17, MARGIN + 23, top + 20, Skin.BRIGHT_GOLD);
                if (slots.size() > 1)
                    graphics.fill(MARGIN + 6, top + SLOT + 2, MARGIN + RAIL - 6, top + SLOT + 3, Skin.GOLD);
            }
            graphics.pose().popPose();
        }
        return hovered;
    }

    // 输入

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (code == null && onGuide(x, y)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) toggleBook();
            return true;
        }
        if (code == null && inPanel(x, y)) {
            if (panel() == Panel.BOOK) manual.click(x, y, button);
            return true;
        }
        if (code != null) {
            clickCode(x, y, button);
            return true;
        }
        var left = button == GLFW.GLFW_MOUSE_BUTTON_LEFT;
        if (search.typed()) {
            if (left) closeSearch();
            return true;
        }
        var slot = slotAt(x, y);
        if (slot >= 0) {
            closeSearch();
            if (left) EditorNetwork.select(Edits.MAIN, slot, ++sequence);
            else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
                EditorNetwork.select(Edits.SECONDARY, slot == view.secondary().slot() ? -1 : slot, ++sequence);
            return true;
        }
        var picked = collected.at(x, y);
        if (picked != null) {
            closeSearch();
            if (left) drawn(picked.pattern(picked.startDir()));
            else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) Collected.remove(picked.id());
            return true;
        }
        if (!left || clickPager(x, y)) return true;
        if (onHelp(x, y)) {
            closeSearch();
            chosen = panel() == Panel.HELP ? Panel.GRID : Panel.HELP;
            guideScroll = 0;
            // 说明盖住副核心页时，编辑键不能再落在它上面
            focused = Edits.MAIN;
        } else if (onSlider(x, y)) {
            closeSearch();
            sliding = true;
            slide(x);
        } else if (inside(x, y, listLeft() + 44, MARGIN + 25, 38, 14)) {
            if (hexParse && view.main().slot() >= 0) openCode();
        } else if (onHistory(x, y, false)) {
            closeSearch();
            if (view.canUndo()) history(false);
        } else if (onHistory(x, y, true)) {
            closeSearch();
            if (view.canRedo()) history(true);
        } else if (inside(x, y, gridLeft() + 6, MARGIN + 6, 38, 14)) {
            chosen = Panel.GRID;
            secondaryPage = false;
            focused = Edits.MAIN;
        } else if (inside(x, y, gridLeft() + 45, MARGIN + 6, 62, 14)) {
            closeSearch();
            chosen = Panel.GRID;
            secondaryPage = view.secondary().slot() >= 0;
        } else if (listAt(x, y) != null) {
            closeSearch();
            clickList(listAt(x, y), x, y);
        } else if (inGrid(x, y) && editable(Edits.MAIN)) {
            drawing = true;
            focused = Edits.MAIN;
            grid.mouseClicked(x, y, button);
        }
        return true;
    }

    private void clickList(ListView list, double x, double y) {
        if (view.target(list.side).slot() < 0) return;
        focused = list.side;
        var row = list.rowAt(y);
        if (row >= 0 && list.onRemove(x, y) && editable(list.side)) removeRow(list, row);
        else if (list.onFold(x, y)) list.toggle(row);
        else if (hasShiftDown() && row >= 0) list.extend(row);
        else {
            var gap = list.gapAt(y);
            press = new Press(list, row, gap, x, y, gap < 0 && list.onItem(x, y, view.codes()));
        }
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dragX, double dragY) {
        if (sliding) {
            slide(x);
        } else if (code != null) {
            code.drag(x, y);
        } else if (press != null) {
            if (!press.dragging && Math.hypot(x - press.x, y - press.y) > 3) startDrag(press);
            if (press != null && press.dragging && press.moving == null)
                press.list.extend(press.list.nearestRow(y));
        } else if (drawing) {
            grid.mouseDragged(gridX(x), gridY(y), button, dragX, dragY);
        }
        return true;
    }

    private void startDrag(Press started) {
        var list = started.list;
        // 内容可能在按下之后换过
        if (list.rows().isEmpty() || started.row >= list.rows().size()) {
            press = null;
            return;
        }
        started.dragging = true;
        if (started.item) {
            // 拖已选中段内任一行则整段搬动
            if (!list.selected(started.row)) list.select(started.row);
            started.moving = list.selection();
        } else {
            var from = started.row >= 0 ? started.row : Math.min(started.gap, list.rows().size() - 1);
            list.select(Math.max(0, from));
        }
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (sliding) {
            sliding = false;
        } else if (code != null) {
            code.release();
        } else if (press != null) {
            var released = press;
            press = null;
            if (released.dragging) {
                if (released.moving != null) drop(released, x, y);
            } else if (released.gap >= 0) {
                released.list.insertAt(released.gap);
            } else {
                released.list.select(released.row);
            }
        } else if (drawing) {
            drawing = false;
            grid.mouseReleased(gridX(x), gridY(y), button);
        }
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (code != null) code.moved();
        else if (!secondaryPage) grid.mouseMoved(gridX(x), gridY(y));
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (code == null && inPanel(x, y)) {
            if (panel() == Panel.BOOK) manual.scroll(x, y, delta);
            else guideScroll = Math.max(0, guideScroll - (int) Math.signum(delta) * 3);
            return true;
        }
        if (code == null && collected.contains(x, y)) {
            collected.scrollBy(-(int) Math.signum(delta));
            return true;
        }
        if (code != null) {
            code.scroll(x, y, (int) Math.signum(delta));
            return true;
        }
        var list = listAt(x, y);
        if (search.open()) search.scroll((int) Math.signum(delta));
        else if (list != null) list.scrollBy(-(int) Math.signum(delta) * 3);
        return true;
    }

    private void toggleBook() {
        closeSearch();
        focused = Edits.MAIN;
        if (panel() == Panel.BOOK) {
            chosen = null;
            return;
        }
        var book = BookRegistry.INSTANCE.books.get(Manuals.AUTUMN);
        if (book == null) return;
        var contents = book.getContents();
        contents.checkValidCurrentEntry();
        contents.openLexiconGui(contents.getCurrentGui(), false);
    }

    /** 鼠标停在有手册页的图案行或收录图标上时，在右页翻到它。 */
    private boolean openManual() {
        var info = collected.at(mouseX, mouseY);
        if (info == null) {
            var list = listAt(mouseX, mouseY);
            if (list == null) return false;
            var row = list.rowAt(mouseY);
            if (row < 0 || list.rows().get(row).close()) return false;
            info = RowTooltips.documented(list.rows().get(row).iota());
        }
        if (info == null || info.pages().isEmpty()) return false;
        var page = info.pages().get(0);
        PatchouliAPI.get().openBookEntry(page.book().id, page.entry().getId(), page.index());
        return true;
    }

    private void closeSearch() {
        if (!search.open()) return;
        gridAccess.autumnfloods$stopDrawing();
        search.close();
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        // 没选主核心时默认显示的说明不占 Esc
        if (code == null && key == GLFW.GLFW_KEY_ESCAPE && (panel() == Panel.BOOK
                || panel() == Panel.HELP && view.main().slot() >= 0)) {
            chosen = null;
            return true;
        }
        if (code != null) {
            code.key(key, this::onClose);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && press != null) {
            press = null;
            return true;
        }
        if (search.open() && key == GLFW.GLFW_KEY_ESCAPE) {
            closeSearch();
            return true;
        }
        if (search.typed()) {
            search.key(key, hasControlDown());
            return true;
        }
        if (inBook(mouseX, mouseY) && manual.key(key, scancode, modifiers)) return true;
        var list = lists[focused];
        var control = hasControlDown();
        if (key == GLFW.GLFW_KEY_UP) list.step(-1);
        else if (key == GLFW.GLFW_KEY_DOWN) list.step(1);
        // 搜索框开着时退格归搜索框
        else if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!search.open() && press == null) erase(list);
        } else if (key == GLFW.GLFW_KEY_SPACE && !search.open() && openManual()) return true;
        else if (control && key == GLFW.GLFW_KEY_C) copy(list, false);
        else if (control && key == GLFW.GLFW_KEY_X) copy(list, true);
        else if (control && key == GLFW.GLFW_KEY_V) paste(list);
        else if (control && key == GLFW.GLFW_KEY_Z) history(hasShiftDown());
        else if (control && key == GLFW.GLFW_KEY_Y) history(true);
        else return super.keyPressed(key, scancode, modifiers);
        return true;
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (code != null) {
            code.type(character);
            return true;
        }
        if (!search.open()) {
            if (!inBook(mouseX, mouseY)) return false;
            manual.type(character, modifiers);
            return true;
        }
        gridAccess.autumnfloods$stopDrawing();
        search.type(character);
        return true;
    }
}
