package com.yhy.autumnfloods.editor;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * 直接写数据的各种写法（图案名称之外的），以包内 HexParse 实际支持的为准。前缀提示和速查表共用；
 * 服务端逐条用 sample 试解析，写不出 type 类型的不给客户端。
 */
public final class CodeForms {
    /**
     * template 里花括号标出可填的参数。type 为 null 的写法只是排版，总能用。
     * registry 非 null 的是字符串的子选项：插入一对引号后按名称搜这种注册项，选中填入完整 ID。
     * shown 是速查表里的写法，listed 为 false 的不列入速查表（手打仍能解析，有前缀的仍有格式提示）。
     */
    public record Form(String key, String template, @Nullable String registry, String sample, @Nullable String type,
            String example, String shown, boolean listed) {
        /** 给人看的格式。 */
        public String shape() {
            return registry != null ? "\"ID\"" : template.replace("{", "").replace("}", "");
        }
    }

    public static final List<Form> ALL = List.of(
            plain("num", "{0}", "3.5", "hexcasting:double", "3.14", "3.14", true),
            plain("vec", "vec_{x}_{y}_{z}", "vec_1_2_3", "hexcasting:vec3", "vec_1_64_-3", "vec_x_y_z", true),
            plain("str", "\"{文本}\"", "\"a\"", "moreiotas:string", "\"hello world\"", "\"文本\"", true),
            registry("str_item", "item", "\"minecraft:stone\"", "\"minecraft:stone\""),
            registry("str_block", "block", "\"minecraft:dirt\"", "\"minecraft:dirt\""),
            registry("str_entity", "entity", "\"minecraft:pig\"", "\"minecraft:zombie\""),
            plain("true", "true", "true", "hexcasting:boolean", "true", "true", true),
            plain("false", "false", "false", "hexcasting:boolean", "false", "false", true),
            plain("null", "null", "null", "hexcasting:null", "null", "null", true),
            plain("self", "self", "self", "hexcasting:entity", "self", "self", true),
            plain("list", "[{}]", "[1]", "hexcasting:list", "[1, 2, [3]]", "[ ]", true),
            plain("matrix", "mat_{2}_{2}_{1}_{0}_{0}_{1}", "mat_1_1_5", "moreiotas:matrix", "mat_1_3_1_2_3",
                    "mat_行_列_…", true),
            plain("property", "prop_{名称}", "prop_a", "hexcellular:property", "prop_counter", "prop_名称", false),
            plain("my_property", "myprop_{名称}", "myprop_a", "hexcellular:property", "myprop_counter",
                    "myprop_名称", false),
            plain("comment", "comment_{内容}", "comment_a", "hexparse:comment", "comment_todo", "comment_内容", true),
            plain("num_pattern", "num_{5}", "num_5", "hexcasting:pattern", "num_-2.5", "num_数", true),
            plain("mask", "mask_{-v}", "mask_-v", "hexcasting:pattern", "mask_--v-", "mask_-v", false));

    private CodeForms() {}

    private static Form plain(String key, String template, String sample, @Nullable String type, String example,
            String shown, boolean listed) {
        return new Form(key, template, null, sample, type, example, shown, listed);
    }

    private static Form registry(String key, String registry, String sample, String example) {
        return new Form(key, "\"{}\"", registry, sample, "moreiotas:string", example, example, true);
    }
}
