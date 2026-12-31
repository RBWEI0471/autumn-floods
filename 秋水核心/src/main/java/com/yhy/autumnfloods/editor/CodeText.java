package com.yhy.autumnfloods.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** 代码文字的分词与整理格式，两端共用。分词边界与 HexParse 一致。 */
public final class CodeText {
    private static final String INDENT = "    ";
    private static final int INLINE_LIST = 48;
    /** 缩进项在咒法内容里是这样的注释。 */
    private static final Pattern BLANK_COMMENT = Pattern.compile("\\n\\s*");
    private static final Set<String> OPENERS = Set.of("(", "{", "[", "open_paren");
    private static final Set<String> CLOSERS = Set.of(")", "}", "]", "close_paren");
    private static final Set<String> ESCAPES = Set.of("\\", "escape");

    public enum Kind {
        WORD, OPEN, CLOSE, ESCAPE, STRING, LINE_COMMENT, BLOCK_COMMENT, NEWLINE, SEPARATOR, OTHER
    }

    /** closed 为 false 表示字符串或块注释没有结束。 */
    public record Token(Kind kind, int start, int end, boolean closed) {}

    private CodeText() {}

    public static boolean isIndent(String comment) {
        return BLANK_COMMENT.matcher(comment).matches();
    }

    public static boolean wordPart(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' || c == '.'
                || c == '/' || c == '-' || c == ':' || c == '#' || c >= 0x100;
    }

    public static List<Token> tokens(String text) {
        var result = new ArrayList<Token>();
        var length = text.length();
        var i = 0;
        while (i < length) {
            var c = text.charAt(i);
            var end = i + 1;
            var closed = true;
            Kind kind;
            if (text.startsWith("//", i)) {
                var newline = text.indexOf('\n', i);
                end = newline < 0 ? length : newline;
                kind = Kind.LINE_COMMENT;
            } else if (text.startsWith("/*", i)) {
                var close = text.indexOf("*/", i + 2);
                closed = close >= 0;
                end = closed ? close + 2 : length;
                kind = Kind.BLOCK_COMMENT;
            } else if (c == '"') {
                while (end < length && text.charAt(end) != '"') end += text.charAt(end) == '\\' ? 2 : 1;
                closed = end < length;
                end = Math.min(length, end + 1);
                kind = Kind.STRING;
            } else if (c == '\n') {
                kind = Kind.NEWLINE;
            } else if (c == ' ' || c == '\t' || c == ',' || c == ';' || c == '\r') {
                kind = Kind.SEPARATOR;
            } else if (c == '(' || c == '{' || c == '[') {
                kind = Kind.OPEN;
            } else if (c == ')' || c == '}' || c == ']') {
                kind = Kind.CLOSE;
            } else if (c == '\\') {
                kind = Kind.ESCAPE;
            } else if (wordPart(c)) {
                // 词中的 // 和 /* 仍是词的一部分，与 HexParse 一致
                while (end < length && wordPart(text.charAt(end))) end++;
                kind = Kind.WORD;
            } else {
                kind = Kind.OTHER;
            }
            result.add(new Token(kind, i, end, closed));
            i = end;
        }
        return result;
    }

    /** 整理格式时的一个单位。 */
    private record Atom(String text, Kind kind, int newlines) {}

    private static List<Atom> atoms(String text) {
        var result = new ArrayList<Atom>();
        var newlines = 0;
        var glued = false;
        for (var token : tokens(text)) {
            if (token.kind() == Kind.NEWLINE) {
                newlines++;
                glued = false;
                continue;
            }
            if (token.kind() == Kind.SEPARATOR) {
                glued = false;
                continue;
            }
            var piece = text.substring(token.start(), token.end());
            var kind = token.kind();
            if (kind == Kind.WORD) {
                if (OPENERS.contains(piece)) kind = Kind.OPEN;
                else if (CLOSERS.contains(piece)) kind = Kind.CLOSE;
                else if (ESCAPES.contains(piece)) kind = Kind.ESCAPE;
            }
            var literal = kind == Kind.WORD || kind == Kind.STRING || kind == Kind.OTHER;
            // 原文里紧挨着的词和字符串不拆开
            if (glued && literal) {
                var last = result.remove(result.size() - 1);
                result.add(new Atom(last.text() + piece, Kind.WORD, last.newlines()));
            } else {
                result.add(new Atom(piece, kind, newlines));
            }
            glued = literal;
            newlines = 0;
        }
        return result;
    }

