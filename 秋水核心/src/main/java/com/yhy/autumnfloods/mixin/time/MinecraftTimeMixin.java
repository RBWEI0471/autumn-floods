package com.yhy.autumnfloods.mixin.time;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.time.client.ClientTime;
import net.minecraft.client.Minecraft;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftTimeMixin {
    @Inject(method="tick",at=@At("HEAD"))
    private void autumnfloods$tick(CallbackInfo ci){ClientTime.tick();}
    @WrapOperation(method="tick",at=@At(value="FIELD",target="Lnet/minecraft/client/Minecraft;rightClickDelay:I",opcode=Opcodes.PUTFIELD))
    private void autumnfloods$useDelay(Minecraft mc,int value,Operation<Void> original){original.call(mc,ClientTime.countdown(value));}
}
