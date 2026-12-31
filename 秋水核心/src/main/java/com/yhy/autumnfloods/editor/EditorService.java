package com.yhy.autumnfloods.editor;

import at.petrak.hexcasting.api.addldata.ADIotaHolder;
import at.petrak.hexcasting.api.casting.castables.Action;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.IotaType;
import at.petrak.hexcasting.common.items.storage.ItemSpellbook;
import at.petrak.hexcasting.common.lib.hex.HexIotaTypes;
import at.petrak.hexcasting.xplat.IXplatAbstractions;
import com.yhy.autumnfloods.AutumnFloods;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import com.yhy.autumnfloods.notebook.NotebookService;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraftforge.fml.ModList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.jetbrains.annotations.Nullable;

/**
 * 代码编辑器的服务端：记住每个玩家正在编辑哪两件物品，按意图改它们里面的 iota。
 * 物品留在原槽位；客户端看到的内容以这里发回的为准。
 */
@Mod.EventBusSubscriber(modid = AutumnFloods.ID)
public final class EditorService {
    public static final EditorService INSTANCE = new EditorService();
    private static final int HISTORY = 100;
    /** 准星所指方块离玩家超过这么远不取，同法杖施法的作用范围。 */
    private static final double REACH = 32;
    private static final String MESSAGE = "autumnfloods.editor.message.";

    /** 一侧正在编辑的物品。 */
    private static final class Side {
        int slot = -1;
        ItemStack stack = ItemStack.EMPTY;
        @Nullable CompoundTag content;
        /** 法术书或咒术笔记正在读写的页；其他物品为 0。撤销记录只在这一页上有效。 */
        int page;

        void clear() {
            slot = -1;
            stack = ItemStack.EMPTY;
            content = null;
            page = 0;
        }
    }

    private static int page(ItemStack stack) {
        return paged(stack) ? ItemSpellbook.getPage(stack, 1) : 0;
    }

    /** 分页存 iota 的物品：法术书与咒术笔记，书页标签相同。 */
    private static boolean paged(ItemStack stack) {
        return stack.getItem() instanceof ItemSpellbook || NotebookService.INSTANCE.isNotebook(stack);
    }

    /** 撤销记录：改动前两侧的内容，跨核心的操作两边一起还原。 */
    private record Snapshot(@Nullable CompoundTag main, @Nullable CompoundTag secondary) {
        @Nullable CompoundTag content(int side) {
            return side == Edits.MAIN ? main : secondary;
        }
    }

    /** 打开着的代码文本：写回前主核心内容会先同步一次现状。 */
    private static final class Document {
        int id;
        Map<String, CompoundTag> kept = Map.of();
        final ByteArrayOutputStream pending = new ByteArrayOutputStream();
    }

    private static final class Session {
        final Document document = new Document();
        final Side[] sides = {new Side(), new Side()};
        ListTag clipboard = new ListTag();
        /** 内容在客户端意料之外变化时加一，让按旧内容算出的操作作废。 */
        int revision;
        final Deque<Snapshot> undo = new ArrayDeque<>();
        final Deque<Snapshot> redo = new ArrayDeque<>();

        Edits.State state() {
            return new Edits.State(sides[Edits.MAIN].content, sides[Edits.SECONDARY].content, clipboard);
        }

        Snapshot snapshot() {
            return new Snapshot(sides[Edits.MAIN].content, sides[Edits.SECONDARY].content);
        }

        void forget() {
            // 目标变了，开着的代码文本作废
            document.id++;
            document.pending.reset();
            revision++;
            undo.clear();
            redo.clear();
        }
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private EditorService() {}

    /** 让玩家打开编辑器；副手拿着能存 iota 的物品时直接载入为主核心。 */
    public void open(ServerPlayer player) {
        var session = new Session();
        SESSIONS.put(player.getUUID(), session);
        target(player, session, Edits.MAIN, Inventory.SLOT_OFFHAND);
        send(player, session, true, 0, "");
    }

