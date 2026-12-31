package com.yhy.autumnfloods.chaos;

import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.ContinuationIota;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** 卡厄斯之策略产出的跳转：仍是跳转 iota，但在栈上限里记 -1024。 */
public final class ChaosIota extends ContinuationIota {
    public static final String TAG = "autumnfloods:chaos";

    public ChaosIota(SpellContinuation continuation) {
        super(continuation);
    }

    @Override
    public int size() {
        return -1024;
    }

    @Override
    public Tag serialize() {
        CompoundTag tag = (CompoundTag) super.serialize();
        tag.putBoolean(TAG, true);
        return tag;
    }
}
