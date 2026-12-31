package com.yhy.autumnfloods.addonbook;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** 收录附属手册页的判断规则，只用字符串。 */
public final class AddonRules {
    /** 秋水手册自己的条目、分类所在命名空间；收录条目沿用咒法学手册的命名空间。 */
    public static final String OWN = "patchouli";
    public static final String HEX = "hexcasting";
    /** 咒法学本体与整合包自带附属，它们的条目不收录。 */
    private static final Set<String> SKIPPED = Set.of(HEX, "caduceus", "hexal", "hexcellular", "hexflow",
            "hexoverpowered", "hexparse", "ioticblocks", "moreiotas");

    private AddonRules() {}

    /**
     * 条目归属的附属模组 ID。files 是含有该条目文件的各模组 JAR 的模组 ID；
     * 本体或自带附属也有这份文件（即改写原有页面），或没有 JAR 含它（资源包、KubeJS），返回 null。
     */
    public static String owner(List<? extends Collection<String>> files) {
        for (var mods : files)
            for (var mod : mods)
                if (SKIPPED.contains(mod)) return null;
        for (var mods : files)
            for (var mod : mods)
                return mod;
        return null;
    }

    /** 收录页里不写命名空间的链接：先认收录的页，否则保持原样（即秋水自己的页）。 */
    public static String link(String target, Predicate<String> inBook) {
        var hash = target.indexOf('#');
        var path = hash < 0 ? target : target.substring(0, hash);
        if (path.contains(":") || !inBook.test(HEX + ":" + path)) return target;
        return HEX + ":" + target;
    }

    /** 秋水手册里找不到时，到咒法学手册里找的 ID（不带锚点）。 */
    public static String hexTarget(String target) {
        var hash = target.indexOf('#');
        var path = hash < 0 ? target : target.substring(0, hash);
        if (!path.contains(":")) return HEX + ":" + path;
        return path.startsWith(OWN + ":") ? HEX + path.substring(OWN.length()) : path;
    }
}