    static void select(ServerPlayer player, int side, int slot, int sequence) {
        var session = SESSIONS.get(player.getUUID());
        if (session == null || side != Edits.MAIN && side != Edits.SECONDARY) return;
        var main = session.sides[Edits.MAIN];
        var secondary = session.sides[Edits.SECONDARY];
        // 两侧不能指同一件物品；slot 为 -1 是取消这一侧
        if (side == Edits.SECONDARY && slot >= 0 && slot == main.slot) {
            send(player, session, false, sequence, MESSAGE + "same");
            return;
        }
        if (side == Edits.MAIN && slot == secondary.slot) secondary.clear();
        target(player, session, side, slot);
        send(player, session, false, sequence, "");
    }

    static void edit(ServerPlayer player, int revision, int sequence, Edits.Op op) {
        var session = SESSIONS.get(player.getUUID());
        if (session == null || !check(player, session, revision, sequence)) return;
        Edits.State next;
        try {
            for (var side : new int[] {op.source() == null ? -1 : op.source().side(),
                    op.target() == null ? -1 : op.target().side()})
                if (side >= 0 && (side > 1 || session.sides[side].slot < 0))
                    throw new IllegalArgumentException("no target " + side);
            if (op.kind() == Edits.Kind.INSERT || op.kind() == Edits.Kind.REPLACE) {
                // 客户端能带来的新内容只有图案
                var pattern = op.pattern() == null ? null : IotaTree.pattern(op.pattern());
                if (pattern == null) throw new IllegalArgumentException("not a pattern");
                op = new Edits.Op(op.kind(), op.source(), op.target(), IotaTree.patternIota(pattern));
            }
            next = Edits.apply(session.state(), op);
            if (introduces(player, session, op)) {
                refuse(player, session, sequence, "truename");
                return;
            }
        } catch (IllegalArgumentException | IllegalStateException exception) {
            refuse(player, session, sequence, "stale");
            return;
        }
        var before = session.snapshot();
        if (!write(player, session, new Snapshot(next.main(), next.secondary()), sequence)) return;
        session.clipboard = next.clipboard();
        if (turned(session)) session.forget();
        else if (!before.equals(session.snapshot())) {
            session.undo.push(before);
            if (session.undo.size() > HISTORY) session.undo.removeLast();
            session.redo.clear();
        }
        send(player, session, false, sequence, "");
    }

    /** 这次操作是否把他人的真名抄进了某处。同一件物品里挪位置不算。 */
    private static boolean introduces(ServerPlayer player, Session session, Edits.Op op) {
        var source = op.source();
        var copies = op.kind() == Edits.Kind.PASTE || op.kind() == Edits.Kind.DUPLICATE
                || op.kind() == Edits.Kind.MOVE && source.side() != op.target().side();
        if (!copies) return false;
        var items = session.clipboard;
        if (op.kind() != Edits.Kind.PASTE)
            items = Edits.apply(session.state(), new Edits.Op(Edits.Kind.COPY, source, null, null)).clipboard();
        return TrueNames.othersIn(player, items);
    }

    static void history(ServerPlayer player, int revision, int sequence, boolean redo) {
        var session = SESSIONS.get(player.getUUID());
        if (session == null || !check(player, session, revision, sequence)) return;
        var from = redo ? session.redo : session.undo;
        var to = redo ? session.undo : session.redo;
        if (from.isEmpty()) {
            send(player, session, false, sequence, "");
            return;
        }
        var before = session.snapshot();
        if (!write(player, session, from.peek(), sequence)) return;
        from.pop();
        to.push(before);
        if (turned(session)) session.forget();
        send(player, session, false, sequence, "");
    }

    /** 写入让分页物品换了当前页（整本写空时回到第一页）：记下新页，返回 true。 */
    private static boolean turned(Session session) {
        var turned = false;
        for (var side : session.sides) {
            if (side.slot < 0 || page(side.stack) == side.page) continue;
            side.page = page(side.stack);
            var holder = holder(side.stack);
            side.content = holder == null ? null : copy(holder.readIotaTag());
            turned = true;
        }
        return turned;
    }

