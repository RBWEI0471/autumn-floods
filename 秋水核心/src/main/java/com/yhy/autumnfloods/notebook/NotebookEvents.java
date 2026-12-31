package com.yhy.autumnfloods.notebook;

import at.petrak.hexcasting.api.addldata.ADIotaHolder;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.common.lib.HexItems;
import at.petrak.hexcasting.forge.cap.HexCapabilities;
import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class NotebookEvents {
    private static final ResourceLocation CAPABILITY = new ResourceLocation(AutumnFloods.ID, "notebook_iota");

    private NotebookEvents() {}

    @SubscribeEvent
    public static void attach(AttachCapabilitiesEvent<ItemStack> event) {
        var stack = event.getObject();
        if (!BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().equals("patchouli:guide_book")) return;
        // 书目标签在能力挂载之后才写入，取用时再判断；咒法学原版手册不给能力。
        event.addCapability(CAPABILITY, new ICapabilityProvider() {
            private final LazyOptional<ADIotaHolder> holder =
                    LazyOptional.of(() -> pages(stack));

            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
                return capability == HexCapabilities.IOTA && NotebookService.INSTANCE.isNotebook(stack)
                        ? holder.cast() : LazyOptional.empty();
            }
        });
    }

    /** 读写照法术书的书页标签。不用咒法学的物品包装，它要求物品本身是 IotaHolderItem。 */
    private static ADIotaHolder pages(ItemStack stack) {
        return new ADIotaHolder() {
            @Override public CompoundTag readIotaTag() { return HexItems.SPELLBOOK.readIotaTag(stack); }
            @Override public boolean writeable() { return true; }
            @Override public boolean writeIota(Iota iota, boolean simulate) {
                if (!simulate) HexItems.SPELLBOOK.writeDatum(stack, iota);
                return true;
            }
        };
    }

    /** 副手右击不翻开手册。只拦物品使用，方块交互照常。 */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void use(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.OFF_HAND || !NotebookService.INSTANCE.isNotebook(event.getItemStack())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.PASS);
    }
}
