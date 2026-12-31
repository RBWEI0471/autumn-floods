package com.yhy.autumnfloods.circle;

import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment.HeldItemInfo;
import at.petrak.hexcasting.api.casting.eval.env.CircleCastEnv;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public final class CircleService {
    public static final CircleService INSTANCE = new CircleService();
    public static final String OFFHAND_SLOT = "autumnfloods_offhand_slot";
    private static final String JAR_POS = "autumnfloods:assigned_slate_jar";

    private CircleService() {}

    public void assignJar(CircleCastEnv env, BlockPos pos) {
        env.circleState().currentImage.getUserData().putLong(JAR_POS, pos.asLong());
    }

    public boolean hasJar(CastingEnvironment env) {
        return env instanceof CircleCastEnv circle && circle.circleState().currentImage.getUserData().contains(JAR_POS);
    }

    private SlateJarBlockEntity jar(CircleCastEnv env) {
        var data = env.circleState().currentImage.getUserData();
        if (!data.contains(JAR_POS)) return null;
        BlockPos pos = BlockPos.of(data.getLong(JAR_POS));
        // 指派不维持区块加载；缺失或卸载时返回空库存。
        if (!env.getWorld().hasChunkAt(pos)) return null;
        return env.getWorld().getBlockEntity(pos) instanceof SlateJarBlockEntity jar
                && jar.getBlockState().is(CircleRegistry.JAR.get()) ? jar : null;
    }

    public int getOffhandSlot(SlateJarBlockEntity jar) { return jar.getPersistentData().getInt(OFFHAND_SLOT); }

    public void markOrSwap(SlateJarBlockEntity jar, int first, int second) {
        if (first == 0 || second == 0) {
            jar.getPersistentData().putInt(OFFHAND_SLOT, first == 0 ? second : first);
            jar.setChanged();
        } else if (first != second) {
            ItemStack item = jar.getItem(first - 1);
            jar.setItem(first - 1, jar.getItem(second - 1));
            jar.setItem(second - 1, item);
        }
    }

    public ItemStack offhand(CircleCastEnv env) {
        var stacks = primaryStacks(env);
        return stacks.isEmpty() ? ItemStack.EMPTY : stacks.get(0).stack();
    }

    public List<HeldItemInfo> primaryStacks(CircleCastEnv env) {
        SlateJarBlockEntity jar = jar(env);
        if (jar == null) return List.of();
        int index = getOffhandSlot(jar) - 1;
        if (index < 0) return List.of();
        // 原生写入法术会就地修改返回物品的 NBT。
        jar.setChanged();
        return List.of(new HeldItemInfo(jar.getItem(index), InteractionHand.OFF_HAND));
    }

    public List<ItemStack> usableStacks(CircleCastEnv env) {
        SlateJarBlockEntity jar = jar(env);
        if (jar == null) return List.of();
        int offhand = getOffhandSlot(jar) - 1;
        List<ItemStack> stacks = new ArrayList<>();
        for (int index = 0; index < jar.getContainerSize(); index++) {
            if (index == offhand) continue;
            ItemStack stack = jar.getItem(index);
            if (!stack.isEmpty()) stacks.add(stack);
        }
        return stacks;
    }

    public boolean replaceItem(CircleCastEnv env, Predicate<ItemStack> predicate, ItemStack replacement, InteractionHand hand) {
        SlateJarBlockEntity jar = jar(env);
        if (jar == null || hand != InteractionHand.OFF_HAND) return false;
        int index = getOffhandSlot(jar) - 1;
        if (index < 0 || !predicate.test(jar.getItem(index))) return false;
        jar.setItem(index, replacement);
        return true;
    }

    public void markChanged(CircleCastEnv env) {
        SlateJarBlockEntity jar = jar(env);
        if (jar != null) jar.setChanged();
    }

    public boolean withdrawPigment(CastingEnvironment env, Predicate<ItemStack> predicate, int count, boolean actuallyWithdraw) {
        if (!(env instanceof CircleCastEnv circle) || !hasJar(circle)) return env.withdrawItem(predicate, count, actuallyWithdraw);
        HeldItemInfo held = circle.getHeldItemToOperateOn(predicate);
        if (held == null || held.stack().getCount() < count) return false;
        if (!actuallyWithdraw) return true;
        // 留住染色法术已取得的原栈，供它构造 FrozenPigment。
        ItemStack pigment = held.stack();
        return circle.replaceItem(predicate, pigment.copyWithCount(pigment.getCount() - count), held.hand());
    }
}
