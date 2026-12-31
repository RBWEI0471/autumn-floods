package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.TimeHooks;
import java.util.function.BooleanSupplier;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.ForgeEventFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ForgeEventFactory.class,remap=false)
public abstract class ForgeTimeMixin {
    @Inject(method={"onPreLevelTick","onPostLevelTick"},at=@At("HEAD"),cancellable=true,require=2)
    private static void autumnfloods$levelEvent(Level level,BooleanSupplier time,CallbackInfo ci){if(TimeHooks.stopped(level))ci.cancel();}
}
