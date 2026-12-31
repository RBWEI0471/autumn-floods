package com.yhy.autumnfloods.illusion;

import dev.latvian.mods.kubejs.block.custom.BasicBlockJS;
import dev.latvian.mods.kubejs.block.entity.BlockEntityInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

public final class IllusionBlockBuilder extends BasicBlockJS.Builder {
    public IllusionBlockBuilder(ResourceLocation id) {
        super(id);
        blockEntityInfo = new BlockEntityInfo(this) {
            @Override
            public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
                return new IllusionBlockEntity(pos, state, this);
            }
        };
        blockEntityInfo.enableSync();
    }

    @Override
    public BlockBehaviour.Properties createProperties() {
        return super.createProperties().dynamicShape();
    }

    @Override
    public Block transformObject(Block block) {
        return IllusionService.bind(super.transformObject(block));
    }
}
