package com.yhy.autumnfloods.trial;

import at.petrak.hexcasting.api.casting.SpellList;
import at.petrak.hexcasting.api.casting.eval.SpecialPatterns;
import at.petrak.hexcasting.api.casting.math.HexPattern;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.ListIota;
import at.petrak.hexcasting.api.casting.iota.PatternIota;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 一次施法的记录。开哪些项由脚本在开始事件里决定。 */
public final class TrialRecord {
    private final ServerPlayer player;
    private final int stage;

    private Set<String> watched;
    private final Set<String> ran = new HashSet<>();
    private boolean conjuredLight, movedSelf, ranPatternList, mishap, success;

    private Set<String> allowed;
    private String outside;
    private Component outsideName;

    private int keepNotes;
    private int noteCount;
    private final List<double[]> notes = new ArrayList<>();

    private boolean checkRuns;
    private TrialNode running;
    private int selfRuns, generations;
    private boolean dirtyStack;

    TrialRecord(ServerPlayer player, int stage) {
        this.player = player;
        this.stage = stage;
    }

    public ServerPlayer player() { return player; }
    public int stage() { return stage; }

    // 以下在开始事件里调用。

    /** 记下这个图案有没有实际执行过。 */
    public void watch(String id) {
        if (watched == null) watched = new HashSet<>();
        watched.add(id);
    }

    /** 只许这些图案，只查本次施法；第一个名单外的图案记下后不再检查。 */
    public void limit(Set<String> ids) { allowed = ids; }

    /** 记录音符，最多保存 keep 个，总数照计。 */
    public void recordNotes(int keep) { keepNotes = keep; }

    /** 比对自我运行。 */
    public void checkSelfRuns() { checkRuns = true; }

    // 以下在结束事件里读。

    public boolean ran(String id) { return ran.contains(id); }
    public boolean conjuredLight() { return conjuredLight; }
    public boolean movedSelf() { return movedSelf; }
    public boolean ranPatternList() { return ranPatternList; }
    /** 整次施法跑完且没有任何事故。 */
    public boolean success() { return success; }
    public String outside() { return outside; }
    /** 名单外的是特殊图案时，它自带参数的名称；其余为 null。 */
    public Component outsideName() { return outsideName; }
    public int noteCount() { return noteCount; }
    public int keptNotes() { return notes.size(); }
    /** [乐器序号, 音高, 相对当时眼部的 x, y, z] */
    public double[] note(int index) { return notes.get(index); }
    public int selfRuns() { return selfRuns; }
    /** 自我运行一代套一代的最大层数。 */
    public int generations() { return generations; }
    public boolean dirtyStack() { return dirtyStack; }

    // 以下由挂接调用。

    public boolean checkingSelfRuns() { return checkRuns; }
    boolean needsIds() { return watched != null || allowed != null; }

    public void onPattern(String id, Component special, boolean inParens) {
        if (allowed != null && outside == null && !allowed.contains(id)) {
            outside = id;
            outsideName = special;
        }
        if (inParens) return;
        if (watched != null && watched.contains(id)) ran.add(id);
    }

    public void onFrame(TrialNode node) { running = node; }

    /** 赫尔墨斯取走栈顶开始运行时；stack 仍含要运行的那一项。 */
    public void onHermes(List<? extends Iota> stack) {
        if (!(stack.get(stack.size() - 1) instanceof ListIota list)) return;
        if (!ranPatternList) {
            for (Iota iota : list.getList()) {
                if (iota instanceof PatternIota) {
                    ranPatternList = true;
                    break;
                }
            }
        }
    }

