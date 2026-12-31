package com.yhy.autumnfloods.chaos;

import at.petrak.hexcasting.api.casting.eval.vm.SpellContinuation;
import at.petrak.hexcasting.api.casting.iota.Iota;

public final class ChaosService {
    public static final ChaosService INSTANCE = new ChaosService();

    private ChaosService() {}

    public Iota jump(SpellContinuation continuation) {
        return new ChaosIota(continuation);
    }
}
