package com.yhy.autumnfloods.mixin.time;

import com.yhy.autumnfloods.time.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingTimeMixin implements ActorTimeAccess {
    @Unique private ActorState autumnfloods$actor;
    @Shadow protected abstract int getCurrentSwingDuration();
    public ActorState autumnfloods$actorState() {
        if(autumnfloods$actor==null)autumnfloods$actor=new ActorState((LivingEntity)(Object)this);
        return autumnfloods$actor;
    }
    @Inject(method="travel",at=@At("HEAD"))
    private void autumnfloods$travelStart(Vec3 input,CallbackInfo ci){autumnfloods$actorState().beforeTravel();}
    @Inject(method="travel",at=@At("RETURN"))
    private void autumnfloods$travelEnd(Vec3 input,CallbackInfo ci){autumnfloods$actorState().afterTravel();}
    @Inject(method="updateSwingTime",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$swing(CallbackInfo ci){if(autumnfloods$actorState().slowSwing(getCurrentSwingDuration()))ci.cancel();}
    @Inject(method="swing(Lnet/minecraft/world/InteractionHand;Z)V",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;swingTime:I",opcode=Opcodes.PUTFIELD,shift=At.Shift.AFTER))
    private void autumnfloods$swingReset(InteractionHand hand,boolean update,CallbackInfo ci){autumnfloods$actorState().swingProgress=0;}
    @Inject(method="updatingUsingItem",at=@At("HEAD"),cancellable=true)
    private void autumnfloods$using(CallbackInfo ci){if(autumnfloods$actorState().skipUseTick())ci.cancel();}
    @Inject(method="startUsingItem",at=@At(value="FIELD",target="Lnet/minecraft/world/entity/LivingEntity;useItemRemaining:I",opcode=Opcodes.PUTFIELD,shift=At.Shift.AFTER))
    private void autumnfloods$useReset(InteractionHand hand,CallbackInfo ci){autumnfloods$actorState().useCarry=0;}
}
