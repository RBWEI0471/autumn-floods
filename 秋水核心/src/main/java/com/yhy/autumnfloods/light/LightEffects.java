package com.yhy.autumnfloods.light;

import com.yhy.autumnfloods.imprison.ImprisonService;
import com.yhy.autumnfloods.mixin.light.LivingHurtAccess;
import com.yhy.autumnfloods.time.TimeHooks;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.level.BlockEvent;
import org.joml.Vector3f;
import ram.talia.hexal.common.recipe.CopyProperties;
import ram.talia.hexal.common.recipe.FreezeRecipe;
import ram.talia.hexal.common.recipe.HexalRecipeTypes;

/** 一刻内照到同一目标的光先相加，刻末统一结算。 */
public final class LightEffects {
    private static final class Lit {
        /** 按主色（1 红 2 绿 3 黄 4 蓝 5 品红 6 青）累加的份数。 */
        final double[] amount = new double[8];
        /** 蓝光里非穿透的份数：有就掉落。 */
        double gentle;
        double strongest;
        UUID owner;
        Vec3 push = Vec3.ZERO;
        Entity entity;

        void add(Photon photon) {
            amount[photon.color] += photon.n;
            if (photon.color == LightColor.BLUE && !photon.pierces()) gentle += photon.n;
            if (photon.n > strongest) {
                strongest = photon.n;
                owner = photon.owner;
            }
        }
    }

    private static final class Status {
        double value, peak;
        int dark;
        LivingEntity entity;
    }

    private static final class Progress {
        BlockState state;
        double mine, smelt, freeze, ticks;
        ItemStack smelted;
        int dark;
        /** 裂纹按假实体号发给客户端。 */
        int crack;
    }

    // 脆弱和坚韧记在内存里，免得被索命的白板清掉，伤害事件里查。
    private static final Map<UUID, Status> VULNERABLE = new ConcurrentHashMap<>(), TOUGH = new ConcurrentHashMap<>();
    // 被品红照住的机器，值为停到哪一刻。
    private static final Map<BlockEntity, Long> PAUSED = new WeakHashMap<>();
    private static final double MAX_PLAYER_SPEED = 8192;
    private static int nextCrack = -1000000;

    private final Map<Entity, Lit> entities = new IdentityHashMap<>();
    private final Map<BlockPos, Lit> blocks = new LinkedHashMap<>();
    private final Map<BlockPos, Progress> progresses = new HashMap<>();

    static double vulnerability(UUID id) {
        Status status = VULNERABLE.get(id);
        return status == null ? 0 : status.value;
    }

    static double toughness(UUID id) {
        Status status = TOUGH.get(id);
        return status == null ? 0 : status.value;
    }

    public static boolean paused(BlockEntity entity) {
        if (PAUSED.isEmpty() || entity == null || entity.getLevel() == null || entity.getLevel().isClientSide) return false;
        Long until = PAUSED.get(entity);
        return until != null && entity.getLevel().getGameTime() <= until;
    }

    static void clearAll() {
        VULNERABLE.clear();
        TOUGH.clear();
        PAUSED.clear();
    }

    void entity(Photon photon, Entity entity) {
        Lit lit = entities.computeIfAbsent(entity, ignored -> new Lit());
        lit.entity = entity;
        lit.add(photon);
        if (photon.color == LightColor.GREEN) lit.push = lit.push.add(photon.dir.scale(photon.n));
        if (photon.color == LightColor.MAGENTA) lit.push = lit.push.subtract(photon.dir.scale(photon.n));
    }

    void block(Photon photon, BlockPos pos) {
        blocks.computeIfAbsent(pos, ignored -> new Lit()).add(photon);
    }

    void settle(ServerLevel level, LightTuning tuning) {
        entities.values().forEach(lit -> settle(level, lit, tuning));
        entities.clear();
        blocks.forEach((pos, lit) -> settle(level, pos, lit, tuning));
        blocks.clear();
        forget(level, tuning);
    }

    private static void raise(Map<UUID, Status> map, LivingEntity living, double n, LightTuning tuning) {
        Status status = map.computeIfAbsent(living.getUUID(), ignored -> new Status());
        status.entity = living;
        status.dark = 0;
        double target = n * tuning.ratio;
        if (status.value < target) status.value = Math.min(target, status.value + target / tuning.rise);
        status.peak = Math.max(status.peak, status.value);
    }