    private static final class Writer {
        private final List<String> lines = new ArrayList<>();
        private final StringBuilder line = new StringBuilder();
        private int depth;

        void add(String piece) {
            if (line.length() == 0) line.append(INDENT.repeat(depth)).append(piece);
            else line.append(", ").append(piece);
        }

        void flush() {
            if (line.length() == 0) return;
            lines.add(line.toString());
            line.setLength(0);
        }
    }

    /**
     * 按内省与反思、列表的层级分行缩进。只按结构换行，不限行宽（过长的行由编辑框折着显示）。
     * 只动分隔符和空白，记号与注释原样保留。
     */
    public static String format(String text) {
        var atoms = atoms(text);
        var writer = new Writer();
        for (var i = 0; i < atoms.size(); i++) {
            var atom = atoms.get(i);
            if (atom.newlines() > 1 && (writer.line.length() > 0 || !writer.lines.isEmpty())) {
                writer.flush();
                writer.lines.add("");
            }
            switch (atom.kind()) {
                case ESCAPE -> {
                    var next = i + 1 < atoms.size() ? atoms.get(i + 1) : null;
                    // 考察后面的括号只是被压栈的图案，不开合层级
                    if (next != null && (next.kind() == Kind.OPEN || next.kind() == Kind.CLOSE)
                            && !next.text().equals("[") && !next.text().equals("]")) {
                        writer.add(atom.text() + ", " + next.text());
                        i++;
                    } else {
                        writer.add(atom.text());
                    }
                }
                case OPEN -> {
                    var end = atom.text().equals("[") ? shortList(atoms, i) : -1;
                    if (end >= 0) {
                        writer.add(joined(atoms, i, end));
                        i = end;
                    } else {
                        writer.flush();
                        writer.add(atom.text());
                        writer.flush();
                        writer.depth++;
                    }
                }
                case CLOSE -> {
                    writer.flush();
                    writer.depth = Math.max(0, writer.depth - 1);
                    writer.add(atom.text());
                    writer.flush();
                }
                case LINE_COMMENT -> {
                    var comment = atom.text().stripTrailing();
                    if (atom.newlines() > 0) writer.flush();
                    if (writer.line.length() > 0) writer.line.append(' ').append(comment);
                    else if (atom.newlines() == 0 && !writer.lines.isEmpty())
                        writer.lines.set(writer.lines.size() - 1, writer.lines.get(writer.lines.size() - 1) + " " + comment);
                    else writer.add(comment);
                    writer.flush();
                }
                case BLOCK_COMMENT -> {
                    if (atom.newlines() > 0) writer.flush();
                    writer.add(atom.text());
                    if (i + 1 >= atoms.size() || atoms.get(i + 1).newlines() > 0) writer.flush();
                }
                default -> writer.add(atom.text());
            }
        }
        writer.flush();
        return String.join("\n", writer.lines);
    }

    /** 不含子列表和注释的短列表写在一行里；返回收尾记号的下标，否则 -1。 */
    private static int shortList(List<Atom> atoms, int open) {
        var length = 2;
        for (var i = open + 1; i < atoms.size(); i++) {
            var atom = atoms.get(i);
            if (atom.text().equals("]")) return i;
            if (atom.kind() != Kind.WORD && atom.kind() != Kind.STRING) return -1;
            length += atom.text().length() + 2;
            if (length > INLINE_LIST) return -1;
        }
        return -1;
    }

    private static String joined(List<Atom> atoms, int open, int close) {
        var result = new StringBuilder("[");
        for (var i = open + 1; i < close; i++) {
            if (i > open + 1) result.append(", ");
            result.append(atoms.get(i).text());
        }
        return result.append(']').toString();
    }
}
