package com.yhy.autumnfloods.editor.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * 中文提示的折行。原版 Font.split 优先在空格处断，夹着英文词的中文句子会被空格拖出怪断点；
 * 这里按像素宽度逐字排，中文任意字之间都能断，连续的字母数字（iota、Ctrl+C）不拆开，
 * 逗号句号等标点不放行首。只处理纯文字，不保留样式。
 */
final class Wrap {
    private static final String NOT_AT_START = "，。、；：！？）】」』》”’…—,.;:!?)]}%";

    private Wrap() {}

    static List<FormattedCharSequence> split(Font font, Component text, int width) {
        return lines(font, text.getString(), width, 0).stream()
                .map(line -> Component.literal(line).getVisualOrderText()).toList();
    }

    private static boolean joined(int c) {
        return c < 128 && (Character.isLetterOrDigit(c) || "_.+-:#/".indexOf(c) >= 0);
    }

    /** 把 text 排进 width 像素宽的行；第一行用满 width，续行缩进 indent 像素（悬挂缩进）。 */
    static List<String> lines(Font font, String text, int width, int indent) {
        var units = new ArrayList<String>();
        for (var i = 0; i < text.length(); ) {
            var c = text.codePointAt(i);
            var end = i + Character.charCount(c);
            if (joined(c) && c != '/') {
                while (end < text.length() && joined(text.codePointAt(end)) && text.charAt(end) != '/')
                    end += Character.charCount(text.codePointAt(end));
            }
            if (c != '\n') units.add(text.substring(i, end));
            i = end;
        }
        var result = new ArrayList<String>();
        var line = new StringBuilder();
        var used = 0;
        var room = width;
        for (var unit : units) {
            var space = unit.equals(" ");
            var wide = font.width(unit);
            if (space) {
                // 行首不放空格
                if (line.length() > 0) {
                    line.append(' ');
                    used += wide;
                }
                continue;
            }
            if (used + wide > room && line.length() > 0 && NOT_AT_START.indexOf(unit.charAt(0)) < 0) {
                result.add(line.toString().stripTrailing());
                line.setLength(0);
                used = 0;
                room = Math.max(20, width - indent);
            }
            // 单个词比一行还宽时才在词中硬断
            if (wide > room && unit.length() > 1) {
                for (var i = 0; i < unit.length(); i++) {
                    var one = String.valueOf(unit.charAt(i));
                    if (used + font.width(one) > room && line.length() > 0) {
                        result.add(line.toString());
                        line.setLength(0);
                        used = 0;
                        room = Math.max(20, width - indent);
                    }
                    line.append(one);
                    used += font.width(one);
                }
                continue;
            }
            line.append(unit);
            used += wide;
        }
        if (line.length() > 0) result.add(line.toString().stripTrailing());
        return result;
    }
}
