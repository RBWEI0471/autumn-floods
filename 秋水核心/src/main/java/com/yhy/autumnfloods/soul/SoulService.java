package com.yhy.autumnfloods.soul;

import ram.talia.hexal.api.mediafieditems.MediafiedItemManager;
import ram.talia.hexal.api.casting.iota.MoteIota;
import java.util.ArrayList;
import java.util.Collections;
import com.yhy.autumnfloods.mixin.soul.PlayerListSoulAccess;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import org.slf4j.Logger;

/** 分身的生成、借物与收尾。费用、参数和施法本身由调用脚本决定。 */
public final class SoulService {
    public static final SoulService INSTANCE = new SoulService();
    private static final Logger LOGGER = LogUtils.getLogger();
    // 分身背包 9 格放在主背包第一行，不占快捷栏上的主手。
    private static final int BAG_START = 9;

    private final Map<UUID, Session> sessions = new HashMap<>();

    private SoulService() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, (PlayerEvent.PlayerLoggedOutEvent event) -> {
            Session session = sessions.get(event.getEntity().getUUID());
            if (session != null && session.owner == event.getEntity()) session.returnItems();
        });
    }

    public ServerPlayer ownerOf(Entity entity) {
        return entity instanceof SoulPlayer soul ? soul.owner() : null;
    }

    public boolean isActive(ServerPlayer owner) {
        return sessions.containsKey(owner.getUUID());
    }

    /**
     * main、off、bag 的每一项是本体的背包格号、物元（{@code MoteIota}）、物品，或 null。
     * 物元里的物品在分身建好后才取，之后出错也会退回。
     * body 返回后分身下线：物元来的退回原物元，其余退给本体。
     */
    public void run(ServerPlayer owner, Object main, Object off, List<?> bag, Consumer<ServerPlayer> body) {
        if (owner instanceof SoulPlayer || isActive(owner)) throw new IllegalStateException("已经有分身");
        SoulPlayer soul = new SoulPlayer(owner);
        Session session = new Session(owner, soul);
        sessions.put(owner.getUUID(), session);
        try {
            place(owner, soul);
            owner.serverLevel().addNewPlayer(soul);
            session.before = join(soul);
            // 不发登录事件：整合包会给新玩家发初始套件，散去时会退给本体。
            Inventory inventory = soul.getInventory();
            inventory.selected = 0;
            session.lend(main, 0);
            session.lend(off, Inventory.SLOT_OFFHAND);
            for (int i = 0; i < bag.size() && i < 9; i++) session.lend(bag.get(i), BAG_START + i);
            // 分身不过 tick，手持物的属性修饰要手动套上。
            for (InteractionHand hand : InteractionHand.values()) {
                EquipmentSlot slot = hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
                soul.getAttributes().addTransientAttributeModifiers(soul.getItemInHand(hand).getAttributeModifiers(slot));
            }
            body.accept(soul);
        } finally {
            try {
                session.close();
            } finally {
                sessions.remove(owner.getUUID());
            }
        }
    }

    // 施法期间换上一份带分身的新列表和视图：有人正在遍历在线名单时施法也不会并发修改。返回原对象。
    private static Roster join(SoulPlayer soul) {
        var list = (PlayerListSoulAccess) soul.server.getPlayerList();
        var original = list.autumnfloods$players();
        var players = new ArrayList<>(original);
        players.add(soul);
        var roster = new Roster(original, list.autumnfloods$view());
        list.autumnfloods$setPlayers(players);
        list.autumnfloods$setView(Collections.unmodifiableList(players));
        list.autumnfloods$playersByUuid().put(soul.getUUID(), soul);
        return roster;
    }

    /** 换回原来的列表和视图对象，别处早先拿到的引用仍然有效。 */
    private static void leave(SoulPlayer soul, Roster before) {
        if (before == null) return;
        var original = before.players;
        var list = (PlayerListSoulAccess) soul.server.getPlayerList();
        var players = new ArrayList<>(list.autumnfloods$players());
        players.removeIf(player -> player == soul);
        // 施法期间另有增减才写进原列表：没有变化就不动它，不打断正在进行的遍历。
        if (!players.equals(original)) {
            original.clear();
            original.addAll(players);
        }
        list.autumnfloods$setPlayers(original);
        list.autumnfloods$setView(before.view);
        list.autumnfloods$playersByUuid().remove(soul.getUUID(), soul);
    }

    /** 只照抄位置、朝向和姿态；其余都按新玩家来。 */
    private static void place(ServerPlayer owner, SoulPlayer soul) {
        soul.moveTo(owner.getX(), owner.getY(), owner.getZ(), owner.getYRot(), owner.getXRot());
        soul.setYHeadRot(owner.getYHeadRot());
        soul.setShiftKeyDown(owner.isShiftKeyDown());
        soul.setPose(owner.getPose());
        soul.setOnGround(owner.onGround());
    }

    private static final class Session {
        private final ServerPlayer owner;
        private final SoulPlayer soul;
        private final Map<ItemStack, Integer> origins = new IdentityHashMap<>();
        private final List<Borrowed> motes = new ArrayList<>(0);
        private Roster before;
        private boolean returned;
        private boolean closed;

        private Session(ServerPlayer owner, SoulPlayer soul) {
            this.owner = owner;
            this.soul = soul;
        }

        private void lend(Object source, int target) {
            ItemStack stack;
            if (source instanceof MoteIota mote) {
                stack = borrow(mote);
            } else if (source instanceof ItemStack given) {
                stack = given;
            } else if (source instanceof Number number) {
                int slot = number.intValue();
                stack = owner.getInventory().removeItemNoUpdate(slot);
                origins.put(stack, slot);
            } else {
                return;
            }
            if (!stack.isEmpty()) soul.getInventory().setItem(target, stack);
        }

        /** 从物元取至多一组。直接改记录数量，取空了记录也先留着，散去时原样加回。 */
        private ItemStack borrow(MoteIota mote) {
            var record = mote.getRecord();
            if (record == null || record.getCount() <= 0) return ItemStack.EMPTY;
            int count = (int) Math.min(record.getCount(), record.toStack(1).getMaxStackSize());
            ItemStack stack = record.toStack(count);
            record.setCount(record.getCount() - count);
            motes.add(new Borrowed(mote, stack, count));
            return stack;
        }

        /** 物元来的退回原记录：先认取出的那一叠，再认分身身上同样的物品；记录没了或物品变了就留给本体。 */
        private void returnMotes(Inventory inventory) {
            for (Borrowed borrowed : motes) {
                var record = borrowed.mote.getRecord();
                if (record == null) continue;
                ItemStack kind = record.toStack(1);
                var candidates = new ArrayList<ItemStack>();
                candidates.add(borrowed.stack);
                for (int i = 0; i < inventory.getContainerSize(); i++) {
                    ItemStack stack = inventory.getItem(i);
                    if (stack != borrowed.stack && !origins.containsKey(stack)
                            && motes.stream().noneMatch(other -> other.stack == stack)) candidates.add(stack);
                }
                int left = borrowed.count;
                for (ItemStack stack : candidates) {
                    // 取出的那一叠可能已被用掉或丢出去，只认还在身上的。
                    if (left <= 0 || !holds(inventory, stack) || !ItemStack.isSameItemSameTags(kind, stack)) continue;
                    int count = Math.min(stack.getCount(), left);
                    record.addCount(count);
                    stack.shrink(count);
                    left -= count;
                }
            }
            // 用光了的记录照常删掉。
            for (Borrowed borrowed : motes) {
                var record = borrowed.mote.getRecord();
                if (record != null && record.getCount() <= 0)
                    MediafiedItemManager.removeRecord(borrowed.mote.getItemIndex());
            }
        }

        private static boolean holds(Inventory inventory, ItemStack stack) {
            if (stack.isEmpty()) return false;
            for (int i = 0; i < inventory.getContainerSize(); i++)
                if (inventory.getItem(i) == stack) return true;
            return false;
        }

        private void returnItems() {
            if (returned) return;
            returned = true;
            // 先关界面：光标和合成格里的物品由关闭逻辑退回分身背包。
            if (soul.containerMenu != soul.inventoryMenu) soul.closeContainer();
            soul.inventoryMenu.removed(soul);
            Inventory inventory = soul.getInventory();
            returnMotes(inventory);
            for (int i = 0; i < inventory.getContainerSize(); i++) give(inventory.removeItemNoUpdate(i));
            var chest = soul.getEnderChestInventory();
            for (int i = 0; i < chest.getContainerSize(); i++) give(chest.removeItemNoUpdate(i));
            owner.inventoryMenu.broadcastChanges();
        }

        private void give(ItemStack stack) {
            if (stack.isEmpty()) return;
            // 本体已死时背包已经掉过，只有保留物品栏才会把背包带到重生后。
            if (owner.isAlive() || owner.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
                Inventory inventory = owner.getInventory();
                Integer slot = origins.get(stack);
                if (slot != null && inventory.getItem(slot).isEmpty()) {
                    inventory.setItem(slot, stack);
                    return;
                }
                int free = inventory.getFreeSlot();
                if (free >= 0) {
                    inventory.setItem(free, stack);
                    return;
                }
            }
            var item = new net.minecraft.world.entity.item.ItemEntity(owner.level(),
                    owner.getX(), owner.getY(), owner.getZ(), stack);
            owner.level().addFreshEntity(item);
        }

        private void close() {
            if (closed) return;
            closed = true;
            try {
                returnItems();
            } finally {
                try {
                    // 时停、Hexal 各表和界面法术靠下线事件清理按玩家记的状态。
                    MinecraftForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(soul));
                } catch (RuntimeException error) {
                    LOGGER.error("分身下线清理出错", error);
                } finally {
                    try {
                        leave(soul, before);
                    } finally {
                        soul.serverLevel().removePlayerImmediately(soul, Entity.RemovalReason.DISCARDED);
                    }
                }
            }
        }
    }

    private record Roster(List<ServerPlayer> players, List<ServerPlayer> view) {}

    private record Borrowed(MoteIota mote, ItemStack stack, int count) {}
}
