package com.yhy.autumnfloods.mixin.wisp;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

// 吞噬咒灵的返还量原为 19 * 媒质 / 20（long），媒质超过约 4.85e17 时乘法溢出。
// 换成 19 * (媒质 / 20)：媒质读出来先除以 20，再把后面的除数 20 换成 1。
@Mixin(targets = "ram.talia.hexal.common.casting.actions.spells.great.OpConsumeWisp$Spell", remap = false)
abstract class ConsumeWispMixin {
    private static final String CAST = "cast(Lat/petrak/hexcasting/api/casting/eval/CastingEnvironment;)V";

    @ModifyExpressionValue(method = CAST, require = 3,
            at = @At(value = "INVOKE", target = "Lram/talia/hexal/common/entities/IMediaEntity;getMedia()J"))
    private long autumnfloods$divideFirst(long media) {
        return media / 20L;
    }

    @ModifyConstant(method = CAST, require = 3, constant = @Constant(intValue = 20))
    private int autumnfloods$divisorDone(int divisor) {
        return 1;
    }

    // 其他环境累加已有的待返还量，溢出为负时饱和到上限。
    @ModifyArg(method = CAST, index = 0, at = @At(value = "INVOKE",
            target = "Lram/talia/hexal/common/casting/actions/spells/great/OpConsumeWisp$Spell$ExtractMediaHook;setConsumedMedia(J)V"))
    private long autumnfloods$saturate(long sum) {
        return sum < 0 ? Long.MAX_VALUE : sum;
    }
}
