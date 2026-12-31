package com.yhy.autumnfloods.staff;

import at.petrak.hexcasting.api.casting.eval.ResolvedPattern;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.client.gui.GuiSpellcasting;
import at.petrak.hexcasting.common.lib.HexSounds;
import com.yhy.autumnfloods.patternsearch.GridSearch;
import com.yhy.autumnfloods.patternsearch.Manuals;
import com.yhy.autumnfloods.patternsearch.PatternCatalog;
import com.yhy.autumnfloods.patternsearch.Tooltips;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import vazkii.patchouli.api.PatchouliAPI;

/** 一个法杖界面上的搜索、放置与悬停。搜索框和放置预览至多存在一个。 */
public final class StaffSession {
    private static final long HOVER_DELAY = 500;

    private final GuiSpellcasting gui;
    private final StaffAccess access;
    private final GridSearch search;
    private @Nullable Placement placement;
    private @Nullable ResolvedPattern hovered;
    private long hoveredSince;
    private int mouseX;
    private int mouseY;

    public StaffSession(GuiSpellcasting gui) {
        this.gui = gui;
        this.access = (StaffAccess) (Object) gui;
        this.search = new GridSearch(gui, (info, spot) -> placement = new Placement(gui, info, spot));
        GridPan.resetIfEmpty(access.autumnfloods$patterns(), gui.hexSize(), gui.width, gui.height);
    }

    private boolean idle() {
        return !search.open() && placement == null && access.autumnfloods$draft() == null
                && access.autumnfloods$clickedSpot() == null;
    }

    /** 搜索框打了字或正在放置时，不让法杖开始画线。 */
    public boolean blocksDrawing() {
        return placement != null || search.typed();
    }

    public void render(GuiGraphics graphics, int x, int y) {
        if (x != mouseX || y != mouseY) {
            mouseX = x;
            mouseY = y;
            if (placement != null) placement.follow(x, y);
        }

        var draft = access.autumnfloods$draft();
        if (draft != null) {
            search.close();
            placement = null;
            tooltip(graphics, x, y, draft);
        }
        search.update(access.autumnfloods$clickedSpot(), draft != null || placement != null, x, y);

        if (placement != null) placement.render(graphics);
        else search.render(graphics);

        var under = idle() ? patternAt(x, y) : null;
        if (under != hovered) {
            hovered = under;
            hoveredSince = Util.getMillis();
        } else if (hovered != null && Util.getMillis() - hoveredSince > HOVER_DELAY) {
            tooltip(graphics, x, y, hovered.getPattern());
        }
        hints(graphics);
    }

    private void tooltip(GuiGraphics graphics, int x, int y, HexPattern pattern) {
        var info = PatternCatalog.identify(pattern);
        // 未解锁的按无名笔画显示，免得把人引向还没学到的图案
        if (info != null && PatternCatalog.locked(info)) info = null;
        Tooltips.pattern(graphics, x, y, pattern.anglesSignature(), info, null, gui.width, gui.height);
    }

    private @Nullable ResolvedPattern patternAt(int x, int y) {
        var coord = gui.pxToCoord(new Vec2(x, y));
        return access.autumnfloods$patterns().stream()
                .filter(drawn -> drawn.getPattern().positions(drawn.getOrigin()).contains(coord))
                .findFirst().orElse(null);
    }

