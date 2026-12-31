package com.yhy.autumnfloods.mixin.silence;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import com.yhy.autumnfloods.silence.SilentEnv;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = CastingEnvironment.class, remap = false)
abstract class EnvironmentSilenceMixin implements SilentEnv {
    @Unique private boolean autumnfloods$isSilent;
    @Unique private final List<Runnable> autumnfloods$sounds = new ArrayList<>();

    @Override public boolean autumnfloods$silent() { return autumnfloods$isSilent; }
    @Override public void autumnfloods$silence() { autumnfloods$isSilent = true; }
    @Override public void autumnfloods$defer(Runnable sound) { autumnfloods$sounds.add(sound); }

    @Override
    public void autumnfloods$flush(boolean play) {
        if (play) autumnfloods$sounds.forEach(Runnable::run);
        autumnfloods$sounds.clear();
    }
}
