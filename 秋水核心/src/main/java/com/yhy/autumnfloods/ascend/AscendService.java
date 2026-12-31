package com.yhy.autumnfloods.ascend;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** 升华：记录伤害值后的一段时间内，生命值只经伤害减少，最大生命值随实际掉血一起减少。按世界时间到期。 */
public final class AscendService {
    public static final AscendService INSTANCE = new AscendService();

    private record State(long until, float damage, float maxHealth) {}

    // 不能放进实体的持久数据，索命的白板会清空它。发包线程也会来读。
    private final Map<UUID, State> states = new ConcurrentHashMap<>();
    // 正在由伤害流程写入生命值的实体，以及写入前的生命值。
    private LivingEntity damaging;
    private float healthBefore;

    private AscendService() {}

    public void lock(LivingEntity entity, float damage, int ticks) {
        if (ticks <= 0 || !Float.isFinite(damage))
            throw new IllegalArgumentException("升华须给出有限的伤害值和大于 0 的刻数：" + damage + ", " + ticks);
        if (entity.level().isClientSide) return;
        states.put(entity.getUUID(), new State(now(entity) + ticks, damage, entity.getMaxHealth()));
    }

    /** 载入和重生复制数据时实体尚未加入世界，照常写入。 */
    public boolean locked(Entity entity) {
        if (!(entity instanceof LivingEntity) || entity.level().isClientSide || !entity.isAddedToWorld()) return false;
        State state = states.get(entity.getUUID());
        return state != null && now(entity) < state.until();
    }

    /** 锁定的伤害值；未锁定为 0。 */
    public float damage(LivingEntity entity) {
        State state = states.get(entity.getUUID());
        return state == null ? 0 : state.damage();
    }

    /** 锁定中的最大生命值（锁定时的值减去期间掉的血）；未锁定为当前最大生命值。 */
    public float maxHealth(LivingEntity entity) {
        State state = states.get(entity.getUUID());
        return state == null ? entity.getMaxHealth() : state.maxHealth();
    }

    /** 提前解除锁定，上限和客户端显示回到属性现值；原本未锁定时返回 false。 */
    public boolean release(LivingEntity entity) {
        if (entity.level().isClientSide || !states.containsKey(entity.getUUID())) return false;
        end(entity);
        return true;
    }

    public void clear(LivingEntity entity) {
        if (!entity.level().isClientSide) states.remove(entity.getUUID());
    }

    void clearAll() {
        states.clear();
    }

    /** 到期后让上限和客户端显示回到属性现值。 */
    void expire(LivingEntity entity) {
        if (states.isEmpty()) return;
        State state = states.get(entity.getUUID());
        if (state == null || now(entity) < state.until()) return;
        end(entity);
    }

    private void end(LivingEntity entity) {
        states.remove(entity.getUUID());
        syncAttributes(entity);
        entity.setHealth(entity.getHealth());
    }

    private static void syncAttributes(LivingEntity entity) {
        if (!(entity instanceof ServerPlayer player)) return;
        // 从没改过最大生命的玩家没有这个属性实例，不先建出来，包里就不带它。
        player.getAttribute(Attributes.MAX_HEALTH);
        player.connection.send(new ClientboundUpdateAttributesPacket(player.getId(),
                player.getAttributes().getSyncableAttributes()));
    }

    public void damageStart(LivingEntity entity) {
        damaging = entity;
        healthBefore = entity.getHealth();
    }

    /** 按生命值的实际变化扣最大生命，护甲和吸收挡掉的部分不在其中。 */
    public void damageEnd(LivingEntity entity) {
        damaging = null;
        float lost = healthBefore - entity.getHealth();
        if (lost <= 0 || !locked(entity)) return;
        states.computeIfPresent(entity.getUUID(),
                (id, state) -> new State(state.until(), state.damage(), state.maxHealth() - lost));
        syncAttributes(entity);
    }

    public boolean isDamaging(Entity entity) {
        return damaging == entity;
    }

    private static long now(Entity entity) {
        return entity.getServer().overworld().getGameTime();
    }
}
