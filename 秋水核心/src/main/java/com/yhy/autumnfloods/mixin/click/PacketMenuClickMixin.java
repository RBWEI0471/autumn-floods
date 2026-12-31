package com.yhy.autumnfloods.mixin.click;

import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.yhy.autumnfloods.click.ClickService;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class PacketMenuClickMixin {
    @WrapOperation(method = {"handleContainerClick", "handleContainerButtonClick", "handlePlaceRecipe", "handleSetBeaconPacket"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AbstractContainerMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean af$remoteMenu(AbstractContainerMenu menu, Player player, Operation<Boolean> original) {
        return ClickService.INSTANCE.stillValid(menu, player, () -> original.call(menu, player));
    }

    @WrapOperation(method = "handleRenameItem",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/AnvilMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean af$remoteAnvil(AnvilMenu menu, Player player, Operation<Boolean> original) {
        return ClickService.INSTANCE.stillValid(menu, player, () -> original.call(menu, player));
    }

    @WrapOperation(method = "handleSelectTrade",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/MerchantMenu;stillValid(Lnet/minecraft/world/entity/player/Player;)Z"))
    private boolean af$remoteTradeSelect(MerchantMenu menu, Player player, Operation<Boolean> original) {
        return ClickService.INSTANCE.stillValid(menu, player, () -> original.call(menu, player));
    }
}
