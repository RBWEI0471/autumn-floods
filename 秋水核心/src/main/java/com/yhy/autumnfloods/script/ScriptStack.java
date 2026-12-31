package com.yhy.autumnfloods.script;

import at.petrak.hexcasting.api.casting.iota.Iota;
import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Scriptable;
import dev.latvian.mods.rhino.ScriptableObject;
import dev.latvian.mods.rhino.Wrapper;
import java.util.ArrayList;
import java.util.List;

/**
 * 交给脚本图案的栈：用法同数组（push、pop、splice、slice、下标、遍历），读到时才包装元素。
 * 原栈从不改动，事故时直接沿用原映像。前 keep 个元素沿用原栈，其余在 tail 里。
 */
final class ScriptStack extends ScriptableObject {
    private final List<Iota> base;
    private final ArrayList<Object> tail = new ArrayList<>(4);
    private int keep;

    ScriptStack(Context cx, Scriptable scope, List<Iota> base) {
        super(scope, ScriptableObject.getArrayPrototype(scope, cx));
        this.base = base;
        this.keep = base.size();
    }

    /** 本次执行后的新栈。 */
    List<Iota> result() {
        List<Iota> result = new ArrayList<>(length());
        result.addAll(base.subList(0, keep));
        for (Object value : tail) result.add((Iota) value);
        return result;
    }

    private int length() {
        return keep + tail.size();
    }

    private void thaw(int index) {
        if (index >= keep) return;
        tail.addAll(0, base.subList(index, keep));
        keep = index;
    }

    private void resize(int length) {
        if (length <= keep) {
            keep = length;
            tail.clear();
        } else if (length < length()) {
            tail.subList(length - keep, tail.size()).clear();
        } else {
            while (length() < length) tail.add(null);
        }
    }

    @Override
    public String getClassName() {
        return "Array";
    }

    @Override
    public boolean has(Context cx, int index, Scriptable start) {
        return index >= 0 && index < length();
    }

    @Override
    public Object get(Context cx, int index, Scriptable start) {
        if (index < 0 || index >= length()) return Scriptable.NOT_FOUND;
        Object value = index < keep ? base.get(index) : tail.get(index - keep);
        return Context.javaToJS(cx, value, getParentScope());
    }

    @Override
    public void put(Context cx, int index, Scriptable start, Object value) {
        thaw(index);
        if (index >= length()) resize(index + 1);
        tail.set(index - keep, Wrapper.unwrapped(value));
    }

    @Override
    public void delete(Context cx, int index) {
        if (index < 0 || index >= length()) return;
        thaw(index);
        tail.set(index - keep, null);
    }

    @Override
    public boolean has(Context cx, String name, Scriptable start) {
        return "length".equals(name) || super.has(cx, name, start);
    }

    @Override
    public Object get(Context cx, String name, Scriptable start) {
        return "length".equals(name) ? Integer.valueOf(length()) : super.get(cx, name, start);
    }

    @Override
    public void put(Context cx, String name, Scriptable start, Object value) {
        if ("length".equals(name)) resize(((Number) value).intValue());
        else super.put(cx, name, start, value);
    }
}
