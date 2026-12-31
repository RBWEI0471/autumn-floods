package com.yhy.autumnfloods.mixin.avada;

import com.yhy.autumnfloods.avada.AvadaAccess;
import com.yhy.autumnfloods.avada.AvadaQueue;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityAvadaMixin implements AvadaAccess.EntityActions {
    @Shadow private boolean invulnerable;
    @Shadow(remap = false) private CompoundTag persistentData;

    @Inject(method = "spawnAtLocation(Lnet/minecraft/world/item/ItemStack;F)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("RETURN"))
    private void autumnfloods$avadaOwnDrop(ItemStack stack, float height, CallbackInfoReturnable<ItemEntity> cir) {
        if (cir.getReturnValue() != null && (Object) this instanceof LivingEntity living) AvadaQueue.recordDrop(living, false);
    }

    @Override
    public void autumnfloods$avadaClearInvulnerability() {
        invulnerable = false;
    }

    @Override
    public CompoundTag autumnfloods$avadaPersistentData() {
        return persistentData;
    }
}