    /** 给目标法术书或咒术笔记翻页，效果和手持时翻页一样。撤销记录随之清空，免得写到别的页上。 */
    static void turn(ServerPlayer player, int index, boolean forward, int sequence) {
        var session = SESSIONS.get(player.getUUID());
        if (session == null || !usable(player) || index != Edits.MAIN && index != Edits.SECONDARY) return;
        var side = session.sides[index];
        if (side.slot < 0 || player.getInventory().getItem(side.slot) != side.stack
                || !paged(side.stack)) {
            send(player, session, false, sequence, "");
            return;
        }
        if (NotebookService.INSTANCE.isNotebook(side.stack)) NotebookService.INSTANCE.turn(side.stack, forward);
        else ItemSpellbook.rotatePageIdx(side.stack, forward);
        side.page = page(side.stack);
        side.content = copy(holder(side.stack).readIotaTag());
        session.forget();
        send(player, session, false, sequence, "");
    }

    /** 导出主核心的内容给代码视图。 */
    static void openCode(ServerPlayer player, int sequence) {
        var session = SESSIONS.get(player.getUUID());
        if (session == null || !usable(player)) return;
        // 内容在外面变过时这里先同步，再导出现状
        check(player, session, session.revision, sequence);
        var side = session.sides[Edits.MAIN];
        if (side.slot < 0 || !ModList.get().isLoaded("hexparse")) {
            unopened(player, session.document.id, sequence, "gone");
            return;
        }
        var export = opening(player, side.stack, side.page, side.content);
        var document = session.document;
        document.id++;
        document.pending.reset();
        if (export == null) {
            unopened(player, document.id, sequence, "no_code");
            return;
        }
        var text = export.text();
        var tokens = export.kept();
        document.kept = tokens;
        var kept = new CompoundTag();
        tokens.forEach((token, tag) -> kept.put(token, tag.copy()));
        var holder = holder(side.stack);
        EditorNetwork.send(player, new CodeMessages.Document(document.id, sequence, text,
                holder != null && holder.writeable(), kept, CodeBridge.codes(player), CodeBridge.forms(player), null));
    }

    /** 代码视图打开时显示的文字：记下的排版仍对得上现有内容时原样给出，否则按默认格式；写不成时为 null。 */
    static CodeBridge.@Nullable Export opening(ServerPlayer player, ItemStack stack, int page,
            @Nullable CompoundTag content) {
        var export = CodeBridge.export(player, content);
        if (export == null) return null;
        var stored = CodeLayout.load(stack, page);
        if (stored == null) return export;
        var kept = CodeLayout.resolve(stored.kept(), content);
        try {
            var parsed = CodeBridge.parse(player, stored.text(), kept, false);
            var cleaned = CodeBridge.strip(content);
            if (CodeBridge.matches(shaped(parsed, cleaned), cleaned)) return new CodeBridge.Export(stored.text(), kept);
        } catch (CodeBridge.Failure unusable) {
            // 内容已在别处改过
        }
        return export;
    }

    private static void unopened(ServerPlayer player, int id, int sequence, String reason) {
        EditorNetwork.send(player, new CodeMessages.Document(id, sequence, "", false, new CompoundTag(),
                new CompoundTag(), new CompoundTag(), Component.translatable(MESSAGE + reason)));
    }

    /** 取一个当前值回给代码视图，写成能直接放进代码的写法。 */
    static void fetch(ServerPlayer player, CodeMessages.Source source, int sequence) {
        if (!SESSIONS.containsKey(player.getUUID()) || !usable(player)) return;
        var value = value(player, source);
        EditorNetwork.send(player, new CodeMessages.Value(sequence, value == null ? "" : value, value != null ? null
                : Component.translatable(MESSAGE + (source == CodeMessages.Source.HELD ? "no_held" : "no_target"))));
    }

