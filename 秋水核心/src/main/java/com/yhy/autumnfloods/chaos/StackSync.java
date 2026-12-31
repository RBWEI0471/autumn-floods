package com.yhy.autumnfloods.chaos;

import at.petrak.hexcasting.api.casting.iota.GarbageIota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

/** 扩栈后的栈保存与客户端同步。 */
public final class StackSync {
    // 客户端自定义数据包上限 1 MiB，栈预览只占一半，余量留给同包的图案记录和渡鸦之思。
    private static final int PREVIEW_BYTES = 512 * 1024;
    private static final ThreadLocal<Integer> WHOLE_STACK = ThreadLocal.withInitial(() -> 0);

    private StackSync() {}

    /** 整栈按总量放行时，其中单个大列表不能再按 1024 单独判超限。 */
    public static <T> T asWholeStack(Supplier<T> serialization) {
        WHOLE_STACK.set(WHOLE_STACK.get() + 1);
        try {
            return serialization.get();
        } finally {
            WHOLE_STACK.set(WHOLE_STACK.get() - 1);
        }
    }

    public static boolean inWholeStack() {
        return WHOLE_STACK.get() > 0;
    }

    /** 只保留从栈顶起放得进数据包的部分；客户端只用它显示。 */
    public static List<CompoundTag> preview(List<CompoundTag> stack) {
        int bytes = 0;
        int from = stack.size();
        while (from > 0) {
            bytes += size(stack.get(from - 1));
            if (bytes > PREVIEW_BYTES) break;
            from--;
        }
        if (from == 0) return stack;
        if (from == stack.size()) return List.of(IotaType.serialize(new GarbageIota()));
        return List.copyOf(stack.subList(from, stack.size()));
    }

    private static int size(CompoundTag tag) {
        var counter = new DataOutputStream(OutputStream.nullOutputStream());
        try {
            NbtIo.write(tag, counter);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return counter.size();
    }
}
