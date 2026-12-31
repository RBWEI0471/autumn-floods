package com.yhy.autumnfloods.skyfire;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.registries.ForgeRegistries;

/** 天火：陨石画面、伤害，以及弹坑、陨石体和岩浆。落点与轮次规则在脚本里。 */
public final class SkyFireService {
    public static final SkyFireService INSTANCE = new SkyFireService();
    /** 正在改天火的地形：期间产生的掉落物和经验球一律不生成。 */
    static boolean clearing;

    private SkyFireService() {}

    /** 天色持续 ticks 刻，传 0 立即结束；density 是每刻落下的纯画面陨石数。 */
    public void ambience(ServerLevel level, double x, double y, double z, int ticks, double density) {
        SkyFireNetwork.send(level, SkyFireNetwork.AMBIENCE, x, y, z, (int) (density * 1000), ticks, 0);
    }

    /** kind：0 白炽，1 金橙，2 暗红，3 含矿，4 特大，5 只劈雷。radius 是石球半径；entity 为实体编号时落点跟着它，否则传 -1。 */
    public void meteor(ServerLevel level, int kind, double x, double y, double z, int entity, int fall, double radius) {
        SkyFireNetwork.send(level, kind, x, y, z, entity, fall, (float) radius);
    }

    public boolean loaded(ServerLevel level, double x, double z, double radius) {
        for (int cx = (int) Math.floor(x - radius) >> 4; cx <= (int) Math.floor(x + radius) >> 4; cx++) {
            for (int cz = (int) Math.floor(z - radius) >> 4; cz <= (int) Math.floor(z + radius) >> 4; cz++) {
                if (level.getChunkSource().getChunkNow(cx, cz) == null) return false;
            }
        }
        return true;
    }