    private void settle(ServerLevel level, Lit lit, LightTuning tuning) {
        Entity entity = lit.entity;
        if (entity instanceof LivingEntity living && living.isAlive()) {
            // 先结算脆弱和坚韧，同一刻的伤害就吃得到。
            if (lit.amount[LightColor.RED] > 0) raise(VULNERABLE, living, lit.amount[LightColor.RED], tuning);
            if (lit.amount[LightColor.CYAN] > 0) raise(TOUGH, living, lit.amount[LightColor.CYAN], tuning);
            if (lit.amount[LightColor.YELLOW] > 0) living.heal((float) (lit.amount[LightColor.YELLOW] * tuning.heal / 20));
            if (lit.amount[LightColor.BLUE] > 0)
                harm(level, living, lit.owner, (float) (lit.amount[LightColor.BLUE] * tuning.damage / 20));
        }
        if (lit.push.lengthSqr() > 1e-12 && !ImprisonService.locked(entity)) {
            Vec3 add = lit.push.scale(tuning.push);
            if (entity instanceof ServerPlayer player) {
                // 玩家移不掉，只限住推过去的速度。
                if (add.length() > MAX_PLAYER_SPEED) add = add.normalize().scale(MAX_PLAYER_SPEED);
                if (player.connection != null) LightNetwork.push(player, add);
            } else {
                Vec3 motion = entity.getDeltaMovement().add(add);
                // 快到离谱的直接移除，不算击杀。
                if (!(motion.length() <= MAX_PLAYER_SPEED)) {
                    entity.discard();
                    return;
                }
                entity.setDeltaMovement(motion);
                entity.hasImpulse = true;
                entity.hurtMarked = true;
            }
        }
    }

    // 每刻直接结算，不看也不占受伤无敌时间：之后恢复原值，别的伤害来源照旧。
    private static void harm(ServerLevel level, LivingEntity living, UUID ownerId, float amount) {
        Entity owner = ownerId == null ? null : level.getPlayerByUUID(ownerId);
        if (owner == null && ownerId != null) owner = level.getEntity(ownerId);
        // 不给直接实体：不按施法者方位击退。
        var source = owner == null ? level.damageSources().magic() : level.damageSources().indirectMagic(null, owner);
        LivingHurtAccess access = (LivingHurtAccess) living;
        int invulnerable = living.invulnerableTime;
        float last = access.autumnfloods$lastHurt();
        living.invulnerableTime = 0;
        living.hurt(source, amount);
        living.invulnerableTime = invulnerable;
        access.autumnfloods$lastHurt(last);
    }

    // 全服统一消退：生物换到没有光的维度也照样减。时停中的维度不减。
    static void fade(int tick, LightTuning tuning) {
        fade(VULNERABLE, tick, tuning, new Vector3f(1, 0.2f, 0.15f));
        fade(TOUGH, tick, tuning, new Vector3f(0.2f, 0.9f, 1));
    }

    private static void fade(Map<UUID, Status> map, int tick, LightTuning tuning, Vector3f color) {
        map.values().removeIf(status -> {
            if (!(status.entity.level() instanceof ServerLevel level) || TimeHooks.stopped(level)) return false;
            if (++status.dark > 2) status.value -= status.peak / tuning.fall;
            if (status.value <= 1e-6 || !status.entity.isAlive()) return true;
            if (tick % 4 == 0) {
                var box = status.entity.getBoundingBox();
                Vec3 center = box.getCenter();
                level.sendParticles(new DustParticleOptions(color, 1), center.x, center.y, center.z,
                        1 + (int) Math.min(12, status.value * 6), box.getXsize() / 2, box.getYsize() / 2, box.getZsize() / 2, 0);
            }
            return false;
        });
    }

