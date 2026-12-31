package com.yhy.autumnfloods.stealth;

import com.yhy.autumnfloods.KeyedData;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;

/** 两层隐身的服务端状态。深层不持久化，下线即清。 */
public final class StealthService {
    public static final StealthService INSTANCE = new StealthService();
    /** 玩家头部佩戴带此标签的物品时对生物隐藏。 */
    private static final TagKey<Item> HEADWEAR = ItemTags.create(new ResourceLocation("autumnfloods", "hides_from_mobs"));
    /** 脚本施加的对生物隐藏，按键记在实体的 Forge 数据里。 */
    static final String GRANTS = "autumnfloods:mob_hidden";
    /** 浅层造成伤害后现身的时长（刻）。 */
    private int damageRevealTicks = 120;

    // 发包线程也会读取。
    private final Set<UUID> deep = ConcurrentHashMap.newKeySet();
    private final Map<UUID, Long> revealed = new ConcurrentHashMap<>();

    private StealthService() {}

    public boolean deep(Entity entity) {
        return entity instanceof ServerPlayer && deep.contains(entity.getUUID());
    }

    public boolean deepId(UUID id) {
        return deep.contains(id);
    }

    public boolean anyDeep() {
        return !deep.isEmpty();
    }

    /** 当前对生物隐藏：深层；或戴隐藏头部物品的玩家、被脚本施加的生物，且不在现身时间内。 */
    public boolean hiddenFromMobs(Entity entity) {
        if (!(entity instanceof LivingEntity living) || entity.level().isClientSide) return false;
        if (deep(living)) return true;
        if (!(living instanceof ServerPlayer player && player.getItemBySlot(EquipmentSlot.HEAD).is(HEADWEAR))
                && !granted(living)) return false;
        Long until = revealed.get(living.getUUID());
        return until == null || now(living) >= until;
    }

    /** 以 key 对生物施加“对生物隐藏”，保持到撤销或实体死亡。 */
    public void hide(LivingEntity entity, String key) {
        require(entity, key);
        KeyedData.add(entity, GRANTS, key);
    }

    public boolean unhide(LivingEntity entity, String key) {
        require(entity, key);
        return KeyedData.remove(entity, GRANTS, key);
    }

    public boolean isHiding(LivingEntity entity, String key) {
        return KeyedData.has(entity, GRANTS, key);
    }

    boolean granted(LivingEntity entity) {
        return KeyedData.any(entity, GRANTS);
    }

    /** 主动现身 ticks 刻（覆盖原有现身时间，0 表示结束现身）。不影响深层。 */
    public void reveal(LivingEntity entity, int ticks) {
        if (ticks < 0) throw new IllegalArgumentException("现身刻数不能为负：" + ticks);
        if (entity.level().isClientSide) return;
        revealed.put(entity.getUUID(), now(entity) + ticks);
    }

    public int getDamageRevealTicks() {
        return damageRevealTicks;
    }

    /** 全局设置造成伤害后的现身刻数。 */
    public void setDamageRevealTicks(int ticks) {
        if (ticks < 0) throw new IllegalArgumentException("现身刻数不能为负：" + ticks);
        damageRevealTicks = ticks;
    }

    void revealByDamage(LivingEntity entity) {
        revealed.merge(entity.getUUID(), now(entity) + damageRevealTicks, Math::max);
    }

    void forgetReveal(UUID id) {
        revealed.remove(id);
    }

    private static void require(LivingEntity entity, String key) {
        if (key == null || key.isBlank()) throw new IllegalArgumentException("对生物隐藏需要非空的键");
        if (entity.level().isClientSide) throw new IllegalStateException("对生物隐藏只能在服务端施加和撤销");
    }

    private static long now(Entity entity) {
        return entity.getServer().overworld().getGameTime();
    }

    public void enter(ServerPlayer player) {
        if (deep(player)) return;
        deep.add(player.getUUID());
        refreshTracking(player);
        sendOthers(player, new ClientboundPlayerInfoRemovePacket(List.of(player.getUUID())));
    }

    public void leave(ServerPlayer player) {
        if (!deep.remove(player.getUUID())) return;
        // 客户端先要有玩家资料，才接受实体生成包。
        sendOthers(player, ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(player)));
        refreshTracking(player);
    }

    void forget(UUID id) {
        deep.remove(id);
        revealed.remove(id);
    }

    void clear() {
        deep.clear();
        revealed.clear();
    }

    private static void sendOthers(ServerPlayer player, Packet<?> packet) {
        for (ServerPlayer other : player.server.getPlayerList().getPlayers())
            if (other != player) other.connection.send(packet);
    }

    private static void refreshTracking(ServerPlayer player) {
        var level = player.serverLevel();
        var tracked = ((ChunkMapStealthAccess) level.getChunkSource().chunkMap)
                .autumnfloods$entityMap().get(player.getId());
        if (tracked != null) ((StealthTracked) tracked).autumnfloods$refresh(level.players());
    }
}
