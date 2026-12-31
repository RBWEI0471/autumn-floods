package com.yhy.autumnfloods.editor.client;

import com.yhy.autumnfloods.editor.EditorSettings;
import net.minecraft.client.Minecraft;

/** 名称列表的三档缩放。倍数乘界面尺寸为整数时像素字才清楚。 */
final class Zoom {
    private static final double[] WANTED = {0.75, 1, 1.25};
    static final int STEPS = WANTED.length - 1;

    private Zoom() {}

    static int index() {
        // 配置范围仍到 4：收窄范围会把旧值 4 改回默认档，而不是落到最大档
        return Math.min(EditorSettings.NAME_SIZE.get() - 1, STEPS);
    }

    /** 当前倍数：三档都能对齐屏幕像素且互不相同时取对齐值，否则用原值。 */
    static float current() {
        var scale = Minecraft.getInstance().getWindow().getGuiScale();
        var aligned = new double[WANTED.length];
        for (var step = 0; step < WANTED.length; step++) {
            aligned[step] = Math.round(WANTED[step] * scale) / scale;
            if (step > 0 && aligned[step] <= aligned[step - 1]) return (float) WANTED[index()];
        }
        return (float) aligned[index()];
    }

    /** 换到第几档（从 0 起），越界时停在两端；返回是否变了。 */
    static boolean choose(int step) {
        var target = Math.max(0, Math.min(step, STEPS));
        if (target == index()) return false;
        EditorSettings.NAME_SIZE.set(target + 1);
        EditorSettings.NAME_SIZE.save();
        return true;
    }
}
