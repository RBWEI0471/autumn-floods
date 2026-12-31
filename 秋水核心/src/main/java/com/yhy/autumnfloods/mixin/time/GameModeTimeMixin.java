package com.yhy.autumnfloods.mixin.time;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.time.TimeState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(ServerPlayerGameMode.class)
public abstract class GameModeTimeMixin {
    @Shadow protected ServerPlayer player;
    @WrapOperation(method="tick",at=@At(value="FIELD",target="Lnet/minecraft/server/level/ServerPlayerGameMode;gameTicks:I",opcode=Opcodes.PUTFIELD))
    private void autumnfloods$mining(ServerPlayerGameMode mode,int value,Operation<Void> original){original.call(mode,value-1+TimeState.counterStep(player));}
}
