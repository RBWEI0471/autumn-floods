package com.yhy.autumnfloods.editor;

import io.yukkuric.hexparse.parsers.nbt2str.PatternParser;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;

/**
 * 内容里各个图案的 HexParse 代码，按角度串索引，给认不出名称的行显示。
 * 在服务端用 HexParse 自己的导出器算，卓越法术、附属的特殊图案才和它的实际输出一致。
 */
final class PatternCodes {
    private PatternCodes() {}

    static CompoundTag of(ServerPlayer player, @Nullable CompoundTag... contents) {
        var codes = new CompoundTag();
        if (!ModList.get().isLoaded("hexparse")) return codes;
        for (var content : contents)
            if (content != null) new Reader(player, codes).read(content);
        return codes;
    }

    /** 单独成类：没装 HexParse 时不加载它的类。 */
    private static final class Reader {
        private final PatternParser parser = new PatternParser();
        private final CompoundTag codes;

        Reader(ServerPlayer player, CompoundTag codes) {
            this.codes = codes;
            parser.BindPlayer(player);
        }

        void read(CompoundTag iota) {
            if (IotaTree.isList(iota)) {
                for (var item : IotaTree.listItems(iota)) read((CompoundTag) item);
                return;
            }
            var pattern = IotaTree.pattern(iota);
            if (pattern != null && !codes.contains(pattern.anglesSignature()))
                codes.putString(pattern.anglesSignature(), parser.parse(iota));
        }
    }
}
