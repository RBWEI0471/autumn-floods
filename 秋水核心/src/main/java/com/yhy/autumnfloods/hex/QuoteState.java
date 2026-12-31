package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import java.util.List;
import net.minecraft.nbt.CompoundTag;

public final class QuoteState {
    // 沿用 HexThings 保存的咒法映像和深度。
    private static final String PREVIOUS = "hexthings_prev";
    private static final String DEPTH = "hexthings_depth";

    private QuoteState() {}

    public static CastingImage unquote(CastingImage image) {
        CompoundTag data = image.getUserData().copy();
        data.put(PREVIOUS, image.serializeToNbt());
        data.putInt(DEPTH, depth(image.getUserData()) + 1);
        return image.copy(List.of(), 0, List.of(), false, image.getOpsConsumed(), data);
    }

    public static CompoundTag savedQuote(CastingImage image) {
        return image.getUserData().getCompound(PREVIOUS);
    }

    public static boolean isPending(CastingImage image) {
        return hasPrevious(image.getUserData());
    }

    private static boolean hasPrevious(CompoundTag data) {
        return data.contains(PREVIOUS);
    }

    public static int depth(CompoundTag data) {
        return hasPrevious(data) ? data.getInt(DEPTH) : 0;
    }
}