    private void settle(ServerLevel level, BlockPos pos, Lit lit, LightTuning tuning) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return;
        Progress progress = progresses.computeIfAbsent(pos, ignored -> new Progress());
        if (progress.state != state) {
            // 随机刻、熔炉点燃等只改状态时保留进度。
            if (progress.state == null || progress.state.getBlock() != state.getBlock()) {
                crack(level, pos, progress, -1);
                progress.mine = progress.smelt = progress.freeze = 0;
                progress.smelted = null;
            }
            progress.state = state;
        }
        progress.dark = 0;
        BlockEntity entity = level.getBlockEntity(pos);
        if (lit.amount[LightColor.MAGENTA] > 0 && entity != null) PAUSED.put(entity, level.getGameTime() + 1);
        if (lit.amount[LightColor.GREEN] > 0 && !paused(entity))
            accelerate(level, pos, progress, lit.amount[LightColor.GREEN], tuning);
        if (lit.amount[LightColor.YELLOW] > 0) {
            BlockState now = level.getBlockState(pos);
            if (now.isRandomlyTicking() && level.random.nextDouble() < lit.amount[LightColor.YELLOW] / tuning.grow)
                now.randomTick(level, pos, level.random);
        }
        if (lit.amount[LightColor.RED] > 0 && level.getBlockState(pos) == state) smelt(level, pos, state, progress, lit, tuning);
        if (lit.amount[LightColor.CYAN] > 0 && level.getBlockState(pos) == state) freeze(level, pos, state, progress, lit, tuning);
        if (lit.amount[LightColor.BLUE] > 0 && level.getBlockState(pos) == state) mine(level, pos, state, progress, lit, tuning);
    }

    private static ServerPlayer player(ServerLevel level, UUID owner) {
        return owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
    }

    // 拒斥区不用查：改动前发的破坏事件会被它拦下。
    private static boolean unbreakable(ServerLevel level, BlockPos pos, BlockState state) {
        return !(state.getBlock() instanceof LiquidBlock) && state.getDestroySpeed(level, pos) < 0;
    }

    private void mine(ServerLevel level, BlockPos pos, BlockState state, Progress progress, Lit lit, LightTuning tuning) {
        if (state.getBlock() instanceof LiquidBlock || unbreakable(level, pos, state)) return;
        double hardness = state.getDestroySpeed(level, pos);
        progress.mine += hardness <= 0 ? 1 : lit.amount[LightColor.BLUE] * tuning.mine / hardness / 30;
        if (progress.mine < 1) {
            crack(level, pos, progress, (int) (progress.mine * 10));
            return;
        }
        crack(level, pos, progress, -1);
        progress.mine = 0;
        ServerPlayer player = player(level, lit.owner);
        if (!allowed(level, pos, state, player)) return;
        // 穿透挖下的不掉落；容器内容物掉不掉由方块自己决定。
        level.destroyBlock(pos, lit.gentle > 0, player);
    }

    private void smelt(ServerLevel level, BlockPos pos, BlockState state, Progress progress, Lit lit, LightTuning tuning) {
        if (progress.smelted == null) {
            ItemStack input = new ItemStack(state.getBlock().asItem());
            progress.smelted = input.isEmpty() ? ItemStack.EMPTY
                    : level.getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SimpleContainer(input), level)
                            .map(recipe -> recipe.getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY);
        }
        if (progress.smelted.isEmpty() || unbreakable(level, pos, state)) return;
        progress.smelt += lit.amount[LightColor.RED];
        if (progress.smelt < tuning.cook - 1e-6) return;
        progress.smelt = 0;
        ServerPlayer player = player(level, lit.owner);
        if (!allowed(level, pos, state, player)) return;
        ItemStack result = progress.smelted.copy();
        if (result.getItem() instanceof BlockItem item && result.getCount() == 1) {
            level.setBlock(pos, item.getBlock().defaultBlockState(), 3);
        } else {
            level.destroyBlock(pos, false, player);
            Block.popResource(level, pos, result);
        }
    }

    // 与现有「冻结」的转换一致：水成冰，熔岩成黑曜石或圆石，其余查冻结配方。
    private void freeze(ServerLevel level, BlockPos pos, BlockState state, Progress progress, Lit lit, LightTuning tuning) {
        if (unbreakable(level, pos, state)) return;
        BlockState result = null;
        if (state.getBlock() instanceof LiquidBlock) {
            var fluid = state.getFluidState().getType();
            if (fluid == Fluids.WATER) result = Blocks.ICE.defaultBlockState();
            else if (fluid == Fluids.LAVA) result = Blocks.OBSIDIAN.defaultBlockState();
            else if (fluid == Fluids.FLOWING_LAVA) result = Blocks.COBBLESTONE.defaultBlockState();
        }
        if (result == null)
            for (FreezeRecipe recipe : level.getRecipeManager().getAllRecipesFor(HexalRecipeTypes.Companion.getFREEZE_TYPE()))
                if (recipe.matches(state)) {
                    result = CopyProperties.copyProperties(state, recipe.getResult());
                    break;
                }
        if (result == null) return;
        progress.freeze += lit.amount[LightColor.CYAN];
        if (progress.freeze < tuning.cook - 1e-6) return;
        progress.freeze = 0;
        if (!allowed(level, pos, state, player(level, lit.owner))) return;
        level.setBlockAndUpdate(pos, result);
    }

    // 照原版破坏发事件，拒斥和其他保护模组能拦。
    private static boolean allowed(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        Player breaker = player != null ? player : FakePlayerFactory.getMinecraft(level);
        return !MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, breaker));
    }

    @SuppressWarnings("unchecked")
    private void accelerate(ServerLevel level, BlockPos pos, Progress progress, double n, LightTuning tuning) {
        progress.ticks += Math.min(1, n / tuning.accelerate);
        if (progress.ticks < 1 - 1e-6) return;
        progress.ticks -= 1;
        BlockState state = level.getBlockState(pos);
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity != null) {
            var ticker = state.getTicker(level, (BlockEntityType<BlockEntity>) entity.getType());
            if (ticker != null) ((BlockEntityTicker<BlockEntity>) ticker).tick(level, pos, state, entity);
        }
    }

    private void crack(ServerLevel level, BlockPos pos, Progress progress, int stage) {
        if (stage < 0 && progress.crack == 0) return;
        if (progress.crack == 0) progress.crack = --nextCrack;
        level.destroyBlockProgress(progress.crack, pos, stage);
    }

    private void forget(ServerLevel level, LightTuning tuning) {
        progresses.entrySet().removeIf(entry -> {
            if (++entry.getValue().dark <= tuning.blockMemory) return false;
            crack(level, entry.getKey(), entry.getValue(), -1);
            return true;
        });
    }
}
