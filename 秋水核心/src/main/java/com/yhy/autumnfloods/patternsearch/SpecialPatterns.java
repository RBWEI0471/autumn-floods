package com.yhy.autumnfloods.patternsearch;

import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import org.jetbrains.annotations.Nullable;

/**
 * 簿记员与手画数字。服务端的特殊处理器要求施法环境，客户端建不出来，
 * 这里按同样的规则另认一遍，只用于显示名称与说明。
 */
public final class SpecialPatterns {
    /** argument 是填进名称翻译里的内容。 */
    public record Match(String id, String argument) {}

    private SpecialPatterns() {}

    public static @Nullable Match match(HexPattern pattern) {
        var signature = pattern.anglesSignature();
        if (signature.startsWith("aqaa") || signature.startsWith("dedd")) {
            var value = number(signature.substring(4));
            return new Match("hexcasting:number", format(signature.startsWith("dedd") ? -value : value));
        }
        var mask = mask(signature);
        return mask == null ? null : new Match("hexcasting:mask", mask);
    }

    /** 数值的写法与咒法学一致。 */
    static String format(double value) {
        return Action.Companion.getDOUBLE_FORMATTER().format(value);
    }

    private static double number(String steps) {
        var value = 0d;
        for (var step : steps.toCharArray())
            value = switch (step) {
                case 'w' -> value + 1;
                case 'q' -> value + 5;
                case 'e' -> value + 10;
                case 'a' -> value * 2;
                case 'd' -> value / 2;
                default -> value;
            };
        return value;
    }

    /** 簿记员：平走保留，下折一次再回来丢弃。 */
    private static @Nullable String mask(String signature) {
        var result = new StringBuilder();
        var low = signature.startsWith("a");
        result.append(low ? 'v' : '-');
        for (var i = low ? 1 : 0; i < signature.length(); i++) {
            var turn = signature.charAt(i);
            if (turn == (low ? 'e' : 'w')) {
                result.append('-');
                low = false;
            } else if (turn == (low ? 'd' : 'e') && i + 1 < signature.length() && signature.charAt(i + 1) == 'a') {
                result.append('v');
                low = true;
                i++;
            } else return null;
        }
        return result.toString();
    }
}
