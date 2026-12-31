package com.yhy.autumnfloods.circle;

import at.petrak.hexcasting.api.addldata.ADIotaHolder;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import gay.object.ioticblocks.api.IoticBlocksAPI;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class CircleRegistry {
    public static final String NAMESPACE = "autumnfloodspedestal";
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, NAMESPACE);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, NAMESPACE);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, NAMESPACE);
    public static final RegistryObject<PedestalBlock> PEDESTAL = BLOCKS.register("pedestal", PedestalBlock::new);
    public static final RegistryObject<SlateJarBlock> JAR = BLOCKS.register("slate_jar", SlateJarBlock::new);
    public static final RegistryObject<Item> PEDESTAL_ITEM = ITEMS.register("pedestal", () -> new KubeItem(PEDESTAL.get()));
    public static final RegistryObject<Item> JAR_ITEM = ITEMS.register("slate_jar", () -> new KubeItem(JAR.get()));
    public static final RegistryObject<BlockEntityType<PedestalBlockEntity>> PEDESTAL_ENTITY = ENTITIES.register("pedestal",
            () -> BlockEntityType.Builder.of(PedestalBlockEntity::new, PEDESTAL.get()).build(null));
    public static final RegistryObject<BlockEntityType<SlateJarBlockEntity>> JAR_ENTITY = ENTITIES.register("slate_jar",
            () -> BlockEntityType.Builder.of(SlateJarBlockEntity::new, JAR.get()).build(null));

    /** 所属模组显示为 KubeJS，与其他自制物品一致；看向方块时的 Jade 另由语言文件的 jade.modName 管。 */
    private static final class KubeItem extends BlockItem {
        KubeItem(Block block) { super(block, new Item.Properties()); }
        @Override public String getCreatorModId(ItemStack stack) { return "kubejs"; }
    }

    private CircleRegistry() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener(CircleRegistry::setup);
        bus.addListener(CircleRegistry::creativeTab);
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> IoticBlocksAPI.INSTANCE.registerIotaHolderProvider(PEDESTAL.getId(), (level, pos) -> {
            if (!(level.getBlockEntity(pos) instanceof PedestalBlockEntity pedestal)) return null;
            var core = pedestal.getCore();
            if (core.isEmpty()) return null;
            var holder = IXplatAbstractions.INSTANCE.findDataHolder(core);
            if (holder == null) return null;
            return new ADIotaHolder() {
                @Override public CompoundTag readIotaTag() { return holder.readIotaTag(); }
                @Override public boolean writeable() { return holder.writeable(); }
                @Override public boolean writeIota(Iota iota, boolean simulate) {
                    boolean written = holder.writeIota(iota, simulate);
                    if (written && !simulate) pedestal.setCore(core);
                    return written;
                }
            };
        }));
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.FUNCTIONAL_BLOCKS)) {
            event.accept(PEDESTAL_ITEM.get());
            event.accept(JAR_ITEM.get());
        }
    }
}
