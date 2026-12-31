package com.yhy.autumnfloods.mixin.wisp;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 咒灵粒子的数量和散布随媒质增长且无上限：922 京时尾迹循环卡死客户端、本体粒子散开近千格。
// 只限制这两个显示方法读到的媒质量，咒灵实际媒质不变；阈值以下读数不变，外观与原版一致。
@Mixin(targets = "ram.talia.hexal.common.entities.BaseWisp", remap = false)
abstract class WispParticleMixin {
    // 尾迹半径 ceil(cbrt(媒质/1e4)/10)，不超过 2.7e8 时为 3（每格位移 324 个粒子），1e8 起封顶。
    private static final long TRAIL_MEDIA_CAP = 100_000_000L;
    // 本体散布 cbrt(媒质/1e4)/100，1e9 时约 0.46 格。
    private static final long SPREAD_MEDIA_CAP = 1_000_000_000L;

    @ModifyExpressionValue(method = "playTrailParticles(Lat/petrak/hexcasting/api/pigment/FrozenPigment;)V",
            at = @At(value = "INVOKE", target = "Lram/talia/hexal/common/entities/BaseWisp;getMedia()J"))
    private long autumnfloods$capTrailMedia(long media) {
        return Math.min(media, TRAIL_MEDIA_CAP);
    }

    @ModifyExpressionValue(method = "playWispParticles(Lat/petrak/hexcasting/api/pigment/FrozenPigment;)V",
            at = @At(value = "INVOKE", target = "Lram/talia/hexal/common/entities/BaseWisp;getMedia()J"))
    private long autumnfloods$capSpreadMedia(long media) {
        return Math.min(media, SPREAD_MEDIA_CAP);
    }
}