    /**
     * 落地瞬间的落点：向下找到世界底部的地面（埋在地里则向上找到地表）；下面全空时改到 24 格内最近的生物身上。
     * 区块未加载或都没有时返回 null，这一颗取消。
     */
    public Vec3 land(ServerLevel level, double x, double y, double z, Entity spare) {
        if (!loaded(level, x, z, 1)) return null;
        var pos = new BlockPos.MutableBlockPos(Math.floor(x), Math.floor(y), Math.floor(z));
        if (!level.isEmptyBlock(pos)) {
            while (pos.getY() < level.getMaxBuildHeight() && !level.isEmptyBlock(pos)) pos.move(Direction.UP);
            return new Vec3(x, pos.getY(), z);
        }
        while (pos.getY() > level.getMinBuildHeight()) {
            pos.move(Direction.DOWN);
            if (!level.isEmptyBlock(pos)) return new Vec3(x, pos.getY() + 1, z);
        }
        var near = level.getEntitiesOfClass(LivingEntity.class, new AABB(x, y, z, x, y, z).inflate(24),
                e -> e != spare && e.isAlive());
        return near.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(x, y, z)))
                .map(LivingEntity::position).orElse(null);
    }

    /** 打在生物身上的真爆破：伤害、声音、画面和炸地形照原版，方块不掉落；spare 不受伤。 */
    public void burst(ServerLevel level, double x, double y, double z, double radius, Entity spare) {
        Blast blast = new Blast(level, x, y, z, (float) radius, spare);
        if (ForgeEventFactory.onExplosionStart(level, blast)) return;
        // 伤害阶段不拦掉落物，免得把被炸死生物的掉落也吞掉。
        blast.explode();
        var blown = List.copyOf(blast.getToBlow());
        clearing = true;
        try {
            blast.finalizeExplosion(false);
        } finally {
            clearing = false;
        }
        // 击退由 launch 决定，这里只给画面和声音。
        var packet = new ClientboundExplodePacket(x, y, z, (float) radius, blown, Vec3.ZERO);
        for (var player : level.players()) {
            if (player.distanceToSqr(x, y, z) < 4096) player.connection.send(packet);
        }
    }

    /** 砸在地上的陨石：只有爆炸粒子和声音。 */
    public void boom(ServerLevel level, double x, double y, double z) {
        for (var player : level.players()) {
            level.sendParticles(player, ParticleTypes.EXPLOSION_EMITTER, true, x, y + 0.5, z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 4,
                0.6F + level.random.nextFloat() * 0.3F);
    }

    /** 把目标往天上掀：直接给向上速度（盖掉爆炸击退），不受击退抗性影响。离地 24 格以上只轻推。 */
    public void launch(ServerLevel level, Entity entity, double up) {
        var pos = entity.blockPosition().mutable();
        int height = 0;
        while (height < 24 && level.isEmptyBlock(pos.move(Direction.DOWN))) height++;
        double vx = (level.random.nextDouble() - 0.5) * 0.1, vz = (level.random.nextDouble() - 0.5) * 0.1;
        if (!loaded(level, entity.getX() + vx * 40, entity.getZ() + vz * 40, 1)) vx = vz = 0;
        entity.stopRiding();
        // 离地高了只轻推，免得一路窜得太高。
        entity.setDeltaMovement(vx, height < 24 ? up : 0.2, vz);
        entity.hurtMarked = true;
    }

    /** 碟形弹坑。y 为地面上方第一格，向下挖 depth 格。直接清成空气，没有掉落。 */
    public void crater(ServerLevel level, double x, double y, double z, double radius, double depth) {
        BlockPos center = BlockPos.containing(x, y - 1, z);
        int r = (int) Math.ceil(radius), d = (int) Math.ceil(depth);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -d, -r), center.offset(r, 2, r))) {
            double flat = (square(pos.getX() - center.getX()) + square(pos.getZ() - center.getZ())) / square(radius);
            int dy = pos.getY() - center.getY();
            if (dy > 0 ? flat <= 0.7 : flat + square(dy / depth) <= 1) set(level, pos, Blocks.AIR.defaultBlockState());
        }
    }

    /** 嵌进地里的石球。ore 为真时内含矿物，中心是哭泣黑曜石核。 */
    public void body(ServerLevel level, double x, double y, double z, double radius, boolean ore) {
        BlockPos center = BlockPos.containing(x, y, z);
        int r = (int) Math.ceil(radius);
        double core = radius < 3 ? 0.5 : radius * 0.28;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-r, -r, -r), center.offset(r, r, r))) {
            double distance = Math.sqrt(pos.distSqr(center));
            if (distance > radius + 0.35) continue;
            Block block = ore && distance <= core ? Blocks.CRYING_OBSIDIAN
                    : ore && distance < radius - 0.6 && level.random.nextFloat() < 0.55F ? ore(level) : rock(level);
            set(level, pos, block.defaultBlockState());
        }
    }

    /** 半球形矿物平台，顶面与地面齐平，中心是哭泣黑曜石核；上方清空。 */
    public void platform(ServerLevel level, double x, double y, double z, int radius) {
        BlockPos top = BlockPos.containing(x, y - 1, z);
        for (BlockPos pos : BlockPos.betweenClosed(top.offset(-radius, -radius, -radius), top.offset(radius, 6, radius))) {
            int dx = pos.getX() - top.getX(), dy = pos.getY() - top.getY(), dz = pos.getZ() - top.getZ();
            if (dy > 0) {
                if (dx * dx + dz * dz <= radius * radius) set(level, pos, Blocks.AIR.defaultBlockState());
            } else if (dx * dx + dy * dy + dz * dz <= radius * radius) {
                Block block = Math.abs(dx) + Math.abs(dy + 1) + Math.abs(dz) <= 2 ? Blocks.CRYING_OBSIDIAN
                        : level.random.nextFloat() < 0.6F ? ore(level) : Blocks.BLACKSTONE;
                set(level, pos, block.defaultBlockState());
            }
        }
    }

    /** 把落点附近的地表化成一小片岩浆。 */
    public void lava(ServerLevel level, double x, double y, double z) {
        BlockPos center = BlockPos.containing(x, y - 1, z);
        for (BlockPos column : BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 0, 2))) {
            if (column.distSqr(center) > 5 || level.random.nextFloat() < 0.25F) continue;
            var pos = column.mutable().move(Direction.UP, 2);
            while (pos.getY() > center.getY() - 4 && level.isEmptyBlock(pos)) pos.move(Direction.DOWN);
            if (!level.isEmptyBlock(pos)) set(level, pos, Blocks.LAVA.defaultBlockState());
        }
    }

    /**
     * 喷发泉：岩浆块堆成锥，锥顶一格岩浆源，上方直接放 height 格流动岩浆任其下落。
     * girth：0 一格，1 十字五格，2 三乘三加四臂十三格。空中只放流动岩浆，没有源会自己流尽。
     */
    public void fountain(ServerLevel level, double x, double y, double z, int height, int girth) {
        BlockPos base = BlockPos.containing(x, y, z);
        for (int layer = 0; layer < 3; layer++) {
            int r = 3 - layer;
            for (BlockPos pos : BlockPos.betweenClosed(base.offset(-r, layer - 1, -r), base.offset(r, layer - 1, r))) {
                if (square(pos.getX() - base.getX()) + square(pos.getZ() - base.getZ()) <= r * r)
                    set(level, pos, Blocks.MAGMA_BLOCK.defaultBlockState());
            }
        }
        set(level, base.above(2), Blocks.LAVA.defaultBlockState());
        var falling = Blocks.LAVA.defaultBlockState().setValue(LiquidBlock.LEVEL, 8);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            int ax = Math.abs(dx), az = Math.abs(dz);
            boolean inside = girth == 0 ? ax + az == 0 : girth == 1 ? ax + az <= 1
                    : ax <= 1 && az <= 1 || ax + az == 2 && ax * az == 0;
            if (inside) for (int up = 3; up < 3 + height; up++) set(level, base.offset(dx, up, dz), falling);
        }
    }

    /** 清掉周围的岩浆，免得箱子被盖住。 */
    public void drain(ServerLevel level, double x, double y, double z, int radius) {
        BlockPos center = BlockPos.containing(x, y, z);
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -4, -radius), center.offset(radius, 24, radius))) {
            if (level.getFluidState(pos).is(FluidTags.LAVA)) set(level, pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static double square(double value) {
        return value * value;
    }

    // 基岩一类不可破坏的方块不动。
    private static void set(ServerLevel level, BlockPos pos, BlockState state) {
        if (level.isOutsideBuildHeight(pos)) return;
        BlockState old = level.getBlockState(pos);
        if (old.getFluidState().isEmpty() && old.getDestroySpeed(level, pos) < 0) return;
        clearing = true;
        try {
            level.setBlock(pos, state, 3);
        } finally {
            clearing = false;
        }
    }

    private static Block rock(ServerLevel level) {
        float roll = level.random.nextFloat();
        return roll < 0.68F ? Blocks.BLACKSTONE : roll < 0.84F ? Blocks.MAGMA_BLOCK : Blocks.COBBLED_DEEPSLATE;
    }

    private static Block ore(ServerLevel level) {
        return ForgeRegistries.BLOCKS.tags().getTag(Tags.Blocks.ORES).getRandomElement(level.random)
                .orElse(Blocks.DEEPSLATE_IRON_ORE);
    }

    /** type：impact（坠落方块）、anvil、lightning、magic、fire、lava；后两种会让目标着火。launch 大于 0 时把目标掀起。 */
    public void strike(ServerLevel level, double x, double y, double z, double range, double amount, String type,
                       Entity spare, double launch) {
        var sources = level.damageSources();
        var source = switch (type) {
            case "lightning" -> sources.lightningBolt();
            case "anvil" -> sources.anvil(null);
            case "magic" -> sources.magic();
            case "fire" -> sources.inFire();
            case "lava" -> sources.lava();
            default -> sources.fallingBlock(null);
        };
        boolean burns = type.equals("fire") || type.equals("lava");
        var box = new AABB(x, y, z, x, y, z).inflate(range);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != spare && e.isAlive())) {
            // 多段伤害紧挨着落下，清掉无敌时间让每段都生效。
            entity.invulnerableTime = 0;
            if (burns && !entity.fireImmune()) entity.setSecondsOnFire(5);
            if (!entity.hurt(source, (float) amount) || launch <= 0) continue;
            double dx = entity.getX() - x, dz = entity.getZ() - z, flat = Math.max(1, Math.sqrt(dx * dx + dz * dz));
            entity.setDeltaMovement(entity.getDeltaMovement().add(dx / flat * launch * 0.7, launch, dz / flat * launch * 0.7));
            entity.hurtMarked = true;
        }
    }

    static final class Blast extends Explosion {
        final Entity spare;

        Blast(ServerLevel level, double x, double y, double z, float radius, Entity spare) {
            super(level, null, null, null, x, y, z, radius, false, BlockInteraction.DESTROY);
            this.spare = spare;
        }
    }
}
