package com.yhy.autumnfloods.editor;

import net.minecraftforge.common.ForgeConfigSpec;

/** 编辑器记在客户端的个人设置（config/autumnfloods-client.toml）。 */
public final class EditorSettings {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue NAME_SIZE;

    static {
        var builder = new ForgeConfigSpec.Builder();
        NAME_SIZE = builder.comment("代码编辑器名称列表与代码视图共用的字号档位，1 到 3；旧值 4 按 3").defineInRange("nameListSize", 2, 1, 4);
        SPEC = builder.build();
    }

    private EditorSettings() {}
}
