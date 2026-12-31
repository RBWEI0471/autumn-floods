package com.yhy.autumnfloods.view.client;

import com.yhy.autumnfloods.AutumnFloods;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class ViewClient {
    private static int target = -1;
    private static ClientLevel level;
    private static Vec3 goal;
    private static int steps;

    private ViewClient() {}

    public static boolean viewing() {
        return target >= 0 && Minecraft.getInstance().level == level;
    }

    public static void apply(int entity) {
        if (entity < 0) {
            reset();
            return;
        }
        target = entity;
        goal = null;
        level = Minecraft.getInstance().level;
        follow();
    }

    private static void reset() {
        if (target < 0) return;
        target = -1;
        var minecraft = Minecraft.getInstance();
        if (minecraft.player != null) minecraft.setCameraEntity(minecraft.player);
        level = null;
    }

    private static void follow() {
        var minecraft = Minecraft.getInstance();
        Entity camera = level.getEntity(target);
        if (camera != null && minecraft.getCameraEntity() != camera) {
            minecraft.setCameraEntity(camera);
            goal = camera.position();
            steps = 0;
        }
    }

    // 咒灵自身、拖尾、施法和链接都用同一种咒法粒子，按位置挡掉就不必逐个来源处理。
    private static final double HIDE_RANGE = 4;

    /** 这一点是否贴着镜头：镜头平滑会落后于服务端位置，两处都算。 */
    public static boolean nearCamera(double x, double y, double z) {
        if (!viewing()) return false;
        var camera = level.getEntity(target);
        return camera != null && camera.position().distanceToSqr(x, y, z) < HIDE_RANGE * HIDE_RANGE
                || goal != null && goal.distanceToSqr(x, y, z) < HIDE_RANGE * HIDE_RANGE;
    }

    /** 记下服务端发来的镜头实体位置，改由客户端逐刻靠过去。 */
    public static boolean redirectMove(Entity entity, double x, double y, double z) {
        if (!viewing() || entity.getId() != target) return false;
        goal = new Vec3(x, y, z);
        steps = 3;
        return true;
    }

    // 原版对这类实体收到位置就直接瞬移，客户端的咒灵又在自己走，镜头会来回抖；
    // 这里在实体运算之后只按服务端位置插值。
    private static void smooth() {
        var camera = level.getEntity(target);
        if (camera == null || goal == null) return;
        Vec3 from = new Vec3(camera.xo, camera.yo, camera.zo);
        camera.setPos(steps > 1 ? from.add(goal.subtract(from).scale(1.0 / steps)) : goal);
        if (steps > 0) steps--;
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (target < 0) return;
        if (event.phase == TickEvent.Phase.END) {
            if (viewing() && !Minecraft.getInstance().isPaused()) smooth();
            return;
        }
        var player = Minecraft.getInstance().player;
        if (player == null || Minecraft.getInstance().level != level) {
            reset();
            return;
        }
        follow();
        // 镜头不在自己身上时原版不刷新移动输入，不清掉的话身体会一直往前走。
        player.xxa = 0;
        player.zza = 0;
        player.setJumping(false);
    }

    // 身体不响应移动、跳跃（含双击飞行）；潜行保留用于退出。脚本自定义的按键读的是按键本身，不受影响。
    @SubscribeEvent
    public static void input(MovementInputUpdateEvent event) {
        if (!viewing()) return;
        var input = event.getInput();
        input.forwardImpulse = 0;
        input.leftImpulse = 0;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
    }

    @SubscribeEvent
    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (!viewing() || player == null || minecraft.getCameraEntity() == player) return;
        event.setYaw(player.getViewYRot((float) event.getPartialTick()));
        event.setPitch(player.getViewXRot((float) event.getPartialTick()));
    }

    // 雾和天空的夜视提亮原版只认生物镜头，这里按同样的算法补上。
    @SubscribeEvent
    public static void fog(ViewportEvent.ComputeFogColor event) {
        if (!viewing()) return;
        float red = event.getRed(), green = event.getGreen(), blue = event.getBlue();
        float max = Math.max(red, Math.max(green, blue));
        if (red <= 0 || green <= 0 || blue <= 0) return;
        event.setRed(red / max);
        event.setGreen(green / max);
        event.setBlue(blue / max);
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent event) {
        if (viewing()) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        target = -1;
        level = null;
    }
}
