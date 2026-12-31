package com.yhy.autumnfloods.circle;

import at.petrak.hexcasting.api.block.circle.BlockCircleComponent;
import at.petrak.hexcasting.api.casting.circles.ICircleComponent;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import at.petrak.hexcasting.api.casting.eval.vm.CastingImage;
import at.petrak.hexcasting.common.blocks.circles.directrix.BlockEmptyDirectrix;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import com.mojang.datafixers.util.Pair;
import java.util.ArrayList;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class PedestalBlock extends BlockEmptyDirectrix implements EntityBlock {
    public static final BooleanProperty HAS_CORE = BooleanProperty.create("has_core");
    private static final TagKey<Item> BLACKLIST = TagKey.create(Registries.ITEM,
            new ResourceLocation(CircleRegistry.NAMESPACE, "pedestal_pattern_item_blacklist"));
    // 碰撞箱和选框都是整格，不随朝向变。模型冒出去的那截只是显示。
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 16, 16);

    public PedestalBlock() {
        super(Properties.of().strength(2, 6).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().noOcclusion());
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP).setValue(HAS_CORE, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HAS_CORE);
    }

    // 按点击的面决定朝向：点顶面朝上，点侧面朝该侧，点底面朝下；不看玩家视线。
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace()).setValue(HAS_CORE, false);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PedestalBlockEntity(pos, state); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    // 带核心时，客户端每刻在台面上方生成与「构筑的光源」相同的粒子。
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!level.isClientSide() || type != CircleRegistry.PEDESTAL_ENTITY.get()) return null;
        return (lvl, pos, st, be) -> PedestalBlockEntity.clientTick(lvl, pos, st);
    }

    @Override public Direction normalDir(BlockPos pos, BlockState state, Level level, int recursionLeft) { return state.getValue(FACING); }

    @Override public boolean canEnterFromDirection(Direction incoming, BlockPos pos, BlockState state, ServerLevel level) {
        Direction face = state.getValue(FACING);
        if (incoming == face.getOpposite()) return false;
        BlockPos previous = pos.relative(incoming.getOpposite());
        BlockState previousState = level.getBlockState(previous);
        return !(previousState.getBlock() instanceof BlockCircleComponent component)
                || component.normalDir(previous, previousState, level) == face;
    }

    @Override public EnumSet<Direction> possibleExitDirections(BlockPos pos, BlockState state, Level level) {
        Direction face = state.getValue(FACING);
        return EnumSet.complementOf(EnumSet.of(face, face.getOpposite()));
    }

    @Override public ICircleComponent.ControlFlow acceptControlFlow(CastingImage image, CircleCastEnv env, Direction incoming,
                                                                  BlockPos pos, BlockState state, ServerLevel level) {
        ItemStack core = level.getBlockEntity(pos) instanceof PedestalBlockEntity be ? be.getCore() : ItemStack.EMPTY;
        if (!core.isEmpty() && !core.is(BLACKLIST)) {
            var holder = IXplatAbstractions.INSTANCE.findDataHolder(core);
            var iota = holder == null ? null : holder.readIota(level);
            if (iota != null) {
                var stack = new ArrayList<>(image.getStack());
                var parenthesized = new ArrayList<>(image.getParenthesized());
                if (image.getParenCount() > 0) parenthesized.add(new CastingImage.ParenthesizedIota(iota, false));
                else stack.add(iota);
                image = image.copy(stack, image.getParenCount(), parenthesized, image.getEscapeNext(), image.getOpsConsumed(), image.getUserData());
            }
        }
        var exits = possibleExitDirections(pos, state, level);
        exits.remove(incoming.getOpposite());
        var next = new ArrayList<Pair<BlockPos, Direction>>();
        for (Direction direction : exits) next.add(Pair.of(pos.relative(direction), direction));
        return new ICircleComponent.ControlFlow.Continue(image, next);
    }

    @Override public float particleHeight(BlockPos pos, BlockState state, Level level) { return 0.95F; }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (state.getValue(HAS_CORE) ? !held.isEmpty() : held.isEmpty() || IXplatAbstractions.INSTANCE.findDataHolder(held) == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof PedestalBlockEntity be)) return InteractionResult.PASS;
        ItemStack core = be.getCore();
        be.setCore(held);
        player.setItemInHand(hand, core);
        level.setBlock(pos, state.cycle(HAS_CORE), 3);
        return InteractionResult.CONSUME;
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved) {
        if (!state.is(replacement.getBlock()) && !level.isClientSide()
                && level.getBlockEntity(pos) instanceof PedestalBlockEntity be) {
            ItemStack core = be.getCore();
            if (!core.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), core);
        }
        super.onRemove(state, level, pos, replacement, moved);
    }
}
