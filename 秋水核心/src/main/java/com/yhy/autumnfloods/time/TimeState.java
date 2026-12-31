package com.yhy.autumnfloods.time;

import java.util.ArrayDeque;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;

// 每个维度保存时钟与延迟事件；全服时停状态由主世界持有。
public final class TimeState {
    public final Level level;
    public long lastClientRevision;
    public TimeState(Level level) { this.level = level; }
    // Independent server-tick clock for KubeJS tasks, including while world time is frozen.
    public static long rawServerTime(MinecraftServer server) {
        Level overworld = server.overworld();
        if (overworld == null) return 0L;
        TimeState state = TimeHooks.state(overworld);
        int tick = server.getTickCount();
        if (!state.serverClockReady) {
            state.serverClock = overworld.getLevelData().getGameTime();
            state.serverClockReady = true;
        } else {
            state.serverClock += Integer.toUnsignedLong(tick - state.lastServerTick);
        }
        state.lastServerTick = tick;
        return state.serverClock;
    }
    private boolean serverClockReady;
    private int lastServerTick;
    private long serverClock;
    public UUID caster;
    public long startedNanos;
    public long deadlineNanos;
    private LivingEntity casterActor;
    private String key;
    private boolean casterDrains;
    public long stateRevision;
    private ArrayDeque<Runnable> pendingEvents;

    // The overworld owns the server-wide state; client levels keep their packet snapshot.
    public TimeState state() {
        Level world = this.level;
        MinecraftServer server = world.isClientSide ? null : world.getServer();
        Level owner = server == null ? null : server.overworld();
        return owner == null ? this : TimeHooks.state(owner);
    }

    public UUID getCaster() { return state().caster; }
    public String getKey() { return state().key; }
    public long getRevision() { return state().stateRevision; }

    public boolean timeStopped() {
        TimeState state = state();
        if (state != this) return state.timeStopped();
        if (startedNanos == 0L) return false;
        if (System.nanoTime() >= deadlineNanos) {
            end(true);
            return false;
        }
        return true;
    }

    /** seconds 为现实时间秒数，Infinity 表示不限时；drains 为真时施法者的行动速度在时停中按每 20 秒 1.0 下降。 */
    public boolean startTime(String key, Player player, double seconds, boolean drains) {
        TimeState state = state();
        if (state != this) return state.startTime(key, player, seconds, drains);
        if (timeStopped() || (player != null && !player.isAlive())) return false;
        long now = System.nanoTime();
        long length = (long)(seconds * 1_000_000_000.0);
        this.key = key;
        casterDrains = drains;
        caster = player == null ? null : player.getUUID();
        casterActor = player;
        startedNanos = now;
        deadlineNanos = length >= Long.MAX_VALUE - Math.max(0L, now) ? Long.MAX_VALUE : now + length;
        if (player != null) {
            ActorState actor = TimeHooks.actor(player);
            actor.setReserve(actor.reserveAt(now), drains, now);
        }
        stateRevision++;
        return true;
    }

    public void releaseTime() {
        end(false);
    }

    private void end(boolean expired) {
        TimeState state = state();
        if (state != this) { state.end(expired); return; }
        if (startedNanos == 0L) return;
        setCasterActor();
        long releasedAt = Math.min(System.nanoTime(), deadlineNanos);
        LivingEntity ended = casterActor;
        if (ended != null) {
            ActorState actor = TimeHooks.actor(ended);
            actor.setReserve(actor.reserveAt(releasedAt), false, releasedAt);
            actor.saveReserve();
        }
        String endedKey = key;
        UUID endedCaster = caster;
        startedNanos = 0L;
        deadlineNanos = 0L;
        caster = null;
        casterActor = null;
        key = null;
        stateRevision++;
        if (!(this.level).isClientSide)
            MinecraftForge.EVENT_BUS.post(new TimeStopEndEvent(this.level, endedKey, endedCaster, (Player)ended, expired));
    }

    /** 修改玩家的时停中行动速度；时停中的施法者保持原有的下降状态。 */
    public void setSpeed(Player player, double speed) {
        TimeState state = state();
        ActorState actor = TimeHooks.actor(player);
        boolean falling = state.timeStopped() && state.casterDrains && player.getUUID().equals(state.caster);
        actor.setReserve(speed, falling, System.nanoTime());
        actor.saveReserve();
        state.stateRevision++;
    }

    public void flushTime() {
        releaseTime();
        while (pendingEvents != null && !pendingEvents.isEmpty()) pendingEvents.removeFirst().run();
    }

    public static void beforeStop(MinecraftServer server) {
        for (Level world : server.getAllLevels()) TimeHooks.flush(world);
    }

