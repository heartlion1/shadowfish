package com.heartlion.shadowfish.core;

import static org.junit.jupiter.api.Assertions.*;

import com.heartlion.shadowfish.core.text.Marker;
import com.heartlion.shadowfish.core.text.Template;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TextTest {
    @Test
    void variablesThenSymbols() {
        Map<String, String> vars = new HashMap<String, String>();
        vars.put("fish", "&d彩虹鱼");
        vars.put("player", "Lion");
        Map<String, String> sym = new HashMap<String, String>();
        sym.put("prefix", "&8[&b钓鱼&8] ");
        String s = Template.format("{prefix}&a{player} 钓到了 {fish} {unknown}", vars, sym);
        assertEquals("§8[§b钓鱼§8] §aLion 钓到了 §d彩虹鱼 {unknown}", s);
    }

    @Test
    void markerRoundTripAndInvisible() {
        String m = Marker.encode('F', "彩虹鱼");
        String line = "§7鳞片在阳光下会变色。" + m;
        String[] d = Marker.decode(line);
        assertNotNull(d);
        assertEquals("F", d[0]);
        assertEquals("彩虹鱼", d[1]);
        assertEquals("鳞片在阳光下会变色。", Template.strip(line), "标记全是色码，去掉色码后看不见");
        assertEquals("§7鳞片在阳光下会变色。", Marker.strip(line));
        assertNull(Marker.decode("§r§a普通的 lore"));
        assertNull(Marker.decode("彩虹鱼"));
    }
}
