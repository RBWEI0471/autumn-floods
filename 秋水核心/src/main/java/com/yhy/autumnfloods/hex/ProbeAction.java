package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.eval.CastResult;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.ResolvedPatternType;
import at.petrak.hexcasting.api.casting.eval.sideeffects.OperatorSideEffect;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.CastingVM;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.casting.mishaps.Mishap;
import at.petrak.hexcasting.common.lib.HexRegistries;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import com.yhy.autumnfloods.mixin.hex.MishapMessageAccess;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.RegisterEvent;
import ram.talia.moreiotas.api.casting.iota.StringIota;

/** 试探：给映像记“已装填”，之后执行的下一个 iota 若出事故则吞掉并压入事故文本，否则压入空。 */
public final class ProbeAction implements Action {
    private static final String KEY = "homo_probe";

    private ProbeAction() {}

    public static void register(RegisterEvent event) {
        event.register(HexRegistries.ACTION, new ResourceLocation("homo", "probe"),
                () -> new ActionRegistryEntry(HexPattern.fromAngles("qqqawwa", HexDir.WEST), new ProbeAction()));
    }

    @Override
    public OperationResult operate(CastingEnvironment env, CastingImage image, SpellContinuation continuation)
            throws Mishap {
        var data = image.getUserData().copy();
        data.putBoolean(KEY, true);
        return new OperationResult(withData(image.withUsedOp(), image.getStack(), data), List.of(), continuation,
                HexEvalSounds.NORMAL_EXECUTE);
    }

    /** 下一个被执行的 iota 在这里结算；标记在它执行前就记在 vm 映像上，试探自己的那次不受影响。 */
    public static CastResult handle(Iota iota, CastingVM vm, CastResult original, SpellContinuation continuation) {
        if (!vm.getImage().getUserData().getBoolean(KEY)) {
            return original;
        }
        if (isFailed(original)) {
            var image = vm.getImage();
            var stack = new java.util.ArrayList<>(image.getStack());
            stack.add(StringIota.makeUnchecked(mishapText(vm, original)));
            // 脚本图案的事故会把返回的续延剥到末尾，这里接回原续延。
            return new CastResult(iota, continuation, withData(image, stack, cleared(image)),
                    List.of(), ResolvedPatternType.EVALUATED, HexEvalSounds.NORMAL_EXECUTE);
        }
        var image = original.getNewData();
        var stack = new java.util.ArrayList<>(image.getStack());
        stack.add(new NullIota());
        return new CastResult(original.getCast(), original.getContinuation(), withData(image, stack, cleared(image)),
                original.getSideEffects(), original.getResolutionType(), original.getSound());
    }

    /** 取事故副作用里的纯文本；事故惩罚随副作用一并丢弃。 */
    private static String mishapText(CastingVM vm, CastResult original) {
        for (OperatorSideEffect effect : original.getSideEffects()) {
            if (effect instanceof OperatorSideEffect.DoMishap doMishap) {
                return ((MishapMessageAccess) doMishap.getMishap())
                        .af$errorMessage(vm.getEnv(), doMishap.getErrorCtx()).getString();
            }
        }
        return "";
    }

    private static boolean isFailed(CastResult result) {
        // 脚本图案出事故时结果类型仍是 EVALUATED，只能从副作用里认。
        if (result.getSideEffects().stream().anyMatch(OperatorSideEffect.DoMishap.class::isInstance)) return true;
        return switch (result.getResolutionType()) {
            case EVALUATED, ESCAPED, UNDONE -> false;
            default -> true;
        };
    }

    private static CompoundTag cleared(CastingImage image) {
        var data = image.getUserData().copy();
        data.remove(KEY);
        return data;
    }

    private static CastingImage withData(CastingImage image, List<Iota> stack, CompoundTag data) {
        return image.copy(stack, image.getParenCount(), image.getParenthesized(), image.getEscapeNext(),
                image.getOpsConsumed(), data);
    }
}
