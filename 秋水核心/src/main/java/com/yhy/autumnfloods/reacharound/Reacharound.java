package com.yhy.autumnfloods.reacharound;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 背面放置辅助：准星没指到方块时，往脚下方块外侧或前方方块背面放置。两端各自判定，不发包。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class Reacharound {
    private static final double LENIENCY = 0.5;

    private Reacharound() {}

    public record Target(BlockPos pos, Direction face, InteractionHand hand) {
        public boolean vertical() { return face == Direction.DOWN; }
    }

    public static Target find(Player player) {
        InteractionHand hand;
        if (player.getMainHandItem().getItem() instanceof BlockItem) hand = InteractionHand.MAIN_HAND;
        else if (player.getOffhandItem().getItem() instanceof BlockItem) hand = InteractionHand.OFF_HAND;
        else return null;
        Vec3 eye = player.getEyePosition();
        Vec3 ray = player.getViewVector(1).scale(player.getAttributeValue(ForgeMod.ENTITY_REACH.get()));
        if (clip(player, eye, ray).getType() != HitResult.Type.MISS) return null;
        if (player.getXRot() >= 0) {
            BlockHitResult hit = clip(player, eye.add(0, LENIENCY, 0), ray);
            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos pos = hit.getBlockPos().below();
                if (player.getY() - pos.getY() > 1 && free(player.level(), pos)) return new Target(pos, Direction.DOWN, hand);
            }
        }
        Direction forward = Direction.fromYRot(player.getYRot());
        BlockHitResult hit = clip(player, eye.subtract(Vec3.atLowerCornerOf(forward.getNormal()).scale(LENIENCY)), ray);
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos pos = hit.getBlockPos().relative(forward);
        return free(player.level(), pos) ? new Target(pos, forward.getOpposite(), hand) : null;
    }

    private static BlockHitResult clip(Player player, Vec3 start, Vec3 ray) {
        return player.level().clip(new ClipContext(start, start.add(ray), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
    }

    private static boolean free(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.canBeReplaced();
    }

    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        if (player.isSpectator()) return;
        Target target = find(player);
        if (target == null || target.hand() != event.getHand()) return;
        ItemStack stack = event.getItemStack();
        Level level = event.getLevel();
        if (!player.mayUseItemAt(target.pos(), target.face(), stack) || !level.mayInteract(player, target.pos())) return;
        InteractionResult result;
        if (level.isClientSide) {
            result = InteractionResult.SUCCESS;
        } else {
            int count = stack.getCount();
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(target.pos()).add(0, 0.5, 0), target.face(), target.pos(), false);
            result = stack.useOn(new UseOnContext(player, target.hand(), hit));
            if (player.getAbilities().instabuild) stack.setCount(count);
        }
        if (result == InteractionResult.PASS) return;
        event.setCanceled(true);
        event.setCancellationResult(result);
        if (result == InteractionResult.SUCCESS) {
            player.swing(target.hand());
        } else if (result == InteractionResult.CONSUME) {
            SoundType sound = level.getBlockState(target.pos()).getSoundType(level, target.pos(), player);
            // 原版放置时已向旁人发声，只给放置者补一次。
            player.playNotifySound(sound.getPlaceSound(), SoundSource.BLOCKS,
                    (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        }
    }
}