    /** 返回是否拦下按键。 */
    boolean key(int key, int modifiers) {
        var control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (!search.open() && placement == null) return false;
            cancel();
            return true;
        }
        // 放置时只认鼠标，搜索时按键归搜索框，其他按键一律吞掉
        if (placement != null) return true;
        if (search.open()) {
            search.key(key, control);
            return true;
        }
        // 空闲时只拦自己用到的键，其余留给原界面和别的模组
        return idle() && modifiers == 0 && idleKey(key);
    }

    private boolean idleKey(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_W -> GridPan.move(-1);
            case GLFW.GLFW_KEY_S -> GridPan.move(1);
            case GLFW.GLFW_KEY_A -> StaffNetwork.request(access.autumnfloods$hand(), false);
            case GLFW.GLFW_KEY_D -> StaffNetwork.request(access.autumnfloods$hand(), true);
            case GLFW.GLFW_KEY_SPACE -> openManual();
            default -> {
                return false;
            }
        }
        return true;
    }

    /** 按服务端的法杖数据重排界面。 */
    void show(CompoundTag view, boolean cleared) {
        var patterns = access.autumnfloods$patterns();
        var used = access.autumnfloods$usedSpots();
        patterns.clear();
        used.clear();
        for (var tag : view.getList("patterns", Tag.TAG_COMPOUND)) {
            var drawn = ResolvedPattern.fromNBT((CompoundTag) tag);
            patterns.add(drawn);
            used.addAll(drawn.getPattern().positions(drawn.getOrigin()));
        }
        access.autumnfloods$show(view.getList("stack", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast).toList(),
                view.contains("ravenmind") ? view.getCompound("ravenmind") : null, view.getInt("parens"));
        hovered = null;
        if (cleared) {
            GridPan.reset();
            Minecraft.getInstance().player.playSound(HexSounds.STAFF_RESET, 1, 1);
        }
    }

    /** 返回是否拦下字符。 */
    boolean character(char character) {
        if (!search.open()) return placement != null;
        access.autumnfloods$stopDrawing();
        search.type(character);
        return true;
    }

    /** 返回是否拦下点击；用来确认或取消的这一下不能再让法杖起笔。 */
    boolean click(int button) {
        if (placement != null) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) confirm();
            else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) cancel();
            return true;
        }
        if (!search.typed()) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) cancel();
        return true;
    }

    /** 返回是否拦下滚轮。 */
    boolean scroll(int delta) {
        if (placement != null) return true;
        if (!search.open()) return false;
        search.scroll(delta);
        return true;
    }

    private void confirm() {
        if (placement.cast()) placement = null;
    }

    private void cancel() {
        access.autumnfloods$stopDrawing();
        search.close();
        placement = null;
    }

    private void openManual() {
        var under = patternAt(mouseX, mouseY);
        var info = under == null ? null : PatternCatalog.identify(under.getPattern());
        var pages = info == null ? List.<Manuals.Page>of() : info.pages();
        if (pages.isEmpty()) {
            StaffClient.returnAfterManual(gui);
            PatchouliAPI.get().openBookGUI(Manuals.AUTUMN);
        } else {
            StaffClient.openManual(gui, pages.get(0));
        }
    }

    private void hints(GuiGraphics graphics) {
        var hints = new LinkedHashMap<String, String>();
        if (placement != null) {
            hints.put("lmb", "cast");
            hints.put("drag", "move");
            hints.put("rmb", "cancel");
        } else if (search.open()) {
            hints.put("type", "search");
            if (search.typed()) {
                hints.put("tab", "cast");
                hints.put("wheel", "scroll");
                hints.put("left/right", "scroll_definitions");
            }
        } else if (access.autumnfloods$draft() != null) {
            hints.put("lmb", "cast");
        } else {
            hints.put("lmb", "draw_start");
            hints.put("w/s", "pan");
            hints.put("a", "dispel");
            hints.put("d", "reset");
            hints.put("space", "docs");
        }
        var font = Minecraft.getInstance().font;
        var y = gui.height - 16;
        for (var hint : hints.entrySet()) {
            graphics.drawString(font, keys(hint.getKey()).append(" ")
                    .append(Component.translatable("autumnfloods.patternsearch.hint." + hint.getValue())
                            .withStyle(ChatFormatting.DARK_GRAY)), 6, y, 0xFFFFFF);
            y -= 10;
        }
        graphics.drawString(font, Component.translatable("autumnfloods.patternsearch.hint.current_row",
                GridPan.rows()), 6, y, 0xFFFFFF);
    }

    /** 单个字母原样显示，其余键名走翻译。 */
    private static MutableComponent keys(String spec) {
        var result = Component.empty();
        var keys = spec.split("/");
        for (var i = 0; i < keys.length; i++) {
            if (i > 0) result.append("/");
            result.append((keys[i].length() == 1 ? Component.literal(keys[i])
                    : Component.translatable("autumnfloods.patternsearch.key." + keys[i]))
                    .withStyle(ChatFormatting.GRAY));
        }
        return result;
    }
}
