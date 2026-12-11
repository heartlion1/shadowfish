package com.heartlion.shadowfish.plugin;

import com.heartlion.shadowfish.core.config.Node;
import com.heartlion.shadowfish.core.text.Template;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.command.CommandSender;

/**
 * 文案：先读 Language/lang_&lt;Locale&gt;.yml（服主自己的，可能是 DreamFish 原来那份），缺的键用 jar 里自带的 lang_zh.yml。
 * 变量 {xxx} 先换，再换 placeholder.yml 里的符号（{prefix} 等），最后转 & 色码。
 */
public final class Lang {
    private final Node user;
    private final Node bundled;
    private final Map<String, String> symbols = new HashMap<String, String>();

    public Lang(Node user, Node bundled, Node placeholders) {
        this.user = user == null ? Node.empty() : user;
        this.bundled = bundled == null ? Node.empty() : bundled;
        if (placeholders != null) {
            for (String k : placeholders.keys()) {
                Object v = placeholders.raw(k);
                if (v != null && !(v instanceof Map)) {
                    symbols.put(k, String.valueOf(v));
                }
            }
        }
        if (!symbols.containsKey("prefix")) {
            symbols.put("prefix", "&8[&b钓鱼&8] ");
        }
    }

    public static Map<String, String> vars(Object... kv) {
        Map<String, String> m = new HashMap<String, String>();
        for (int i = 0; i + 1 < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1] == null ? "" : String.valueOf(kv[i + 1]));
        }
        return m;
    }

    private Object raw(String key) {
        Object v = user.raw(key);
        return v != null ? v : bundled.raw(key);
    }

    /** 一行文案；键不存在时返回键名本身（方便看出缺了哪个）。 */
    public String get(String key, Object... kv) {
        Object v = raw(key);
        if (v == null) {
            return key;
        }
        if (v instanceof List) {
            StringBuilder sb = new StringBuilder();
            for (Object o : (List<?>) v) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(o);
            }
            v = sb.toString();
        }
        return Template.format(String.valueOf(v), vars(kv), symbols);
    }

    /** 多行文案（列表）；写成一行字符串也认。 */
    public List<String> list(String key, Object... kv) {
        Object v = raw(key);
        if (v == null) {
            return Collections.emptyList();
        }
        List<String> out = new ArrayList<String>();
        Map<String, String> vars = vars(kv);
        if (v instanceof List) {
            for (Object o : (List<?>) v) {
                out.add(Template.format(String.valueOf(o), vars, symbols));
            }
        } else {
            for (String line : String.valueOf(v).split("\n")) {
                out.add(Template.format(line, vars, symbols));
            }
        }
        return out;
    }

    /** 发给玩家；文案写成空字符串表示不发。 */
    public void send(CommandSender to, String key, Object... kv) {
        if (to == null) {
            return;
        }
        Object v = raw(key);
        if (v == null) {
            to.sendMessage(key);
            return;
        }
        if (v instanceof List) {
            for (String line : list(key, kv)) {
                to.sendMessage(line);
            }
            return;
        }
        String s = get(key, kv);
        if (!s.isEmpty()) {
            to.sendMessage(s);
        }
    }

    /** 把任意文本按同样规则格式化（鱼的 Messages 等）。 */
    public String format(String text, Map<String, String> vars) {
        return Template.format(text, vars, symbols);
    }
}
