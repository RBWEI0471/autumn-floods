package com.yhy.autumnfloods.patternsearch;

import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import vazkii.patchouli.common.book.Book;

/** 把手册正文的 $() 记号换成带样式的文本；链接、悬浮提示之类的记号丢弃。 */
final class ManualText {
    private static final Pattern TOKEN = Pattern.compile("\\$\\(([^)]*)\\)");

    private ManualText() {}

    static Component render(Book book, String key, Style base) {
        var text = Component.translatable(key).getString();
        // 书自带的宏（含 /$ 之类的简写）先按书的定义展开
        for (var pass = 0; pass < 4; pass++)
            for (var macro : book.macros.entrySet())
                text = text.replace(macro.getKey(), macro.getValue());
        var result = Component.empty();
        var style = base;
        var matcher = TOKEN.matcher(text);
        var from = 0;
        while (matcher.find()) {
            append(result, text.substring(from, matcher.start()), style);
            from = matcher.end();
            var token = matcher.group(1);
            if (token.isEmpty()) style = base;
            else if (token.equals("br")) append(result, "\n", style);
            else if (token.equals("br2") || token.equals("2br") || token.equals("p")) append(result, "\n\n", style);
            else if (token.matches("li\\d?")) append(result, "\n • ", style);
            else if (token.startsWith("#")) style = color(style, token.substring(1));
            else if (token.startsWith("k:")) append(result, key(token.substring(2)), style);
            else if (token.length() == 1) {
                var format = ChatFormatting.getByCode(token.charAt(0));
                if (format != null) style = style.applyFormat(format);
            }
        }
        append(result, text.substring(from), style);
        return result;
    }

    private static void append(MutableComponent target, String text, Style style) {
        if (!text.isEmpty()) target.append(Component.literal(text).withStyle(style));
    }

    private static Style color(Style style, String hex) {
        if (hex.length() == 3)
            hex = "" + hex.charAt(0) + hex.charAt(0) + hex.charAt(1) + hex.charAt(1) + hex.charAt(2) + hex.charAt(2);
        return hex.matches("[0-9a-fA-F]{6}") ? style.withColor(TextColor.fromRgb(Integer.parseInt(hex, 16))) : style;
    }

    private static String key(String name) {
        for (var mapping : Minecraft.getInstance().options.keyMappings)
            if (mapping.getName().equals(name) || mapping.getName().equals("key." + name))
                return mapping.getTranslatedKeyMessage().getString();
        return "N/A";
    }
}
