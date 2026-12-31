package com.yhy.autumnfloods.patternsearch;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.Locale;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

/** 搜索打分：连续命中优于拼音，拼音优于跳字命中。 */
final class TextMatch {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MATCH = "me.towdium.jecharacters.utils.Match";
    /** 没装 JECharacters 或调用失败后为 null。 */
    private static Method pinyin = ModList.get().isLoaded("jecharacters") ? find(MATCH) : null;

    private TextMatch() {}

    static int score(String needle, String text) {
        var haystack = text.toLowerCase(Locale.ROOT);
        var length = Math.min(haystack.length(), 500);
        var at = haystack.indexOf(needle);
        if (at >= 0) return 3000 - Math.min(at, 100) * 10 - length;
        if (pinyinContains(haystack, needle)) return 2000 - length;
        var found = 0;
        var gaps = 0;
        var last = -1;
        for (var i = 0; i < haystack.length() && found < needle.length(); i++)
            if (haystack.charAt(i) == needle.charAt(found)) {
                if (last >= 0) gaps += i - last - 1;
                last = i;
                found++;
            }
        return found == needle.length() ? Math.max(1, 1000 - gaps * 10 - length) : 0;
    }

    /** 不对 JECharacters 建编译依赖，反射调用它的匹配；对方改了接口只失去拼音，不能连累搜索。 */
    private static Method find(String className) {
        try {
            var method = Class.forName(className).getMethod("contains", String.class, CharSequence.class);
            if (method.getReturnType() != boolean.class)
                throw new NoSuchMethodException("返回类型不是 boolean：" + method);
            return method;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            warn(exception);
            return null;
        }
    }

    private static boolean pinyinContains(String text, String needle) {
        if (pinyin == null) return false;
        try {
            return (boolean) pinyin.invoke(null, text, needle);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException exception) {
            pinyin = null;
            warn(exception);
            return false;
        }
    }

    /** 两处失败后都不再尝试，所以只记一次。 */
    private static void warn(Throwable cause) {
        LOGGER.warn("拼音搜索可能因 JECharacters 的 {} 与秋水核心的 {} 冲突而失效", MATCH, TextMatch.class.getName(), cause);
    }
}
