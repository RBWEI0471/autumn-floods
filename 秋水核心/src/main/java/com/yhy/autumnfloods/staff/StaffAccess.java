package com.yhy.autumnfloods.staff;

import at.petrak.hexcasting.api.casting.eval.ResolvedPattern;
import at.petrak.hexcasting.api.casting.math.HexCoord;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.Nullable;

/** mixin 在法杖界面上开出的内部状态。 */
public interface StaffAccess {
    /** 内嵌在别的界面里时为 null。 */
    @Nullable StaffSession autumnfloods$session();

    InteractionHand autumnfloods$hand();

    List<ResolvedPattern> autumnfloods$patterns();

    Set<HexCoord> autumnfloods$usedSpots();

    /** 点了格点还没拖开时的起点。 */
    @Nullable HexCoord autumnfloods$clickedSpot();

    /** 正在拖画的图案。 */
    @Nullable HexPattern autumnfloods$draft();

    void autumnfloods$stopDrawing();

    /** 嵌进别的界面当画板：画完的图案交给 sink，不施放，网格随即清空；格点和画线换成给定颜色。须在 init 之前调用。 */
    void autumnfloods$embed(Consumer<HexPattern> sink, int lineColor, int dotColor);

    /** 换掉界面上显示的栈、渡鸦之思和括号层数。 */
    void autumnfloods$show(List<CompoundTag> stack, @Nullable CompoundTag ravenmind, int parens);
}
