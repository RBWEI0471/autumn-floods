package com.yhy.autumnfloods.piston.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yhy.autumnfloods.piston.MovedBlockEntity;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 箱子之类靠方块实体渲染器画的方块，移动途中另造一个临时实体来画。 */
public final class MovedBlockRenderer {
    private static final Map<PistonMovingBlockEntity, BlockEntity> CACHE = new WeakHashMap<>();
    // 有些模组的渲染器离开真实世界位置会抛异常，出过一次就不再画
    private static final Set<BlockEntityType<?>> BROKEN = new HashSet<>();

    private MovedBlockRenderer() {}

    public static void render(PistonMovingBlockEntity piston, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        CompoundTag tag = ((MovedBlockEntity) piston).autumnfloods$moved();
        BlockState state = piston.getMovedState();
        if (tag == null || !(state.getBlock() instanceof EntityBlock block)) return;
        BlockEntity entity = CACHE.computeIfAbsent(piston, key -> {
            BlockEntity created = block.newBlockEntity(key.getBlockPos(), state);
            if (created == null) return null;
            created.setLevel(key.getLevel());
            created.load(tag);
            return created;
        });
        if (entity == null || BROKEN.contains(entity.getType())) return;
        BlockEntityRenderer<BlockEntity> renderer =
                Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(entity);
        if (renderer == null) return;
        pose.pushPose();
        pose.translate(piston.getXOff(partialTick), piston.getYOff(partialTick), piston.getZOff(partialTick));
        try {
            renderer.render(entity, partialTick, pose, buffers, light, overlay);
        } catch (RuntimeException exception) {
            BROKEN.add(entity.getType());
        }
        pose.popPose();
    }
}
