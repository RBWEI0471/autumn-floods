package com.yhy.autumnfloods.silence;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;

public final class SilenceService {
    public static final SilenceService INSTANCE = new SilenceService();
    private SilenceService() {}

    /** 让本次施法环境里待播和之后的施法音效都不响。须在图案执行体里直接调用。 */
    public void silence(CastingEnvironment env) {
        ((SilentEnv) env).autumnfloods$silence();
    }

    public boolean isSilent(CastingEnvironment env) {
        return ((SilentEnv) env).autumnfloods$silent();
    }
}