    /** 取不到（手上是空的、准星没对着方块）时返回 null。 */
    static @Nullable String value(ServerPlayer player, CodeMessages.Source source) {
        switch (source) {
            case FEET -> {
                return vector(player.position());
            }
            case EYES -> {
                return vector(player.getEyePosition());
            }
            case TARGET -> {
                // 与弓箭手之馏化一致：按碰撞箱找方块，给方块中心
                var eyes = player.getEyePosition();
                var hit = player.level().clip(new ClipContext(eyes,
                        Action.Companion.raycastEnd(eyes, player.getLookAngle()), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, player));
                if (hit.getType() != HitResult.Type.BLOCK) return null;
                var center = Vec3.atCenterOf(hit.getBlockPos());
                return center.distanceTo(player.position()) > REACH ? null : vector(center);
            }
            default -> {
                var stack = player.getMainHandItem();
                if (stack.isEmpty()) return null;
                var id = BuiltInRegistries.ITEM.getKey(stack.getItem());
                return id.toString();
            }
        }
    }

    /** 坐标保留四位小数，与咒法学显示的精度一致。 */
    private static String vector(Vec3 vec) {
        var text = new StringBuilder("vec");
        for (var axis : new double[] {vec.x, vec.y, vec.z})
            text.append('_').append(BigDecimal.valueOf(axis).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros()
                    .toPlainString());
        return text.toString();
    }

    /** 代码文本分段送达，收齐后写回，或只试解析。 */
    static void saveCode(ServerPlayer player, int id, boolean check, int part, int parts, byte[] bytes, int sequence) {
        var session = SESSIONS.get(player.getUUID());
        if (session == null) return;
        var document = session.document;
        if (id != document.id) {
            if (!check) failed(player, id, sequence, false, "gone");
            return;
        }
        if (part == 0) document.pending.reset();
        if (parts > EditorNetwork.MAX_PARTS || document.pending.size() + bytes.length > EditorNetwork.MAX_CODE) {
            document.pending.reset();
            failed(player, id, sequence, check, "too_large");
            return;
        }
        document.pending.writeBytes(bytes);
        if (part < parts - 1) return;
        var text = document.pending.toString(StandardCharsets.UTF_8).replace("\r", "");
        document.pending.reset();
        if (check) probe(player, session, text, sequence);
        else write(player, session, text, sequence);
    }

    /** 一段文字能否写回，以及写回后主核心的内容。error 非空时写不回。 */
    private record Draft(@Nullable CompoundTag next, @Nullable Component error, int start, int end) {
        static Draft refused(String reason) {
            return new Draft(null, Component.translatable(MESSAGE + reason), -1, -1);
        }
    }

    /** 解析并做完写回前的全部检查，不改任何东西、不收费。 */
    private static Draft draft(ServerPlayer player, Session session, String text) {
        var side = session.sides[Edits.MAIN];
        CompoundTag parsed;
        try {
            parsed = CodeBridge.parse(player, text, session.document.kept, false);
        } catch (CodeBridge.Failure failure) {
            return new Draft(null, failure.message, failure.start, failure.end);
        }
        CodeBridge.keepDirections(parsed, side.content);
        var next = shaped(parsed, side.content);
        if (Objects.equals(next, side.content)) return new Draft(next, null, -1, -1);
        if (TrueNames.adds(player, side.content, next)) return Draft.refused("truename");
        var problem = store(player, session, new Snapshot(next, session.sides[Edits.SECONDARY].content), false);
        return problem == null ? new Draft(next, null, -1, -1) : Draft.refused(problem);
    }

