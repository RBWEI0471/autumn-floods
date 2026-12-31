package com.yhy.autumnfloods.mixin.time;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ServerLevel.class)
public interface ServerLevelTimeAccess {
    @Invoker("runBlockEvents") void autumnfloods$runBlockEvents();
}
