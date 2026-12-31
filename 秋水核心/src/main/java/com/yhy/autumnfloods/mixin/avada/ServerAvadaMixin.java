package com.yhy.autumnfloods.mixin.avada;

import com.yhy.autumnfloods.avada.AvadaAccess;
import com.yhy.autumnfloods.avada.AvadaQueue;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
abstract class ServerAvadaMixin implements AvadaAccess.Server {
    @Unique private AvadaQueue autumnfloods$avada;

    @Override
    public AvadaQueue autumnfloods$avadaQueue() {
        if (autumnfloods$avada == null) autumnfloods$avada = new AvadaQueue((MinecraftServer) (Object) this);
        return autumnfloods$avada;
    }

    @Inject(method = "tickServer", at = @At("TAIL"))
    private void autumnfloods$avadaTick(CallbackInfo ci) {
        if (autumnfloods$avada != null) autumnfloods$avada.drain();
    }
}