    /** 写入对象是否已经没了：物品不在原槽位或翻了页。没丢时同步一次现有内容，返回 null。 */
    private static @Nullable String lost(ServerPlayer player, Session session, Side side, int sequence) {
        if (!usable(player) || side.slot < 0) return "gone";
        var holder = holder(side.stack);
        if (holder == null || player.getInventory().getItem(side.slot) != side.stack) {
            check(player, session, session.revision, sequence);
            return "gone";
        }
        if (page(side.stack) != side.page) {
            check(player, session, session.revision, sequence);
            return "changed";
        }
        side.content = copy(holder.readIotaTag());
        return null;
    }

    private static void probe(ServerPlayer player, Session session, String text, int sequence) {
        if (!usable(player) || session.sides[Edits.MAIN].slot < 0) return;
        var draft = draft(player, session, text);
        EditorNetwork.send(player, new CodeMessages.Result(session.document.id, sequence, true, draft.error(),
                draft.start(), draft.end(), null));
    }

    private static void write(ServerPlayer player, Session session, String text, int sequence) {
        var document = session.document;
        var id = document.id;
        var side = session.sides[Edits.MAIN];
        // 只要写入对象还在原处就直接覆盖，期间内容在外面变过也照写
        var lost = lost(player, session, side, sequence);
        if (lost != null) {
            failed(player, id, sequence, false, lost);
            return;
        }
        var draft = draft(player, session, text);
        if (draft.error() != null) {
            EditorNetwork.send(player, new CodeMessages.Result(id, sequence, false, draft.error(), draft.start(),
                    draft.end(), null));
            return;
        }
        var holder = holder(side.stack);
        var writable = holder != null && holder.writeable();
        var page = side.page;
        var kept = document.kept;
        if (Objects.equals(draft.next(), side.content)) {
            done(player, id, sequence, !writable || CodeLayout.save(side.stack, page, text, kept));
            return;
        }
        try {
            CodeBridge.parse(player, text, kept, true);
        } catch (CodeBridge.Failure failure) {
            EditorNetwork.send(player, new CodeMessages.Result(id, sequence, false, failure.message, failure.start,
                    failure.end, null));
            return;
        }
        var before = session.snapshot();
        var problem = store(player, session, new Snapshot(draft.next(), session.sides[Edits.SECONDARY].content), true);
        if (problem != null) {
            failed(player, id, sequence, false, problem);
            return;
        }
        var fits = CodeLayout.save(side.stack, page, text, kept);
        if (turned(session)) {
            session.forget();
        } else {
            session.undo.push(before);
            if (session.undo.size() > HISTORY) session.undo.removeLast();
            session.redo.clear();
            // 名称视图手上的旧内容作废
            session.revision++;
        }
        send(player, session, false, sequence, "");
        done(player, id, sequence, fits);
    }

    private static void done(ServerPlayer player, int id, int sequence, boolean fits) {
        EditorNetwork.send(player, new CodeMessages.Result(id, sequence, false, null, -1, -1,
                fits ? null : Component.translatable(MESSAGE + "layout_too_long")));
    }

    /** 原本只存单个 iota 的物品，写回一项时仍不套列表；没写任何东西且原本不是列表就清空。 */
    private static @Nullable CompoundTag shaped(CompoundTag parsed, @Nullable CompoundTag before) {
        if (IotaTree.isList(before)) return parsed;
        var items = IotaTree.listItems(parsed);
        if (items.isEmpty()) return null;
        return before != null && items.size() == 1 ? items.getCompound(0) : parsed;
    }

    private static void failed(ServerPlayer player, int id, int sequence, boolean check, String reason) {
        EditorNetwork.send(player, new CodeMessages.Result(id, sequence, check,
                Component.translatable(MESSAGE + reason), -1, -1, null));
    }

    private static boolean usable(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator();
    }

    private static @Nullable ADIotaHolder holder(ItemStack stack) {
        return stack.isEmpty() ? null : IXplatAbstractions.INSTANCE.findDataHolder(stack);
    }

