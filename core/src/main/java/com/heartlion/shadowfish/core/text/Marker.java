package com.heartlion.shadowfish.core.text;

import java.nio.charset.StandardCharsets;

/**
 * 物品上的隐藏标记：把「SF1|种类|条目id」的 UTF-8 字节写成一串 §十六进制 色码，接在 lore 最后一行末尾。
 * 客户端不显示色码，所以看不见；玩家没法用铁砧改 lore，所以卖鱼时认这个标记，不认名字。
 */
public final class Marker {
    public static final String HEADER = "SF1|";
    private static final String START = "§r";

    private Marker() {
    }

    /** kind：F = 鱼，B = 饵。 */
    public static String encode(char kind, String id) {
        byte[] bytes = (HEADER + kind + "|" + id).getBytes(StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder(START);
        for (byte b : bytes) {
            String hex = String.format("%02x", b & 0xff);
            sb.append('§').append(hex.charAt(0)).append('§').append(hex.charAt(1));
        }
        return sb.toString();
    }

    /** 从一行 lore 里读标记，返回 {种类, id}；没有标记时返回 null。 */
    public static String[] decode(String line) {
        if (line == null) {
            return null;
        }
        int from = 0;
        while (true) {
            int at = line.indexOf(START, from);
            if (at < 0) {
                return null;
            }
            String[] r = tryDecode(line, at + START.length());
            if (r != null) {
                return r;
            }
            from = at + 1;
        }
    }

    private static String[] tryDecode(String line, int pos) {
        StringBuilder hex = new StringBuilder();
        int i = pos;
        while (i + 1 < line.length() && line.charAt(i) == '§'
                && Character.digit(line.charAt(i + 1), 16) >= 0) {
            hex.append(line.charAt(i + 1));
            i += 2;
        }
        if (hex.length() < 2 || hex.length() % 2 != 0) {
            return null;
        }
        byte[] bytes = new byte[hex.length() / 2];
        for (int k = 0; k < bytes.length; k++) {
            bytes[k] = (byte) Integer.parseInt(hex.substring(k * 2, k * 2 + 2), 16);
        }
        String s = new String(bytes, StandardCharsets.UTF_8);
        if (!s.startsWith(HEADER) || s.length() < HEADER.length() + 3 || s.charAt(HEADER.length() + 1) != '|') {
            return null;
        }
        return new String[]{String.valueOf(s.charAt(HEADER.length())), s.substring(HEADER.length() + 2)};
    }

    /** 把一行 lore 里的标记去掉（显示用）。 */
    public static String strip(String line) {
        String[] d = decode(line);
        if (d == null) {
            return line;
        }
        int at = line.lastIndexOf(START);
        return at >= 0 ? line.substring(0, at) : line;
    }
}
