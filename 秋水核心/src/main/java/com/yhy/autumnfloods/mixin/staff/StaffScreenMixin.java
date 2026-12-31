package com.yhy.autumnfloods.mixin.staff;

import at.petrak.hexcasting.api.casting.eval.ResolvedPattern;
import at.petrak.hexcasting.api.casting.math.HexCoord;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.client.gui.GuiSpellcasting;
import at.petrak.hexcasting.common.msgs.IMessage;
import at.petrak.hexcasting.common.msgs.MsgNewSpellPatternC2S;
import at.petrak.hexcasting.xplat.IClientXplatAbstractions;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.yhy.autumnfloods.staff.StaffAccess;
import com.yhy.autumnfloods.staff.StaffSession;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec2;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 只给独占屏幕的法杖界面挂会话；嵌在别的界面里的不接管，编辑器用 embed 另接。 */
@Mixin(GuiSpellcasting.class)
abstract class StaffScreenMixin implements StaffAccess {
    @Unique
    private StaffSession autumnfloods$session;

    @Unique
    private Consumer<HexPattern> autumnfloods$sink;
    @Unique
    private int autumnfloods$lineColor;
    @Unique
    private int autumnfloods$dotColor;

    @Shadow(remap = false)
    private InteractionHand handOpenedWith;
    @Shadow(remap = false)
    private List<ResolvedPattern> patterns;
    @Shadow(remap = false)
    private Set<HexCoord> usedSpots;

    @Shadow(remap = false)
    private List<CompoundTag> cachedStack;
    @Shadow(remap = false)
    private CompoundTag cachedRavenmind;
    @Shadow(remap = false)
    private int parenCount;

    @Shadow(remap = false)
    public void calculateIotaDisplays() {
        throw new AssertionError();
    }

    @Shadow(remap = false)
    private boolean drawEnd() {
        throw new AssertionError();
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void autumnfloods$init(CallbackInfo info) {
        var gui = (GuiSpellcasting) (Object) this;
        // 缩放窗口和从手册返回会重复 init，保留原会话
        if (autumnfloods$session == null && Minecraft.getInstance().screen == gui)
            autumnfloods$session = new StaffSession(gui);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void autumnfloods$render(GuiGraphics graphics, int x, int y, float delta, CallbackInfo info) {
        if (autumnfloods$session != null) autumnfloods$session.render(graphics, x, y);
    }

    @Inject(method = "drawStart", at = @At("HEAD"), cancellable = true, remap = false)
    private void autumnfloods$drawStart(double x, double y, CallbackInfoReturnable<Boolean> info) {
        if (autumnfloods$session != null && autumnfloods$session.blocksDrawing()) info.setReturnValue(false);
    }

    @WrapWithCondition(method = "drawEnd", remap = false, at = @At(value = "INVOKE", remap = false, target =
            "Lat/petrak/hexcasting/xplat/IClientXplatAbstractions;sendPacketToServer(Lat/petrak/hexcasting/common/msgs/IMessage;)V"))
    private boolean autumnfloods$capture(IClientXplatAbstractions sender, IMessage message) {
        if (autumnfloods$sink == null || !(message instanceof MsgNewSpellPatternC2S spell)) return true;
        patterns.clear();
        usedSpots.clear();
        autumnfloods$sink.accept(spell.pattern());
        return false;
    }

    @WrapWithCondition(method = "init", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/sounds/SoundManager;play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V"))
    private boolean autumnfloods$quiet(SoundManager manager, SoundInstance sound) {
        return autumnfloods$sink == null;
    }

    // 以下两处只在嵌入时换色：原版颜色是给暗背景配的
    @WrapOperation(method = "render", at = @At(value = "INVOKE", remap = false, target =
            "Lat/petrak/hexcasting/client/render/RenderLib;drawSpot(Lorg/joml/Matrix4f;Lnet/minecraft/world/phys/Vec2;FFFFF)V"))
    private void autumnfloods$spot(Matrix4f matrix, Vec2 point, float radius, float red, float green, float blue,
            float alpha, Operation<Void> original) {
        if (autumnfloods$sink == null) {
            original.call(matrix, point, radius, red, green, blue, alpha);
            return;
        }
        // 原版 alpha 即离鼠标的远近；浅底上给远处格点留下底色
        original.call(matrix, point, 0.8F + alpha, (autumnfloods$dotColor >> 16 & 255) / 255F,
                (autumnfloods$dotColor >> 8 & 255) / 255F, (autumnfloods$dotColor & 255) / 255F, 0.5F + 0.45F * alpha);
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE", remap = false, target =
            "Lat/petrak/hexcasting/client/render/RenderLib;drawPatternFromPoints(Lorg/joml/Matrix4f;Ljava/util/List;Ljava/util/Set;ZIIFFFD)V"))
    private void autumnfloods$line(Matrix4f matrix, List<Vec2> points, Set<Integer> duplicates, boolean drawLast,
            int tail, int head, float flow, float readability, float lastSegment, double seed,
            Operation<Void> original) {
        if (autumnfloods$sink != null) {
            tail = autumnfloods$lineColor;
            head = autumnfloods$lineColor;
        }
        original.call(matrix, points, duplicates, drawLast, tail, head, flow, readability, lastSegment, seed);
    }

    @Override
    public void autumnfloods$embed(Consumer<HexPattern> sink, int lineColor, int dotColor) {
        autumnfloods$sink = sink;
        autumnfloods$lineColor = lineColor;
        autumnfloods$dotColor = dotColor;
    }

    // 画笔状态是私有内部类，没法用 @Shadow 声明类型，按字段名反射读取
    @Unique
    private Object autumnfloods$drawing(String kind, String field) {
        try {
            var holder = GuiSpellcasting.class.getDeclaredField("drawState");
            holder.setAccessible(true);
            var state = holder.get(this);
            if (!state.getClass().getSimpleName().equals(kind)) return null;
            var value = state.getClass().getDeclaredField(field);
            value.setAccessible(true);
            return value.get(state);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }

    @Override
    public StaffSession autumnfloods$session() {
        return autumnfloods$session;
    }

    @Override
    public InteractionHand autumnfloods$hand() {
        return handOpenedWith;
    }

    @Override
    public List<ResolvedPattern> autumnfloods$patterns() {
        return patterns;
    }

    @Override
    public Set<HexCoord> autumnfloods$usedSpots() {
        return usedSpots;
    }

    @Override
    public HexCoord autumnfloods$clickedSpot() {
        return (HexCoord) autumnfloods$drawing("JustStarted", "start");
    }

    @Override
    public HexPattern autumnfloods$draft() {
        return (HexPattern) autumnfloods$drawing("Drawing", "wipPattern");
    }

    @Override
    public void autumnfloods$show(List<CompoundTag> stack, CompoundTag ravenmind, int parens) {
        cachedStack = stack;
        cachedRavenmind = ravenmind;
        parenCount = parens;
        calculateIotaDisplays();
    }

    @Override
    public void autumnfloods$stopDrawing() {
        drawEnd();
    }
}
