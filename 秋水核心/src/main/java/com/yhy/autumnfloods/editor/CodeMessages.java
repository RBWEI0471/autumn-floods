package com.yhy.autumnfloods.editor;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

/** 代码视图的两种回应。 */
public final class CodeMessages {
    /**
     * 打开代码视图的回应。error 非空时打不开；kept 是「保留#n」记号到原标签，
     * codes 是动作 id 到代码写法，供补全和认词；forms 的键是当前能用的数据写法（{@link CodeForms}）。
     */
    public record Document(int id, int sequence, String text, boolean writable, CompoundTag kept, CompoundTag codes,
            CompoundTag forms, @Nullable Component error) {}

    /** 可向服务端取的当前值。 */
    public enum Source {
        FEET, EYES, TARGET, HELD
    }

    /** 取当前值的回应：text 是可直接写入代码的写法；取不到时 error 非空。 */
    public record Value(int sequence, String text, @Nullable Component error) {}

    /**
     * 写回或试解析的回应。error 为空即通过；start 到 end 是出错处，-1 表示与位置无关；
     * check 表示这是试解析，什么都没写；notice 是写回成功时要附带说明的事。
     */
    public record Result(int id, int sequence, boolean check, @Nullable Component error, int start, int end,
            @Nullable Component notice) {}

    private CodeMessages() {}
}