    /**
     * 赫尔墨斯开始运行 list 时返回这次运行；stack 仍含要运行的那一项。
     * 装在单个图案、或写在外层字面里的小列表中再运行外层整个咒术，仍算外层的下一代。
     */
    public TrialNode enter(SpellList list, List<? extends Iota> stack) {
        for (TrialNode node = running; node != null; node = node.parent()) {
            if (same(node.list(), list)) {
                selfRuns++;
                generations = Math.max(generations, node.generation() + 1);
                for (int i = stack.size() - 2; i >= 0 && !dirtyStack; i--) {
                    Iota iota = stack.get(i);
                    dirtyStack = iota instanceof ListIota || iota instanceof PatternIota;
                }
                return new TrialNode(list, node.generation() + 1, node.parent());
            }
            if (node.parent() == null || node.list().size() != 1 && !quotes(node.parent().list(), node.list())) break;
        }
        return new TrialNode(list, 0, running);
    }

    /** inner 是否写在 outer 的字面里：逐层嵌套的列表项，或内省与反思之间的一段。 */
    private static boolean quotes(SpellList outer, SpellList inner) {
        var rest = outer.iterator();
        for (int start = 0; rest.hasNext(); start++) {
            Iota iota = rest.next();
            if (iota instanceof ListIota list
                    && (same(list.getList(), inner) || quotes(list.getList(), inner))) return true;
            if (is(iota, SpecialPatterns.INTROSPECTION) && same(parenthesized(outer, start), inner)) return true;
        }
        return false;
    }

    /** 从 start 处的内省起，照原版括号与深思的规则收下的列表；没有配对时返回 null。 */
    private static List<Iota> parenthesized(SpellList list, int start) {
        var out = new ArrayList<Iota>();
        var iotas = list.iterator();
        for (int i = 0; i <= start; i++) iotas.next();
        int depth = 1;
        boolean escaped = false;
        while (iotas.hasNext()) {
            Iota iota = iotas.next();
            if (!escaped) {
                if (is(iota, SpecialPatterns.CONSIDERATION)) {
                    escaped = true;
                    continue;
                }
                if (is(iota, SpecialPatterns.INTROSPECTION)) depth++;
                else if (is(iota, SpecialPatterns.RETROSPECTION) && --depth == 0) return out;
            }
            escaped = false;
            out.add(iota);
        }
        return null;
    }

    private static boolean is(Iota iota, HexPattern pattern) {
        return iota instanceof PatternIota drawn && drawn.getPattern().sigsEqual(pattern);
    }

    private static boolean same(List<Iota> a, SpellList b) {
        if (a == null || a.size() != b.size()) return false;
        var right = b.iterator();
        for (Iota iota : a) {
            if (!same(iota, right.next())) return false;
        }
        return true;
    }

    /**
     * 与相等之馏化结果相同。原版对列表正反各比一次，不相等的深层嵌套表耗时按层数翻倍，
     * 这里列表只比一遍。
     */
    private static boolean same(Iota a, Iota b) {
        if (!(a instanceof ListIota x) || !(b instanceof ListIota y)) return Iota.tolerates(a, b);
        return x.size() == y.size() && x.depth() == y.depth() && same(x.getList(), y.getList());
    }

    private static boolean same(SpellList a, SpellList b) {
        if (a.size() != b.size()) return false;
        var left = a.iterator();
        var right = b.iterator();
        while (left.hasNext() && right.hasNext()) {
            if (!same(left.next(), right.next())) return false;
        }
        return !left.hasNext() && !right.hasNext();
    }

    public void onLight() { conjuredLight = true; }

    public void onMotion(Entity target, Vec3 motion) {
        if (target == player && motion.lengthSqr() > 0) movedSelf = true;
    }

    public void onNote(Vec3 target, int instrument, int pitch) {
        if (keepNotes == 0) return;
        noteCount++;
        if (notes.size() >= keepNotes) return;
        var offset = target.subtract(player.getEyePosition());
        notes.add(new double[] {instrument, pitch, offset.x, offset.y, offset.z});
    }

    public void onMishap() { mishap = true; }

    void finish(boolean resolved) { success = resolved && !mishap; }
}
