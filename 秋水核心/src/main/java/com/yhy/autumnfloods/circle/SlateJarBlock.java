package com.yhy.autumnfloods.circle;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SlateJarBlock extends Block implements EntityBlock {
    private static final VoxelShape COLLISION = Shapes.or(box(1, 0, 1, 15, 13, 15), box(5, 13, 5, 11, 14.5, 11),
            box(4, 14.5, 4, 12, 16, 6), box(4, 14.5, 10, 12, 16, 12),
            box(4, 14.5, 6, 6, 16, 10), box(10, 14.5, 6, 12, 16, 10));

    private static final VoxelShape OUTLINE = Shapes.or(
            box(1.5, 0, 1.5, 14.5, 2, 14.5), box(4, 2, 4, 12, 4, 12), box(3, 4, 3, 13, 6, 13),
            rim(1.25, 4, 6, 11.5), rim(1.75, 4, 11.5, 13), rim(2.75, 4, 13, 14.5),
            rim(0.5, 3, 14.5, 16), box(4, 9.5, 4, 12, 10.5, 12));

    private static VoxelShape rim(double outer, double inner, double y0, double y1) {
        return Shapes.or(box(outer, y0, outer, 16 - outer, y1, inner),
                box(outer, y0, 16 - inner, 16 - outer, y1, 16 - outer),
                box(outer, y0, inner, inner, y1, 16 - inner),
                box(16 - inner, y0, inner, 16 - outer, y1, 16 - inner));
    }

    public SlateJarBlock() { super(Properties.of().strength(0.5F, 6).sound(SoundType.DEEPSLATE).noOcclusion()); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return OUTLINE; }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return COLLISION; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SlateJarBlockEntity(pos, state); }
    @Override public MenuProvider getMenuProvider(BlockState state, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof SlateJarBlockEntity jar)) return null;
        return new SimpleMenuProvider((id, inventory, player) -> ChestMenu.threeRows(id, inventory, jar),
                Component.translatable("block.autumnfloodspedestal.slate_jar"));
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        MenuProvider menu = getMenuProvider(state, level, pos);
        if (menu == null) return InteractionResult.PASS;
        player.openMenu(menu);
        return InteractionResult.CONSUME;
    }

    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SlateJarBlockEntity jar
                ? AbstractContainerMenu.getRedstoneSignalFromContainer(jar) : 0;
    }

    @Override public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // 创造模式跳过常规战利品；有内容或标记时仍用原掉落表保存整罐。
        if (!level.isClientSide() && player.isCreative() && level.getBlockEntity(pos) instanceof SlateJarBlockEntity jar
                && (!jar.isEmpty() || jar.getPersistentData().getInt(CircleService.OFFHAND_SLOT) != 0)) {
            dropResources(state, level, pos, jar, player, ItemStack.EMPTY);
        }
        super.playerWillDestroy(level, pos, state, player);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock()) && !level.isClientSide()) level.updateNeighbourForOutputSignal(pos, this);
        super.onRemove(state, level, pos, replacement, moved);
    }
}