    public long remainingMillis() {
        TimeState state = state();
        if (state != this) return state.remainingMillis();
        if (!timeStopped()) return 0L;
        // -1 表示不限时。
        if (deadlineNanos == Long.MAX_VALUE) return -1L;
        return Math.max(0L, (deadlineNanos - System.nanoTime()) / 1_000_000L);
    }

    public void setCasterActor() {
        TimeState state = state();
        if (state != this) { state.setCasterActor(); return; }
        if (caster == null) { casterActor = null; return; }
        Level world = this.level;
        Player player = null;
        MinecraftServer server = world.isClientSide ? null : world.getServer();
        if (server == null) player = world.getPlayerByUUID(caster);
        else for (Level level : server.getAllLevels()) {
            player = level.getPlayerByUUID(caster);
            if (player != null) break;
        }
        if (player != null || (casterActor != null && !casterActor.getUUID().equals(caster)))
            casterActor = player;
    }

    public void beginTick() {
        if (state() == this) setCasterActor();
        boolean stopped = timeStopped();
        for (Player player : (this.level).players()) {
            (TimeHooks.actor((LivingEntity)player)).advanceActions(actionSpeed(player));
        }
        if (!stopped) {
            while (pendingEvents != null && !pendingEvents.isEmpty()) {
                pendingEvents.removeFirst().run();
            }
        }
    }

    public double actionSpeed(Entity entity) {
        TimeState state = state();
        if (state != this) return state.actionSpeed(entity);
        if (entity instanceof Player) return TimeHooks.actor((LivingEntity)entity).reserve();
        return timeStopped() ? 0.0 : 1.0;
    }

    public static int counterStep(Entity entity) {
        TimeState world = TimeHooks.state(entity.level());
        if (!world.allowPlayerAction(entity)) return 0;
        return !(entity instanceof Player) || world.actionSpeed(entity) >= 1.0 ||
            (TimeHooks.actor((LivingEntity)entity)).actionFrame ? 1 : 0;
    }

    public static Vec3 scaleMovement(Entity entity, MoverType type, Vec3 movement) {
        if (type != MoverType.SELF) return movement;
        return movement.scale((TimeHooks.state(entity.level())).actionSpeed(entity));
    }

    public static float destroySpeed(Entity entity) {
        TimeState world = TimeHooks.state(entity.level());
        return world.level.isClientSide ? (float)world.actionSpeed(entity) : 1.0F;
    }

    public boolean allowPlayerAction(Entity entity) {
        return !timeStopped() || entity instanceof Player;
    }

    public boolean hasSlowPlayers() {
        for (Player player : (this.level).players()) {
            if ((TimeHooks.actor((LivingEntity)player)).reserve() < 1.0) return true;
        }
        return false;
    }

    public CompoundTag ratesSnapshot() {
        CompoundTag rates = new CompoundTag();
        for (Player player : (this.level).players()) {
            CompoundTag rate = new CompoundTag();
            rate.putDouble("speed", (TimeHooks.actor((LivingEntity)player)).reserve());
            rate.putBoolean("falling", timeStopped() && state().casterDrains && player.getUUID().equals(getCaster()));
            rates.put(player.getUUID().toString(), rate);
        }
        return rates;
    }

    private void enqueue(Runnable event) {
        if (pendingEvents == null) pendingEvents = new ArrayDeque<>();
        pendingEvents.addLast(event);
    }

    public boolean deferNeighbor(int kind, BlockState state, BlockPos pos, Block block,
                                     BlockPos from, Direction direction, boolean moving) {
        if (!timeStopped()) return false;
        Level world = this.level;
        BlockPos immutable = pos.immutable();
        BlockPos immutableFrom = from == null ? null : from.immutable();
        enqueue(() -> {
            switch (kind) {
                case 0 -> world.updateNeighborsAt(immutable, block);
                case 1 -> world.updateNeighborsAtExceptFromFacing(immutable, block, direction);
                case 2 -> world.neighborChanged(immutable, block, immutableFrom);
                // 按现状重放：时停中被拆掉的比较器不能照旧状态再掉一次。
                case 3 -> world.neighborChanged(world.getBlockState(immutable), immutable, block, immutableFrom, moving);
                default -> throw new IllegalStateException("Unknown neighbor notification");
            }
        });
        return true;
    }

    public boolean deferGameEvent(GameEvent event, Vec3 pos, GameEvent.Context context) {
        if (!timeStopped()) return false;
        Level world = this.level;
        enqueue(() -> world.gameEvent(event, pos, context));
        return true;
    }


}