    private static void target(ServerPlayer player, Session session, int index, int slot) {
        session.forget();
        var side = session.sides[index];
        side.clear();
        if (!usable(player) || !(Inventory.isHotbarSlot(slot) || slot == Inventory.SLOT_OFFHAND)) return;
        var stack = player.getInventory().getItem(slot);
        var holder = holder(stack);
        if (holder == null) return;
        side.slot = slot;
        side.stack = stack;
        side.page = page(stack);
        side.content = copy(holder.readIotaTag());
    }

    /** 写入前复核：目标物品仍在原处，内容和客户端看到的一致。不符时回发现状。 */
    private static boolean check(ServerPlayer player, Session session, int revision, int sequence) {
        if (!usable(player)) return false;
        String problem = null;
        for (var side : session.sides) {
            if (side.slot < 0) continue;
            var holder = holder(side.stack);
            if (player.getInventory().getItem(side.slot) != side.stack || holder == null) {
                side.clear();
                problem = "gone";
            } else if (page(side.stack) != side.page || !Objects.equals(holder.readIotaTag(), side.content)) {
                side.page = page(side.stack);
                side.content = copy(holder.readIotaTag());
                problem = "changed";
            }
        }
        if (problem != null) {
            session.forget();
            send(player, session, false, sequence, MESSAGE + problem);
            return false;
        }
        if (revision != session.revision) {
            send(player, session, false, sequence, "");
            return false;
        }
        return true;
    }

    private static boolean write(ServerPlayer player, Session session, Snapshot next, int sequence) {
        var problem = store(player, session, next, true);
        if (problem != null) refuse(player, session, sequence, problem);
        return problem == null;
    }

    /** 把有变化的一侧或两侧写进物品；任何一侧写不成时两侧都不动，返回原因。apply 为假时只查能否写成。 */
    private static @Nullable String store(ServerPlayer player, Session session, Snapshot next, boolean apply) {
        var writes = new ArrayList<Runnable>();
        for (var index = 0; index < session.sides.length; index++) {
            var side = session.sides[index];
            var content = next.content(index);
            if (Objects.equals(content, side.content)) continue;
            var holder = holder(side.stack);
            if (holder == null || !holder.writeable()) return "readonly";
            Iota iota = null;
            if (content != null) {
                try {
                    iota = StoredIota.of(content, player.serverLevel());
                } catch (IllegalArgumentException exception) {
                    return "unknown";
                }
                // 超出咒法学上限时它会悄悄存成垃圾
                if (!IotaType.serialize(iota).getString(HexIotaTypes.KEY_TYPE)
                        .equals(content.getString(HexIotaTypes.KEY_TYPE))) return "too_large";
            }
            if (!holder.writeIota(iota, true)) return "rejected";
            var written = iota;
            writes.add(() -> {
                holder.writeIota(written, false);
                side.content = copy(holder.readIotaTag());
            });
        }
        if (apply) writes.forEach(Runnable::run);
        return null;
    }

    private static @Nullable CompoundTag copy(@Nullable CompoundTag tag) {
        return tag == null ? null : tag.copy();
    }

    private static void refuse(ServerPlayer player, Session session, int sequence, String reason) {
        session.revision++;
        send(player, session, false, sequence, MESSAGE + reason);
    }

    private static EditorView.Target view(Side side) {
        var holder = holder(side.stack);
        var book = paged(side.stack);
        return new EditorView.Target(side.slot, holder != null && holder.writeable(), side.page,
                book ? ItemSpellbook.highestPage(side.stack) : -1, copy(side.content));
    }

    private static void send(ServerPlayer player, Session session, boolean open, int sequence, String message) {
        EditorNetwork.send(player, new EditorView(open, sequence, session.revision, view(session.sides[Edits.MAIN]),
                view(session.sides[Edits.SECONDARY]), session.clipboard.copy(),
                PatternCodes.of(player, session.sides[Edits.MAIN].content, session.sides[Edits.SECONDARY].content),
                !session.undo.isEmpty(), !session.redo.isEmpty(), message));
    }

    @SubscribeEvent
    public static void loggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SESSIONS.remove(event.getEntity().getUUID());
    }
}
