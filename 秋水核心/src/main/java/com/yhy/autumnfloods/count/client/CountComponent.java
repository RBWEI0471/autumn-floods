package com.yhy.autumnfloods.count.client;

import at.petrak.hexcasting.xplat.IXplatAbstractions;
import com.google.gson.annotations.SerializedName;
import java.util.function.UnaryOperator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import vazkii.patchouli.api.IComponentRenderContext;
import vazkii.patchouli.api.ICustomComponent;
import vazkii.patchouli.api.IVariable;

/** 图案页的成功运行次数，右缘对齐在给定坐标。模板里以类名引用。 */
public final class CountComponent implements ICustomComponent {
    @SerializedName("op_id") String opIdRaw;
    @SerializedName("anchor") String anchorRaw;
    private transient int x;
    private transient int y;
    private transient String id;

    @Override
    public void build(int x, int y, int page) {
        this.x = x;
        this.y = y;
    }

    @Override
    public void onVariablesAvailable(UnaryOperator<IVariable> lookup) {
        // 内省、反思等手写页没有 op_id，用 anchor 对应。
        String name = lookup.apply(IVariable.wrap(opIdRaw)).asString();
        if (name.isEmpty() || name.startsWith("#")) name = lookup.apply(IVariable.wrap(anchorRaw)).asString();
        var location = ResourceLocation.tryParse(name);
        var hex = IXplatAbstractions.INSTANCE;
        // 不在注册表里的页（如常驻书）不画。
        id = location != null && (hex.getActionRegistry().containsKey(location)
                || hex.getSpecialHandlerRegistry().containsKey(location)) ? location.toString() : null;
    }

    @Override
    public void render(GuiGraphics graphics, IComponentRenderContext context, float partialTick, int mouseX, int mouseY) {
        if (id == null) return;
        var font = Minecraft.getInstance().font;
        String text = Long.toString(CountClient.count(id));
        graphics.drawString(font, text, x - font.width(text), y, 0x8a8a8a, false);
    }
}
