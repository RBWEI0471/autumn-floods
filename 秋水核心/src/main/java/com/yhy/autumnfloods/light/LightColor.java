package com.yhy.autumnfloods.light;

import java.util.ArrayList;
import java.util.List;

/**
 * 颜色是红 1、绿 2、蓝 4 的组合。一份光只有一种状态：(color, edge)。
 * 纯色 (单色,0)，合色 (黄青品红,0)，修饰 (主色,辅色，两者可同色)，白 (7,0)。
 * n：纯色与修饰指主色份数，合色指成对的份数，白指每色份数。
 */
final class LightColor {
    static final int RED = 1, GREEN = 2, BLUE = 4, YELLOW = 3, CYAN = 6, MAGENTA = 5, WHITE = 7;
    static final double EPS = 1e-6;

    record Atom(int color, int edge, double n) {}

    private LightColor() {}

    /** 红绿蓝各多少。 */
    static double[] rgb(int color, int edge, double n) {
        double[] rgb = new double[3];
        for (int i = 0; i < 3; i++) if ((color & 1 << i) != 0) rgb[i] = n;
        for (int i = 0; i < 3; i++) if ((edge & 1 << i) != 0) rgb[i] += n / 2;
        return rgb;
    }

    /** 相合：三色等份成白光，两色等份成合色，多出的仍是原色。 */
    static List<Atom> combine(double[] rgb) {
        List<Atom> atoms = new ArrayList<>(3);
        double white = Math.min(rgb[0], Math.min(rgb[1], rgb[2]));
        double[] rest = {rgb[0] - white, rgb[1] - white, rgb[2] - white};
        if (white > EPS) atoms.add(new Atom(WHITE, 0, white));
        for (int i = 0; i < 3; i++)
            for (int j = i + 1; j < 3; j++) {
                double pair = Math.min(rest[i], rest[j]);
                if (pair <= EPS) continue;
                atoms.add(new Atom(1 << i | 1 << j, 0, pair));
                rest[i] -= pair;
                rest[j] -= pair;
            }
        atoms.addAll(loose(rest));
        return atoms;
    }

    /** 相辅：整束恰为两色二比一时成修饰光，否则返回 null。 */
    static Atom modify(double[] rgb) {
        for (int major = 0; major < 3; major++)
            for (int minor = 0; minor < 3; minor++) {
                if (major == minor || rgb[3 - major - minor] > EPS || !(rgb[minor] > EPS)) continue;
                if (Math.abs(rgb[major] - 2 * rgb[minor]) <= 1e-6 * rgb[major])
                    return new Atom(1 << major, 1 << minor, rgb[major]);
            }
        return null;
    }

    /** 三原色循环换 step 档（红→绿→蓝→红），合色整体换，白光不变。 */
    static int rotate(int color, int step) {
        int by = Math.floorMod(step, 3);
        return (color << by | color >> 3 - by) & WHITE;
    }

    /** 不结合：三色各走各的。 */
    static List<Atom> loose(double[] rgb) {
        List<Atom> atoms = new ArrayList<>(3);
        for (int i = 0; i < 3; i++) if (rgb[i] > EPS) atoms.add(new Atom(1 << i, 0, rgb[i]));
        return atoms;
    }
}
