package com.yhy.autumnfloods.circle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;

public final class SlateJarBlockEntity extends BlockEntity implements Container {
    private final SimpleContainer inventory = new SimpleContainer(27);
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(() -> new InvWrapper(this));

    public SlateJarBlockEntity(BlockPos pos, BlockState state) {
        super(CircleRegistry.JAR_ENTITY.get(), pos, state);
        inventory.addListener(ignored -> setChanged());
    }

    @Override public int getContainerSize() { return inventory.getContainerSize(); }
    @Override public boolean isEmpty() { return inventory.isEmpty(); }
    @Override public ItemStack getItem(int slot) { return inventory.getItem(slot); }
    @Override public ItemStack removeItem(int slot, int count) { return inventory.removeItem(slot, count); }
    @Override public ItemStack removeItemNoUpdate(int slot) { return inventory.removeItemNoUpdate(slot); }
    @Override public void setItem(int slot, ItemStack stack) { inventory.setItem(slot, stack); }
    @Override public void clearContent() { inventory.clearContent(); }
    @Override public boolean stillValid(Player player) {
        return level != null && level.getBlockEntity(worldPosition) == this
                && player.position().distanceToSqr(Vec3.atCenterOf(worldPosition)) <= 64;
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        for (int slot = 0; slot < getContainerSize(); slot++) inventory.removeItemNoUpdate(slot);
        ListTag attachments = tag.getList("attachments", 10);
        if (attachments.size() != 1) return;
        ListTag items = attachments.getCompound(0).getList("items", 10);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag item = items.getCompound(i);
            int slot = item.getByte("Slot");
            if (slot >= 0 && slot < getContainerSize()) inventory.setItem(slot, ItemStack.of(item));
        }
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        // 保留旧 InventoryAttachment 格式，现有存档和罐的掉落表共用它。
        ListTag items = new ListTag();
        for (int slot = 0; slot < getContainerSize(); slot++) {
            ItemStack stack = getItem(slot);
            if (stack.isEmpty()) continue;
            CompoundTag item = new CompoundTag();
            item.putByte("Slot", (byte) slot);
            stack.save(item);
            items.add(item);
        }
        CompoundTag inventoryTag = new CompoundTag();
        inventoryTag.put("items", items);
        ListTag attachments = new ListTag();
        attachments.add(inventoryTag);
        tag.put("attachments", attachments);
    }

    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
        return capability == ForgeCapabilities.ITEM_HANDLER ? itemHandler.cast() : super.getCapability(capability, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); itemHandler.invalidate(); }
    @Override public void reviveCaps() {
        super.reviveCaps();
        itemHandler = LazyOptional.of(() -> new InvWrapper(this));
    }
}
