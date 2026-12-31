package com.yhy.autumnfloods.editor.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.yhy.autumnfloods.AutumnFloods;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/**
 * 代码区的等宽字体（JetBrains Mono）。按屏幕像素取字号、一比一贴到屏上，与界面缩放无关；
 * 它没有的字（中文等）用游戏字体占两格。坐标都是屏幕像素，调用时姿态须已缩到一单位一像素。
 */
final class MonoFont {
    private static final ResourceLocation SOURCE =
            new ResourceLocation(AutumnFloods.ID, "font/jetbrains_mono_regular.ttf");
    private static final ResourceLocation ATLAS = new ResourceLocation(AutumnFloods.ID, "code_font");
    private static final int SIZE = 1024;

    /** 图集里一个字：贴图位置、大小和相对笔位的偏移。 */
    private record Glyph(int u, int v, int width, int height, int left, int top) {}

    private static @Nullable MonoFont instance;

    private final STBTTFontinfo info;
    private final DynamicTexture texture = new DynamicTexture(new NativeImage(SIZE, SIZE, true));
    private final Map<Integer, Glyph> glyphs = new HashMap<>();
    private final int advanceUnits;
    private final int ascent;
    private final int descent;
    /** 一格宽、一行高、基线到行顶，单位像素。 */
    private int cell;
    private int line;
    private int baseline;
    private float scale;
    private int shelfX = 1;
    private int shelfY = 1;
    private int shelfHeight;
    private boolean stale;

    private MonoFont(ByteBuffer data) {
        info = STBTTFontinfo.create();
        if (!STBTruetype.stbtt_InitFont(info, data)) throw new IllegalStateException("字体读不出来");
        try (var stack = MemoryStack.stackPush()) {
            var first = stack.mallocInt(1);
            var second = stack.mallocInt(1);
            STBTruetype.stbtt_GetCodepointHMetrics(info, 'm', first, second);
            advanceUnits = first.get(0);
            var gap = stack.mallocInt(1);
            STBTruetype.stbtt_GetFontVMetrics(info, first, second, gap);
            ascent = first.get(0);
            descent = second.get(0);
        }
        Minecraft.getInstance().getTextureManager().register(ATLAS, texture);
    }

    /** 随核心打包的字体，读一次后常驻。 */
    static MonoFont get() {
        if (instance != null) return instance;
        try (var stream = Minecraft.getInstance().getResourceManager().open(SOURCE)) {
            var bytes = stream.readAllBytes();
            // 字体数据随进程存活，STB 一直引用它
            var data = MemoryUtil.memAlloc(bytes.length);
            data.put(bytes).flip();
            instance = new MonoFont(data);
        } catch (IOException exception) {
            throw new UncheckedIOException("读不出等宽字体 " + SOURCE, exception);
        }
        return instance;
    }

    void size(int cellWidth) {
        if (cellWidth == cell) return;
        cell = cellWidth;
        scale = cell / (float) advanceUnits;
        var tall = (ascent - descent) * scale;
        line = (int) Math.ceil(tall) + 1;
        baseline = Math.round((line - tall) / 2 + ascent * scale);
        clear();
    }

    int line() {
        return line;
    }

    boolean has(int codePoint) {
        return STBTruetype.stbtt_FindGlyphIndex(info, codePoint) != 0;
    }

    private void clear() {
        glyphs.clear();
        shelfX = 1;
        shelfY = 1;
        shelfHeight = 0;
        var image = texture.getPixels();
        if (image != null) image.fillRect(0, 0, SIZE, SIZE, 0);
        stale = true;
    }

    private Glyph glyph(int codePoint) {
        var known = glyphs.get(codePoint);
        if (known != null) return known;
        try (var stack = MemoryStack.stackPush()) {
            var x0 = stack.mallocInt(1);
            var y0 = stack.mallocInt(1);
            var x1 = stack.mallocInt(1);
            var y1 = stack.mallocInt(1);
            STBTruetype.stbtt_GetCodepointBitmapBox(info, codePoint, scale, scale, x0, y0, x1, y1);
            var width = x1.get(0) - x0.get(0);
            var height = y1.get(0) - y0.get(0);
            if (width <= 0 || height <= 0) {
                var blank = new Glyph(0, 0, 0, 0, 0, 0);
                glyphs.put(codePoint, blank);
                return blank;
            }
            if (shelfX + width + 1 > SIZE) {
                shelfX = 1;
                shelfY += shelfHeight + 1;
                shelfHeight = 0;
            }
            // 图集放满时从头排；已排进本批的字下一帧重画
            if (shelfY + height + 1 > SIZE) clear();
            var bitmap = MemoryUtil.memAlloc(width * height);
            try {
                STBTruetype.stbtt_MakeCodepointBitmap(info, bitmap, width, height, width, scale, scale, codePoint);
                var image = texture.getPixels();
                for (var y = 0; y < height; y++)
                    for (var x = 0; x < width; x++) {
                        var coverage = (bitmap.get(y * width + x) & 255) / 255D;
                        // 略提灰边，米黄底上的细笔画才不发虚
                        var alpha = (int) Math.round(Math.pow(coverage, 0.8) * 255);
                        image.setPixelRGBA(shelfX + x, shelfY + y, alpha << 24 | 0xFFFFFF);
                    }
            } finally {
                MemoryUtil.memFree(bitmap);
            }
            var made = new Glyph(shelfX, shelfY, width, height, x0.get(0), y0.get(0));
            shelfX += width + 1;
            shelfHeight = Math.max(shelfHeight, height);
            glyphs.put(codePoint, made);
            stale = true;
            return made;
        }
    }

    /** 攒一批字一起画。 */
    final class Batch {
        private record Placed(Glyph glyph, int x, int y, int color) {}

        private final java.util.List<Placed> placed = new java.util.ArrayList<>();

        void add(int codePoint, int x, int top, int color) {
            var glyph = glyph(codePoint);
            if (glyph.width() > 0) placed.add(new Placed(glyph, x + glyph.left(), top + baseline + glyph.top(), color));
        }

        void draw(GuiGraphics graphics) {
            if (placed.isEmpty()) return;
            graphics.flush();
            if (stale) {
                texture.upload();
                stale = false;
            }
            RenderSystem.setShaderTexture(0, ATLAS);
            RenderSystem.setShader(GameRenderer::getPositionColorTexShader);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            Matrix4f matrix = graphics.pose().last().pose();
            BufferBuilder buffer = Tesselator.getInstance().getBuilder();
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR_TEX);
            for (var item : placed) {
                var glyph = item.glyph();
                float left = item.x(), top = item.y(), right = left + glyph.width(), bottom = top + glyph.height();
                float u0 = glyph.u() / (float) SIZE, v0 = glyph.v() / (float) SIZE;
                float u1 = (glyph.u() + glyph.width()) / (float) SIZE, v1 = (glyph.v() + glyph.height()) / (float) SIZE;
                vertex(buffer, matrix, left, top, item.color(), u0, v0);
                vertex(buffer, matrix, left, bottom, item.color(), u0, v1);
                vertex(buffer, matrix, right, bottom, item.color(), u1, v1);
                vertex(buffer, matrix, right, top, item.color(), u1, v0);
            }
            BufferUploader.drawWithShader(buffer.end());
            placed.clear();
        }

        private void vertex(BufferBuilder buffer, Matrix4f matrix, float x, float y, int color, float u, float v) {
            buffer.vertex(matrix, x, y, 0).color(color >> 16 & 255, color >> 8 & 255, color & 255, 255).uv(u, v)
                    .endVertex();
        }
    }
}
