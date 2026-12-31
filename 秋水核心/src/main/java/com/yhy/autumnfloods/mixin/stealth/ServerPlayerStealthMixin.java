package com.yhy.autumnfloods.mixin.stealth;

import com.yhy.autumnfloods.stealth.StealthObserver;
import com.yhy.autumnfloods.stealth.StealthService;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Unique;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.OutgoingChatMessage;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerStealthMixin {
    @Unique private StealthObserver.Mark autumnfloods$mark;
    @Unique private boolean autumnfloods$suspended;

    @Inject(method = "isSpectator", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$spectator(CallbackInfoReturnable<Boolean> cir) {
        if (StealthObserver.seesAsSpectator((ServerPlayer) (Object) this)) cir.setReturnValue(true);
    }

    // 隐藏者的死亡可能在别人的运算里结算，旁观回答会让掉落整个跳过。异常抛出时由外层运算恢复标记。
    @Inject(method = "die", at = @At("HEAD"))
    private void autumnfloods$dieAsSelf(DamageSource source, CallbackInfo ci) {
        if (!StealthService.INSTANCE.hiddenFromMobs((ServerPlayer) (Object) this)) return;
        autumnfloods$mark = StealthObserver.suspend();
        autumnfloods$suspended = true;
    }

    @Inject(method = "die", at = @At("RETURN"))
    private void autumnfloods$died(DamageSource source, CallbackInfo ci) {
        if (!autumnfloods$suspended) return;
        autumnfloods$suspended = false;
        StealthObserver.restore(autumnfloods$mark);
        autumnfloods$mark = null;
    }

    @Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$unseen(ServerPlayer viewer, CallbackInfoReturnable<Boolean> cir) {
        if (viewer != (Object) this && StealthService.INSTANCE.deep((ServerPlayer) (Object) this))
            cir.setReturnValue(false);
    }

    // 观察者没有深层玩家的资料，玩家聊天包会让其断线，改发系统消息。
    @Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
    private void autumnfloods$chat(OutgoingChatMessage message, boolean filtered, ChatType.Bound bound, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (message instanceof OutgoingChatMessage.Player player && !player.message().sender().equals(self.getUUID())
                && StealthService.INSTANCE.deepId(player.message().sender())) {
            self.sendSystemMessage(bound.decorate(message.content()));
            ci.cancel();
        }
    }
}
