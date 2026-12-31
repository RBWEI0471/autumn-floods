package com.yhy.autumnfloods.mixin.ascend;

import com.yhy.autumnfloods.ascend.AscendService;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SynchedEntityData.class)
abstract class SynchedDataAscendMixin {
    @Shadow @Final private Entity entity;

    @Shadow public abstract <T> T get(EntityDataAccessor<T> key);

    // setHealth、治疗和直接改同步数据都落在这里。生命值已归零时放行死亡流程里的救回。
    @Inject(method = "set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;Z)V",
            at = @At("HEAD"), cancellable = true)
    private <T> void autumnfloods$lockHealth(EntityDataAccessor<T> key, T value, boolean force, CallbackInfo ci) {
        if ((Object) key != LivingAscendAccess.autumnfloods$healthSlot()) return;
        AscendService ascend = AscendService.INSTANCE;
        if (ascend.locked(entity) && !ascend.isDamaging(entity) && (Float) get(key) > 0) ci.cancel();
    }
}
