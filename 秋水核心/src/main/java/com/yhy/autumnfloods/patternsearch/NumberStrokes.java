package com.yhy.autumnfloods.patternsearch;

import at.petrak.hexcasting.api.casting.math.HexAngle;
import at.petrak.hexcasting.api.casting.math.HexCoord;
import at.petrak.hexcasting.api.casting.math.HexDir;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jetbrains.annotations.Nullable;

/** 为一个数找一笔画得出的数字图案。 */
public final class NumberStrokes {
    private static final int MAX_HALVINGS = 20;
    private static final int MAX_STEPS = 140;
    private static final int WIDTH = 400;
    private static final int VARIANTS = 4;

    private NumberStrokes() {}

    /** 只接受能由整数连续减半得到的数；找不到不自交的单个图案时返回 null。 */
    public static @Nullable String find(double target) {
        var magnitude = Math.abs(target);
        if (!(magnitude < 1L << 52) || !dyadic(magnitude)) return null;
        var prefix = target < 0 ? "dedd" : "aqaa";

        // 从目标值倒推到 0，步骤串从尾部往前长；自交与否跟起笔朝向无关，尾段自交即可丢弃
        var layer = List.of(new Path(magnitude, "", 0));
        for (var length = 0; length <= MAX_STEPS && !layer.isEmpty(); length++) {
            for (var path : layer)
                if (path.value == 0 && simple(prefix + path.steps)) return prefix + path.steps;
            var next = new ArrayList<Path>();
            for (var path : layer) {
                var value = path.value;
                if (value >= 1) extend(next, 'w', value - 1, path);
                if (value >= 5) extend(next, 'q', value - 5, path);
                if (value >= 10) extend(next, 'e', value - 10, path);
                if (value > 0) {
                    extend(next, 'a', value / 2, path);
                    if (value * 2 <= Math.max(magnitude * 2, 64)) extend(next, 'd', value * 2, path);
                }
            }
            next.sort(Comparator.comparingInt(Path::remaining));
            var kept = new ArrayList<Path>();
            var seen = new HashMap<Double, Integer>();
            for (var path : next) {
                if (seen.merge(path.value, 1, Integer::sum) > VARIANTS) continue;
                kept.add(path);
                if (kept.size() == WIDTH) break;
            }
            layer = kept;
        }
        return null;
    }

    private static boolean dyadic(double value) {
        var scaled = value * (1 << MAX_HALVINGS);
        return scaled == Math.rint(scaled);
    }

    private static void extend(List<Path> out, char step, double value, Path path) {
        if (!dyadic(value)) return;
        var steps = step + path.steps;
        if (simple(steps)) out.add(new Path(value, steps, estimate(value)));
    }

    /** 粗估还要几步归零。 */
    private static int estimate(double value) {
        var cost = 0;
        while (value != Math.rint(value)) {
            value *= 2;
            cost++;
        }
        var whole = (long) value;
        while (whole > 20) {
            cost += 1 + (int) (whole & 1);
            whole >>= 1;
        }
        return cost + (int) (whole / 10 + whole % 10 / 5 + whole % 5);
    }

    private static boolean simple(String turns) {
        var heading = HexDir.EAST;
        var start = new HexCoord(0, 0);
        var here = start.plus(heading);
        Set<List<HexCoord>> edges = new HashSet<>();
        edges.add(edge(start, here));
        for (var i = 0; i < turns.length(); i++) {
            heading = heading.rotatedBy(angle(turns.charAt(i)));
            var there = here.plus(heading);
            if (!edges.add(edge(here, there))) return false;
            here = there;
        }
        return true;
    }

    private static List<HexCoord> edge(HexCoord a, HexCoord b) {
        var forward = a.getQ() != b.getQ() ? a.getQ() < b.getQ() : a.getR() < b.getR();
        return forward ? List.of(a, b) : List.of(b, a);
    }

    private static HexAngle angle(char turn) {
        return HexAngle.values()["wedsaq".indexOf(turn)];
    }

    private record Path(double value, String steps, int remaining) {}
}
