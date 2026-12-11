package com.heartlion.shadowfish.core.text;

import java.util.Map;

/**
 * 文案替换：先换上下文变量（{fish}、{player}…），再换 placeholder.yml 里的符号（{prefix}、{star}…），最后把 &amp; 色码换成 §。
 * 没有对应值的 {xxx} 原样留着。
 */
public final class Template {
    private Template() {
    }

    public static String format(String text, Map<String, String> vars, Map<String, String> symbols) {
        if (text == null) {
            return "";
        }
        String s = replace(text, vars);
        s = replace(s, symbols);
        // 符号里也可能引用变量（比如 {prefix} 里写了 {player}）
        s = replace(s, vars);
        return color(s);
    }

    static String replace(String text, Map<String, String> map) {
        if (map == null || map.isEmpty() || text.indexOf('{') < 0) {
            return text;
        }
        StringBuilder out = new StringBuilder(text.length() + 16);
        int i = 0;
        while (i < text.length()) {
            char ch = text.charAt(i);
            if (ch == '{') {
                int end = text.indexOf('}', i + 1);
                if (end > i) {
                    String key = text.substring(i + 1, end);
                    String v = map.get(key);
                    if (v != null) {
                        out.append(v);
                        i = end + 1;
                        continue;
                    }
                }
            }
            out.append(ch);
            i++;
        }
        return out.toString();
    }

    /** &amp;a → §a（只换后面跟着合法色码字符的 &amp;）。 */
    public static String color(String s) {
        if (s == null || s.indexOf('&') < 0) {
            return s;
        }
        char[] c = s.toCharArray();
        for (int i = 0; i < c.length - 1; i++) {
            if (c[i] == '&' && "0123456789AaBbCcDdEeFfKkLlMmNnOoRr".indexOf(c[i + 1]) >= 0) {
                c[i] = '§';
                c[i + 1] = Character.toLowerCase(c[i + 1]);
            }
        }
        return new String(c);
    }

    /** 去掉 § 色码。 */
    public static String strip(String s) {
        return s == null ? "" : s.replaceAll("§.", "");
    }
}
