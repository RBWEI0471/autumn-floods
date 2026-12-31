package com.yhy.autumnfloods.apparition;

import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.stealth.StealthService;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 屏幕绘图：按观看者和字符串键保存图形，同步给该玩家的客户端绘制。下线、死亡时清空，不存档。
 * 屏幕点为 4 个数：屏宽、屏高的比例 (fx, fy)，再加以屏高 1/81 为单位的偏移 (dx, dy)。
 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class ApparitionService {
    public static final ApparitionService INSTANCE = new ApparitionService();
    static final int TEXT = 0, PATH = 1, CIRCLE = 2;
    static final int SCREEN = 0, POSITION = 1, ENTITY = 2;
    private static final Map<UUID, Map<String, Figure>> figures = new HashMap<>();

    private static final class Figure {
        final CompoundTag shape = new CompoundTag();
        int color = 0xFFFFFF;
        double size = 1;
        long expires = Long.MAX_VALUE;
        int anchor = SCREEN;
        String dimension = "";
        Vec3 position = Vec3.ZERO;
        UUID entity;
        int entityId = -1;
        boolean visible = true;
    }

    private ApparitionService() {}

    public void text(ServerPlayer viewer, String key, String text, List<?> point) {
        Figure figure = new Figure();
        figure.shape.putInt("kind", TEXT);
        figure.shape.putString("text", text);
        figure.shape.put("points", points(point));
        put(viewer, key, figure);
    }

    /** 同 {@link #text}，内容是文本组件，翻译键由观看者的客户端解析；超出屏宽时换行，
     * 字号取最接近的整数倍像素。 */
    public void component(ServerPlayer viewer, String key, Component text, List<?> point) {
        Figure figure = new Figure();
        figure.shape.putInt("kind", TEXT);
        figure.shape.putString("json", Component.Serializer.toJson(text));
        figure.shape.put("points", points(point));
        put(viewer, key, figure);
    }

    /** points 为依次排列的屏幕点：一个是点，两个是线段，更多是折线。anchor 为 null、level 中的 Vec3 或实体。 */
    public void path(ServerPlayer viewer, String key, List<?> points, Level level, Object anchor) {
        Figure figure = new Figure();
        figure.shape.putInt("kind", PATH);
        figure.shape.put("points", points(points));
        anchor(figure, level, anchor);
        put(viewer, key, figure);
    }

    public void circle(ServerPlayer viewer, String key, List<?> center, double radius, Level level, Object anchor) {
        Figure figure = new Figure();
        figure.shape.putInt("kind", CIRCLE);
        figure.shape.put("points", points(center));
        figure.shape.putDouble("radius", radius);
        anchor(figure, level, anchor);
        put(viewer, key, figure);
    }

    public boolean style(ServerPlayer viewer, String key, int color, double seconds, double size) {
        Figure figure = find(viewer, key);
        if (figure == null) return false;
        figure.color = color;
        figure.size = size;
        figure.expires = Double.isInfinite(seconds) ? Long.MAX_VALUE
                : viewer.server.getTickCount() + (long) Math.ceil(seconds * 20);
        send(viewer, key, figure);
        return true;
    }

    public boolean has(ServerPlayer viewer, String key) {
        return find(viewer, key) != null;
    }

    public boolean remove(ServerPlayer viewer, String key) {
        var own = figures.get(viewer.getUUID());
        if (own == null || own.remove(key) == null) return false;
        sendRemove(viewer, key);
        if (own.isEmpty()) figures.remove(viewer.getUUID());
        return true;
    }

    public void clear(ServerPlayer viewer) {
        if (figures.remove(viewer.getUUID()) != null) sendClear(viewer);
    }

    private static Figure find(ServerPlayer viewer, String key) {
        var own = figures.get(viewer.getUUID());
        return own == null ? null : own.get(key);
    }

    private static ListTag points(List<?> values) {
        if (values.isEmpty() || values.size() % 4 != 0) throw new IllegalArgumentException("screen points");
        ListTag list = new ListTag();
        for (Object value : values) list.add(DoubleTag.valueOf(((Number) value).doubleValue()));
        return list;
    }

    private static void anchor(Figure figure, Level level, Object anchor) {
        if (anchor == null) return;
        if (anchor instanceof Vec3 position) {
            figure.anchor = POSITION;
            figure.dimension = level.dimension().location().toString();
            figure.position = position;
        } else if (anchor instanceof Entity entity) {
            figure.anchor = ENTITY;
            figure.entity = entity.getUUID();
            figure.visible = false;
        } else {
            throw new IllegalArgumentException("anchor");
        }
    }

    /** 同一键重画时沿用原有的颜色、大小和剩余时长。 */
    private static void put(ServerPlayer viewer, String key, Figure figure) {
        var own = figures.computeIfAbsent(viewer.getUUID(), id -> new LinkedHashMap<>());
        Figure previous = own.get(key);
        if (previous != null) {
            figure.color = previous.color;
            figure.size = previous.size;
            figure.expires = previous.expires;
        }
        own.put(key, figure);
        if (figure.anchor == ENTITY) track(viewer, figure);
        send(viewer, key, figure);
    }

    /** 返回可见性或位置是否变化。 */
    private static boolean track(ServerPlayer viewer, Figure figure) {
        Entity entity = viewer.serverLevel().getEntity(figure.entity);
        boolean visible = entity != null && !StealthService.INSTANCE.deep(entity);
        Vec3 position = visible ? entity.getEyePosition() : figure.position;
        int id = visible ? entity.getId() : -1;
        boolean changed = visible != figure.visible || id != figure.entityId || !position.equals(figure.position);
        figure.visible = visible;
        figure.entityId = id;
        figure.position = position;
        return changed;
    }

    private static void writeTracking(CompoundTag tag, Figure figure) {
        tag.putBoolean("visible", figure.visible);
        tag.putInt("entity", figure.entityId);
        tag.putDouble("x", figure.position.x);
        tag.putDouble("y", figure.position.y);
        tag.putDouble("z", figure.position.z);
    }

    private static CompoundTag message(String op, String key) {
        CompoundTag tag = new CompoundTag();
        tag.putString("op", op);
        tag.putString("key", key);
        return tag;
    }

    private static void send(ServerPlayer viewer, String key, Figure figure) {
        CompoundTag tag = message("put", key);
        tag.merge(figure.shape);
        tag.putInt("color", figure.color);
        tag.putDouble("size", figure.size);
        tag.putInt("anchor", figure.anchor);
        tag.putString("dimension", figure.dimension);
        writeTracking(tag, figure);
        ApparitionNetwork.send(viewer, tag);
    }

    private static void sendRemove(ServerPlayer viewer, String key) {
        ApparitionNetwork.send(viewer, message("remove", key));
    }

    private static void sendClear(ServerPlayer viewer) {
        ApparitionNetwork.send(viewer, message("clear", ""));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || figures.isEmpty()) return;
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        var viewers = figures.entrySet().iterator();
        while (viewers.hasNext()) {
            var own = viewers.next();
            ServerPlayer viewer = server.getPlayerList().getPlayer(own.getKey());
            if (viewer == null || !viewer.isAlive()) {
                if (viewer != null) sendClear(viewer);
                viewers.remove();
                continue;
            }
            var entries = own.getValue().entrySet().iterator();
            while (entries.hasNext()) {
                var entry = entries.next();
                Figure figure = entry.getValue();
                if (figure.expires <= now) {
                    sendRemove(viewer, entry.getKey());
                    entries.remove();
                } else if (figure.anchor == ENTITY && track(viewer, figure)) {
                    CompoundTag tag = message("track", entry.getKey());
                    writeTracking(tag, figure);
                    ApparitionNetwork.send(viewer, tag);
                }
            }
            if (own.getValue().isEmpty()) viewers.remove();
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        figures.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        figures.clear();
    }
}
