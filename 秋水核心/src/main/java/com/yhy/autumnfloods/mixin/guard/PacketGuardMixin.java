package com.yhy.autumnfloods.mixin.guard;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.guard.GuardService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PacketGuardMixin {
    @WrapOperation(method="handleUseItem",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayerGameMode;useItem(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult af$guardUse(ServerPlayerGameMode mode,ServerPlayer player,Level level,ItemStack item,InteractionHand hand,Operation<InteractionResult> original) {
        return GuardService.useItem(player,level,hand,()->original.call(mode,player,level,item,hand));
    }
    @WrapOperation(method="handleUseItemOn",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerPlayerGameMode;useItemOn(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/phys/BlockHitResult;)Lnet/minecraft/world/InteractionResult;"))
    private InteractionResult af$guardUseOn(ServerPlayerGameMode mode,ServerPlayer player,Level level,ItemStack item,InteractionHand hand,BlockHitResult hit,Operation<InteractionResult> original) {
        return GuardService.useItem(player,level,hand,()->original.call(mode,player,level,item,hand,hit));
    }
}
