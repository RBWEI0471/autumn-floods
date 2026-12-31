package com.yhy.autumnfloods.editor;

import com.yhy.autumnfloods.editor.client.EditorClient;
import com.yhy.autumnfloods.network.CoreNetwork;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class EditorNetwork {
    private static final int DEPTH = 512;
    /** 客户端发给服务端的单包上限很小，代码文本分段送。 */
    static final int PART = 30000;
    static final int MAX_PARTS = 40;
    static final int MAX_CODE = PART * MAX_PARTS;

    private record Select(int side, int slot, int sequence) {}
    private record Change(int revision, int sequence, Edits.Op op) {}
    private record History(int revision, int sequence, boolean redo) {}
    private record Turn(int side, boolean forward, int sequence) {}
    private record OpenCode(int sequence) {}
    private record Fetch(CodeMessages.Source source, int sequence) {}
    private record FromManual() {}
    private record SaveCode(int id, boolean check, int part, int parts, byte[] bytes, int sequence) {}

    private EditorNetwork() {}

    public static void register(SimpleChannel channel) {
        channel.messageBuilder(Select.class, 400, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.side());
                    buffer.writeVarInt(message.slot());
                    buffer.writeVarInt(message.sequence());
                })
                .decoder(buffer -> new Select(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()))
                .consumerMainThread((message, context) -> {
                    EditorService.select(context.get().getSender(), message.side(), message.slot(), message.sequence());
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(Change.class, 401, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.revision());
                    buffer.writeVarInt(message.sequence());
                    write(buffer, message.op());
                })
                .decoder(buffer -> new Change(buffer.readVarInt(), buffer.readVarInt(), read(buffer)))
                .consumerMainThread((message, context) -> {
                    EditorService.edit(context.get().getSender(), message.revision(), message.sequence(), message.op());
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(History.class, 402, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.revision());
                    buffer.writeVarInt(message.sequence());
                    buffer.writeBoolean(message.redo());
                })
                .decoder(buffer -> new History(buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean()))
                .consumerMainThread((message, context) -> {
                    EditorService.history(context.get().getSender(), message.revision(), message.sequence(),
                            message.redo());
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(Turn.class, 404, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.side());
                    buffer.writeBoolean(message.forward());
                    buffer.writeVarInt(message.sequence());
                })
                .decoder(buffer -> new Turn(buffer.readVarInt(), buffer.readBoolean(), buffer.readVarInt()))
                .consumerMainThread((message, context) -> {
                    EditorService.turn(context.get().getSender(), message.side(), message.forward(),
                            message.sequence());
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(OpenCode.class, 405, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> buffer.writeVarInt(message.sequence()))
                .decoder(buffer -> new OpenCode(buffer.readVarInt()))
                .consumerMainThread((message, context) -> {
                    EditorService.openCode(context.get().getSender(), message.sequence());
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(SaveCode.class, 406, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.id());
                    buffer.writeBoolean(message.check());
                    buffer.writeVarInt(message.part());
                    buffer.writeVarInt(message.parts());
                    buffer.writeByteArray(message.bytes());
                    buffer.writeVarInt(message.sequence());
                })
                .decoder(buffer -> new SaveCode(buffer.readVarInt(), buffer.readBoolean(), buffer.readVarInt(),
                        buffer.readVarInt(),
                        buffer.readByteArray(PART), buffer.readVarInt()))
                .consumerMainThread((message, context) -> {
                    EditorService.saveCode(context.get().getSender(), message.id(), message.check(), message.part(),
                            message.parts(), message.bytes(), message.sequence());
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(CodeMessages.Document.class, 407, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.id());
                    buffer.writeVarInt(message.sequence());
                    buffer.writeByteArray(message.text().getBytes(StandardCharsets.UTF_8));
                    buffer.writeBoolean(message.writable());
                    buffer.writeNbt(message.kept());
                    buffer.writeNbt(message.codes());
                    buffer.writeNbt(message.forms());
                    buffer.writeBoolean(message.error() != null);
                    if (message.error() != null) buffer.writeComponent(message.error());
                })
                .decoder(buffer -> new CodeMessages.Document(buffer.readVarInt(), buffer.readVarInt(),
                        new String(buffer.readByteArray(), StandardCharsets.UTF_8), buffer.readBoolean(),
                        buffer.readAnySizeNbt(), buffer.readAnySizeNbt(), buffer.readAnySizeNbt(),
                        buffer.readBoolean() ? buffer.readComponent() : null))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EditorClient.accept(message));
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(CodeMessages.Result.class, 408, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.id());
                    buffer.writeVarInt(message.sequence());
                    buffer.writeBoolean(message.check());
                    buffer.writeBoolean(message.error() != null);
                    if (message.error() != null) buffer.writeComponent(message.error());
                    buffer.writeInt(message.start());
                    buffer.writeInt(message.end());
                    buffer.writeBoolean(message.notice() != null);
                    if (message.notice() != null) buffer.writeComponent(message.notice());
                })
                .decoder(buffer -> new CodeMessages.Result(buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                        buffer.readBoolean() ? buffer.readComponent() : null, buffer.readInt(), buffer.readInt(),
                        buffer.readBoolean() ? buffer.readComponent() : null))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EditorClient.accept(message));
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(FromManual.class, 411, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {})
                .decoder(buffer -> new FromManual())
                .consumerMainThread((message, context) -> {
                    EditorEntry.open(context.get().getSender());
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(Fetch.class, 409, NetworkDirection.PLAY_TO_SERVER)
                .encoder((message, buffer) -> {
                    buffer.writeEnum(message.source());
                    buffer.writeVarInt(message.sequence());
                })
                .decoder(buffer -> new Fetch(buffer.readEnum(CodeMessages.Source.class), buffer.readVarInt()))
                .consumerMainThread((message, context) -> {
                    EditorService.fetch(context.get().getSender(), message.source(), message.sequence());
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(CodeMessages.Value.class, 410, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((message, buffer) -> {
                    buffer.writeVarInt(message.sequence());
                    buffer.writeUtf(message.text());
                    buffer.writeBoolean(message.error() != null);
                    if (message.error() != null) buffer.writeComponent(message.error());
                })
                .decoder(buffer -> new CodeMessages.Value(buffer.readVarInt(), buffer.readUtf(),
                        buffer.readBoolean() ? buffer.readComponent() : null))
                .consumerMainThread((message, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EditorClient.accept(message));
                    context.get().setPacketHandled(true);
                }).add();
        channel.messageBuilder(EditorView.class, 403, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((view, buffer) -> {
                    buffer.writeBoolean(view.open());
                    buffer.writeVarInt(view.sequence());
                    buffer.writeVarInt(view.revision());
                    write(buffer, view.main());
                    write(buffer, view.secondary());
                    var clipboard = new CompoundTag();
                    clipboard.put("items", view.clipboard());
                    buffer.writeNbt(clipboard);
                    buffer.writeNbt(view.codes());
                    buffer.writeBoolean(view.canUndo());
                    buffer.writeBoolean(view.canRedo());
                    buffer.writeUtf(view.message());
                })
                // 卡厄斯扩栈后的内容可能超过默认的 2 MiB 读取上限
                .decoder(buffer -> new EditorView(buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt(),
                        target(buffer), target(buffer),
                        buffer.readAnySizeNbt().getList("items", Tag.TAG_COMPOUND), buffer.readAnySizeNbt(),
                        buffer.readBoolean(), buffer.readBoolean(), buffer.readUtf()))
                .consumerMainThread((view, context) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> EditorClient.accept(view));
                    context.get().setPacketHandled(true);
                }).add();
    }

    private static void write(FriendlyByteBuf buffer, Edits.Op op) {
        buffer.writeEnum(op.kind());
        buffer.writeBoolean(op.source() != null);
        if (op.source() != null) {
            buffer.writeVarInt(op.source().side());
            buffer.writeVarIntArray(op.source().parent());
            buffer.writeVarInt(op.source().from());
            buffer.writeVarInt(op.source().count());
        }
        buffer.writeBoolean(op.target() != null);
        if (op.target() != null) {
            buffer.writeVarInt(op.target().side());
            buffer.writeVarIntArray(op.target().parent());
            buffer.writeVarInt(op.target().index());
        }
        buffer.writeNbt(op.pattern());
    }

    private static Edits.Op read(FriendlyByteBuf buffer) {
        var kind = buffer.readEnum(Edits.Kind.class);
        var source = buffer.readBoolean() ? new Edits.Span(buffer.readVarInt(), buffer.readVarIntArray(DEPTH),
                buffer.readVarInt(), buffer.readVarInt()) : null;
        var target = buffer.readBoolean()
                ? new Edits.Spot(buffer.readVarInt(), buffer.readVarIntArray(DEPTH), buffer.readVarInt()) : null;
        return new Edits.Op(kind, source, target, buffer.readNbt());
    }

    private static void write(FriendlyByteBuf buffer, EditorView.Target target) {
        buffer.writeInt(target.slot());
        buffer.writeBoolean(target.writable());
        buffer.writeVarInt(target.page());
        buffer.writeInt(target.pages());
        buffer.writeNbt(target.content());
    }

    private static EditorView.Target target(FriendlyByteBuf buffer) {
        return new EditorView.Target(buffer.readInt(), buffer.readBoolean(), buffer.readVarInt(), buffer.readInt(),
                buffer.readAnySizeNbt());
    }

    static void send(ServerPlayer player, Object message) {
        CoreNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    public static void openCode(int sequence) {
        CoreNetwork.CHANNEL.sendToServer(new OpenCode(sequence));
    }

    /** 写回代码文字；check 为真时只试解析。文本超过上限时返回 false，什么都不发。 */
    public static boolean sendCode(int id, boolean check, String text, int sequence) {
        var bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_CODE) return false;
        var parts = Math.max(1, (bytes.length + PART - 1) / PART);
        for (var part = 0; part < parts; part++)
            CoreNetwork.CHANNEL.sendToServer(new SaveCode(id, check, part, parts,
                    Arrays.copyOfRange(bytes, part * PART, Math.min(bytes.length, (part + 1) * PART)), sequence));
        return true;
    }

    /** 手持秋水手册潜行右击时，客户端通知服务端打开编辑器。 */
    static void openFromManual() {
        CoreNetwork.CHANNEL.sendToServer(new FromManual());
    }

    public static void fetch(CodeMessages.Source source, int sequence) {
        CoreNetwork.CHANNEL.sendToServer(new Fetch(source, sequence));
    }

    public static void select(int side, int slot, int sequence) {
        CoreNetwork.CHANNEL.sendToServer(new Select(side, slot, sequence));
    }

    public static void change(int revision, int sequence, Edits.Op op) {
        CoreNetwork.CHANNEL.sendToServer(new Change(revision, sequence, op));
    }

    public static void turn(int side, boolean forward, int sequence) {
        CoreNetwork.CHANNEL.sendToServer(new Turn(side, forward, sequence));
    }

    public static void history(int revision, int sequence, boolean redo) {
        CoreNetwork.CHANNEL.sendToServer(new History(revision, sequence, redo));
    }
}
