package com.yhy.autumnfloods.mixin.time;
import com.yhy.autumnfloods.time.*;
import dev.latvian.mods.kubejs.util.ScheduledEvents;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value=ScheduledEvents.class,remap=false)
public abstract class ScheduledTimeMixin implements ScheduledTimeAccess {
    @Unique private MinecraftServer autumnfloods$clockOwner;
    public void autumnfloods$clockOwner(MinecraftServer server){autumnfloods$clockOwner=server;}
    @ModifyVariable(method="tickAll",at=@At("HEAD"),argsOnly=true)
    private long autumnfloods$clock(long value){return autumnfloods$clockOwner==null?value:TimeState.rawServerTime(autumnfloods$clockOwner);}
}
