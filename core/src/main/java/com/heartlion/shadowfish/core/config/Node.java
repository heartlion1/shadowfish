package com.heartlion.shadowfish.core.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 包一层 YAML 读出来的 Map，按「A.B.C」路径取值，类型不对时用默认值。
 * 键名区分大小写（和配置文件写法一致），取不到时再按不区分大小写找一次，免得某个文件写成 enable_realistic。
 */
public final class Node {
    private final Map<String, Object> map;

    public Node(Map<?, ?> map) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        if (map != null) {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                m.put(String.valueOf(e.getKey()), e.getValue());
            }
        }
        this.map = m;
    }

    public static Node empty() {
        return new Node(Collections.emptyMap());
    }

    public Set<String> keys() {
        return map.keySet();
    }

    public boolean has(String path) {
        return raw(path) != null;
    }

    public Object raw(String path) {
        Object cur = this;
        for (String part : path.split("\\.")) {
            if (!(cur instanceof Node)) {
                return null;
            }
            cur = ((Node) cur).direct(part);
            if (cur instanceof Map) {
                cur = new Node((Map<?, ?>) cur);
            }
        }
        return cur;
    }

    private Object direct(String key) {
        Object v = map.get(key);
        if (v != null) {
            return v;
        }
        for (Map.Entry<String, Object> e : map.entrySet()) {
            if (e.getKey().equalsIgnoreCase(key)) {
                return e.getValue();
            }
        }
        return null;
    }

    public Node node(String path) {
        Object v = raw(path);
        return v instanceof Node ? (Node) v : empty();
    }

    public boolean isNode(String path) {
        return raw(path) instanceof Node;
    }

    public String string(String path, String def) {
        Object v = raw(path);
        if (v == null || v instanceof Node) {
            return def;
        }
        return String.valueOf(v);
    }

    /** 第一个存在的路径的字符串。 */
    public String first(String def, String... paths) {
        for (String p : paths) {
            Object v = raw(p);
            if (v != null && !(v instanceof Node)) {
                return String.valueOf(v);
            }
        }
        return def;
    }

    public double num(String path, double def) {
        Object v = raw(path);
        if (v instanceof Number) {
            return ((Number) v).doubleValue();
        }
        if (v instanceof String) {
            try {
                return Double.parseDouble(((String) v).trim());
            } catch (NumberFormatException ignored) {
                return def;
            }
        }
        return def;
    }

    public double firstNum(double def, String... paths) {
        for (String p : paths) {
            if (has(p)) {
                return num(p, def);
            }
        }
        return def;
    }

    public int integer(String path, int def) {
        return (int) Math.round(num(path, def));
    }

    public boolean bool(String path, boolean def) {
        Object v = raw(path);
        if (v instanceof Boolean) {
            return (Boolean) v;
        }
        if (v instanceof String) {
            String s = ((String) v).trim();
            if (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("yes") || s.equals("1")) {
                return true;
            }
            if (s.equalsIgnoreCase("false") || s.equalsIgnoreCase("no") || s.equals("0")) {
                return false;
            }
        }
        return def;
    }

    /** 字符串列表；写成单个字符串时当一项。 */
    public List<String> list(String path) {
        Object v = raw(path);
        List<String> out = new ArrayList<String>();
        if (v instanceof List) {
            for (Object o : (List<?>) v) {
                if (o != null) {
                    out.add(String.valueOf(o));
                }
            }
        } else if (v != null && !(v instanceof Node)) {
            out.add(String.valueOf(v));
        }
        return out;
    }

    /** 是不是写着 null / 空（菜单权限 null 表示不限）。 */
    public static boolean blank(String s) {
        return s == null || s.trim().isEmpty() || s.trim().equalsIgnoreCase("null") || s.trim().equalsIgnoreCase("none");
    }
}
