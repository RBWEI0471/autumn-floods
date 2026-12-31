package com.yhy.autumnfloods.media;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;

/** 不动用生命的媒质读取与支付：启迪后的玩家也只算、只扣物品里的媒质。 */
public final class MediaService {
    public static final MediaService INSTANCE = new MediaService();
    private boolean noOvercast;

    private MediaService() {}

    /** 当前不过度施法能支付的媒质，上限约 21 亿。 */
    public long available(CastingEnvironment env) {
        return Integer.MAX_VALUE - extract(env, Integer.MAX_VALUE, true);
    }

    /** 扣费，返回付不起的部分。 */
    public long pay(CastingEnvironment env, long cost) {
        return extract(env, cost, false);
    }

    /** 供 Mixin 判断当前这次抽取能否过度施法。 */
    public boolean overcastAllowed(boolean allowed) {
        return allowed && !noOvercast;
    }

    private long extract(CastingEnvironment env, long cost, boolean simulate) {
        noOvercast = true;
        try {
            return env.extractMedia(cost, simulate);
        } finally {
            noOvercast = false;
        }
    }
}
