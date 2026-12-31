package com.yhy.autumnfloods.hex;

import at.petrak.hexcasting.api.casting.ActionRegistryEntry;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.OperationResult;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import at.petrak.hexcasting.api.casting.math.HexDir;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.common.lib.HexRegistries;
import at.petrak.hexcasting.common.lib.hex.HexEvalSounds;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.RegisterEvent;

/**
 * 反省：列表运行到它后，本列表剩余的非图案 iota 直接压栈。
 * 图案本身什么都不做，效果由 FrameEvaluateMixin 把本列表剩余部分换成 {@link ReflectFrame}。
 */
public final class ReflectAction implements Action {
    private static final HexPattern PATTERN = HexPattern.fromAngles("qqqawwq", HexDir.WEST);

    private ReflectAction() {}

    public static void register(RegisterEvent event) {
        event.register(HexRegistries.ACTION, new ResourceLocation("homo", "reflect"),
                () -> new ActionRegistryEntry(PATTERN, new ReflectAction()));
        event.register(HexRegistries.CONTINUATION_TYPE, new ResourceLocation("homo", "reflect_evaluate"),
                () -> ReflectFrame.TYPE);
    }

    public static boolean is(Iota iota) {
        return iota instanceof PatternIota pattern
                && pattern.getPattern().anglesSignature().equals(PATTERN.anglesSignature());
    }

    @Override
    public OperationResult operate(CastingEnvironment env, CastingImage image, SpellContinuation continuation) {
        return new OperationResult(image.withUsedOp(), List.of(), continuation, HexEvalSounds.NORMAL_EXECUTE);
    }
}
