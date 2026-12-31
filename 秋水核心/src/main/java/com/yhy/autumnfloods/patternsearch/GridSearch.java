package com.yhy.autumnfloods.patternsearch;

import at.petrak.hexcasting.api.casting.math.HexCoord;
import at.petrak.hexcasting.client.gui.GuiSpellcasting;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphics;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** 法杖网格上的“点格点后打字搜索”，法杖界面和编辑器共用。 */
public final class GridSearch {
    private final GuiSpellcasting gui;
    private final BiConsumer<PatternCatalog.Info, HexCoord> picked;
    private @Nullable SearchBox search;
    private int mouseX;
    private int mouseY;

    public GridSearch(GuiSpellcasting gui, BiConsumer<PatternCatalog.Info, HexCoord> picked) {
        this.gui = gui;
        this.picked = picked;
    }

    /** 搜索框是否开着，含刚点了格点还没打字。 */
    public boolean open() {
        return search != null;
    }

    public boolean typed() {
        return search != null && search.typed();
    }

    public void close() {
        search = null;
    }

    /** clicked 是点了格点还没拖开时的起点；blocked 时不新开搜索框。 */
    public void update(@Nullable HexCoord clicked, boolean blocked, int x, int y) {
        var moved = x != mouseX || y != mouseY;
        mouseX = x;
        mouseY = y;
        if (moved && search != null && clicked == null && search.abandoned(x, y)) search = null;
        if (!blocked && clicked != null && (search == null || !search.typed() && !search.spot.equals(clicked)))
            search = new SearchBox(gui, clicked);
    }

    public void render(GuiGraphics graphics) {
        if (search != null) search.render(graphics);
    }

    /** 搜索框开着时的按键；未打字时什么都不做。 */
    public void key(int key, boolean control) {
        if (!typed()) return;
        switch (key) {
            case GLFW.GLFW_KEY_BACKSPACE -> search.erase(control);
            case GLFW.GLFW_KEY_LEFT -> search.turnPage(-1);
            case GLFW.GLFW_KEY_RIGHT -> search.turnPage(1);
            case GLFW.GLFW_KEY_TAB -> {
                var chosen = search.chosen();
                if (chosen != null) {
                    var spot = search.spot;
                    search = null;
                    picked.accept(chosen, spot);
                }
            }
            default -> {
            }
        }
    }

    public void type(char character) {
        if (search != null) search.type(character);
    }

    public void scroll(int delta) {
        if (search != null) search.choose(-delta);
    }
}
