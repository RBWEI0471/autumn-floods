package com.yhy.autumnfloods.count.client;

import com.yhy.autumnfloods.AutumnFloods;
import com.yhy.autumnfloods.count.CountNetwork;
import com.yhy.autumnfloods.network.CoreNetwork;
import com.yhy.autumnfloods.patternsearch.Manuals;
import java.util.Map;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import vazkii.patchouli.client.book.gui.GuiBook;

/** 打开秋水手册时向服务端要一份自己的计数。 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID, value = Dist.CLIENT)
public final class CountClient {
    private static Map<String, Long> counts = Map.of();

    private CountClient() {}

    private static Map<String, String> needs = Map.of();

    public static void apply(Map<String, Long> received, Map<String, String> missing) {
        counts = received;
        needs = missing;
    }

    /** 该分类页下一批的解锁进度“已用过 / 要用过”；没有待开的批时为 null。 */
    public static String progress(String category) {
        return needs.get(category);
    }

    static long count(String id) {
        return counts.getOrDefault(id, 0L);
    }

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof GuiBook book && book.book.id.equals(Manuals.AUTUMN)
                && !(event.getCurrentScreen() instanceof GuiBook))
            CoreNetwork.CHANNEL.sendToServer(new CountNetwork.Request());
    }

    @SubscribeEvent
    public static void loggedOut(ClientPlayerNetworkEvent.LoggingOut event) {
        counts = Map.of();
        needs = Map.of();
    }
}
