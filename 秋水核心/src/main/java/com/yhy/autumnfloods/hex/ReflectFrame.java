package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.SpellList;
import at.petrak.hexcasting.api.casting.eval.CastResult;
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.eval.vm.ContinuationFrame;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.utils.HexUtils;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes;
import java.util.List;
import kotlin.Pair;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/** 反省之后的列表剩余部分：非图案 iota 按被深思处理，列表内容本身不改。 */
public record ReflectFrame(SpellList list, boolean isMetacasting) implements ContinuationFrame {
    public static final ContinuationFrame.Type<ReflectFrame> TYPE = (tag, world) -> new ReflectFrame(
            HexIotaTypes.LIST.deserialize(tag.getList("patterns", Tag.TAG_COMPOUND), world).getList(),
            tag.getBoolean("isMetacasting"));

    @Override
    public CastResult evaluate(SpellContinuation continuation, ServerLevel level, CastingVM harness) {
        if (!list.getNonEmpty()) {
            return new CastResult(new ListIota(list), continuation, null, List.of(), ResolvedPatternType.EVALUATED,
                    HexEvalSounds.HERMES);
        }
        Iota iota = list.getCar();
        var rest = list.getCdr().getNonEmpty()
                ? continuation.pushFrame(new ReflectFrame(list.getCdr(), isMetacasting)) : continuation;
        CastingImage image = harness.getImage();
        if (!(iota instanceof PatternIota) && image.getParenCount() == 0 && !image.getEscapeNext()) {
            harness.setImage(image.copy(image.getStack(), 0, image.getParenthesized(), true, image.getOpsConsumed(),
                    image.getUserData()));
        }
        var result = harness.executeInner(iota, level, rest);
        boolean failed = result.getSound() == HexEvalSounds.MISHAP;
        var data = result.getNewData();
        // 原版按栈顶是否为 FrameEvaluate 决定元运行事故时清转义，这里补上
        if (failed && isMetacasting && data == null && list.getCdr().getNonEmpty() && iota instanceof PatternIota) {
            data = harness.getImage().withResetEscape();
        }
        return new CastResult(result.getCast(), result.getContinuation(), data, result.getSideEffects(),
                result.getResolutionType(), isMetacasting && !failed ? HexEvalSounds.HERMES : result.getSound());
    }

    @Override
    public Pair<Boolean, List<Iota>> breakDownwards(List<? extends Iota> stack) {
        return new Pair<>(false, List.copyOf(stack));
    }

    @Override
    public CompoundTag serializeToNBT() {
        var tag = new CompoundTag();
        tag.put("patterns", HexUtils.serializeToNBT(list));
        tag.putBoolean("isMetacasting", isMetacasting);
        return tag;
    }

    @Override
    public int size() {
        return list.size();
    }

    @Override
    public ContinuationFrame.Type<?> getType() {
        return TYPE;
    }
}
