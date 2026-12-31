package com.yhy.autumnfloods.circle;

import at.petrak.hexcasting.common.particles.ConjureParticleOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class PedestalBlockEntity extends BlockEntity {
    private CompoundTag data = new CompoundTag();

    public PedestalBlockEntity(BlockPos pos, BlockState state) {
        super(CircleRegistry.PEDESTAL_ENTITY.get(), pos, state);
    }

    // 光球在 1.45 格高，比模型顶高约 3 像素，跟着支架朝向转。粒子和构筑光源的一样，每刻一半概率。
    private static final int GLOW_COLOR = 0xFF7A3CFF;

    static void clientTick(Level level, BlockPos pos, BlockState state) {
        if (!state.getValue(PedestalBlock.HAS_CORE) || level.random.nextFloat() >= 0.5F) return;
        Direction face = state.getValue(PedestalBlock.FACING);
        double offset = 0.95;
        double x = pos.getX() + 0.5 + face.getStepX() * offset + (level.random.nextDouble() - 0.5) * 0.1;
        double y = pos.getY() + 0.5 + face.getStepY() * offset + (level.random.nextDouble() - 0.5) * 0.1;
        double z = pos.getZ() + 0.5 + face.getStepZ() * offset + (level.random.nextDouble() - 0.5) * 0.1;
        level.addParticle(new ConjureParticleOptions(GLOW_COLOR), x, y, z,
                (level.random.nextDouble() - 0.5) * 0.01, (level.random.nextDouble() - 0.5) * 0.01, (level.random.nextDouble() - 0.5) * 0.01);
    }

    public ItemStack getCore() {
        return data.contains("Core", 10) ? ItemStack.of(data.getCompound("Core")) : ItemStack.EMPTY;
    }

    public void setCore(ItemStack stack) {
        if (stack.isEmpty()) data.remove("Core");
        else data.put("Core", stack.save(new CompoundTag()));
        setChanged();
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        data = tag.getCompound("data");
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("data", data);
    }

    @Override public CompoundTag getUpdateTag() { return saveWithoutMetadata(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
