package com.yhy.autumnfloods.staff;

import at.petrak.hexcasting.api.casting.eval.ResolvedPattern;
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType;
import at.petrak.hexcasting.api.casting.math.HexCoord;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.client.gui.GuiSpellcasting;
import at.petrak.hexcasting.client.render.RenderLib;
import at.petrak.hexcasting.common.msgs.MsgNewSpellPatternC2S;
import at.petrak.hexcasting.xplat.IClientXplatAbstractions;
import com.yhy.autumnfloods.patternsearch.PatternCatalog;
import com.yhy.autumnfloods.patternsearch.Tooltips;
import java.util.ArrayDeque;
import java.util.HashSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

/** 选中的图案在空位上预览，确认后施放。 */
final class Placement {
    private static final int SEARCH_LIMIT = 512;

    private final GuiSpellcasting gui;
    private final StaffAccess access;
    private final PatternCatalog.Info info;
    private HexCoord wanted;
    private @Nullable HexCoord origin;
    private @Nullable HexPattern pattern;

    Placement(GuiSpellcasting gui, PatternCatalog.Info info, HexCoord wanted) {
        this.gui = gui;
        this.access = (StaffAccess) (Object) gui;
        this.info = info;
        this.wanted = wanted;
        settle();
    }

    private boolean visible(HexCoord coord) {
        var point = gui.coordToPx(coord);
        return point.x >= 0 && point.x < gui.width && point.y >= 0 && point.y < gui.height;
    }

    /** 由想放的格点向外找最近的空位，每处从图案原朝向起依次试六个朝向。 */
    private void settle() {
        origin = null;
        pattern = null;
        var queue = new ArrayDeque<HexCoord>();
        var seen = new HashSet<HexCoord>();
        queue.add(wanted);
        seen.add(wanted);
        while (!queue.isEmpty() && seen.size() <= SEARCH_LIMIT) {
            var coord = queue.poll();
            for (var turn = 0; turn < 6; turn++) {
                var candidate = info.pattern(HexDir.values()[(info.startDir().ordinal() + turn) % 6]);
                if (candidate.positions(coord).stream()
                        .allMatch(cell -> visible(cell) && !access.autumnfloods$usedSpots().contains(cell))) {
                    origin = coord;
                    pattern = candidate;
                    return;
                }
            }
            for (var dir : HexDir.values())
                if (seen.add(coord.plus(dir))) queue.add(coord.plus(dir));
        }
    }

    void follow(double x, double y) {
        wanted = gui.pxToCoord(new Vec2(Math.round(x), Math.round(y)));
        settle();
    }

    /** 返回是否已施放。 */
    boolean cast() {
        settle();
        if (origin == null) return false;
        var patterns = access.autumnfloods$patterns();
        patterns.add(new ResolvedPattern(pattern, origin, ResolvedPatternType.UNRESOLVED));
        access.autumnfloods$usedSpots().addAll(pattern.positions(origin));
        IClientXplatAbstractions.INSTANCE.sendPacketToServer(
                new MsgNewSpellPatternC2S(access.autumnfloods$hand(), pattern, patterns));
        return true;
    }

    void render(GuiGraphics graphics) {
        var anchor = gui.coordToPx(wanted);
        if (origin != null) {
            var points = pattern.positions(origin).stream().map(gui::coordToPx).toList();
            RenderLib.drawPatternFromPoints(graphics.pose().last().pose(), points,
                    RenderLib.findDupIndices(pattern.positions(origin)), false, 0xff_64c8ff, 0xff_fecbe6,
                    0.1f, RenderLib.DEFAULT_READABILITY_OFFSET, 1f, 0);
            anchor = points.get(points.size() - 1);
        }
        Tooltips.pattern(graphics, (int) anchor.x + 20, (int) anchor.y, info.strokes(), info,
                origin != null ? null : Component.translatable("autumnfloods.patternsearch.no_space")
                        .withStyle(ChatFormatting.RED),
                gui.width, gui.height);
    }
}
