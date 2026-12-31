package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.*;
import dev.latvian.mods.kubejs.util.ScheduledEvents;
import dev.latvian.mods.kubejs.server.ScheduledServerEvent;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ScheduledServerEvent.class,remap=false)
public abstract class ScheduledServerTimeMixin {
    @Inject(method="make",at=@At("RETURN"))
    private static void autumnfloods$make(MinecraftServer server,CallbackInfoReturnable<ScheduledEvents> cir){
        ScheduledEvents events=cir.getReturnValue();
        ((ScheduledTimeAccess)events).autumnfloods$clockOwner(server);
        events.tickAll(TimeState.rawServerTime(server));
    }
}
