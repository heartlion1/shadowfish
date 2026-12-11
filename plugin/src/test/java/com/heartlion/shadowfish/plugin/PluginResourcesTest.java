package com.heartlion.shadowfish.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.heartlion.shadowfish.core.config.Node;
import com.heartlion.shadowfish.plugin.fight.HudView;
import com.heartlion.shadowfish.plugin.panel.PanelTheme;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class PluginResourcesTest {
    private static final Path SRC = Paths.get("src/main/java");
    private static final Pattern KEY = Pattern.compile(
            "\"((?:Command|Argument|Permission|Fishing|Title|Actionbar|Item|Menu|Player|Guide|Help|List|Shadow)"
                    + "\\.[A-Za-z_.]+[A-Za-z])\"");

    private static String readAll() throws IOException {
        try (Stream<Path> s = Files.walk(SRC)) {
            List<Path> files = s.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
            StringBuilder sb = new StringBuilder();
            for (Path p : files) {
                sb.append(new String(Files.readAllBytes(p), StandardCharsets.UTF_8)).append('\n');
            }
            return sb.toString();
        }
    }

    @Test
    void everyLangKeyInCodeExistsInBundledLang() throws IOException {
        Node lang = DataFiles.bundled("Language/lang_zh.yml");
        assertNotNull(lang);
        Set<String> missing = new TreeSet<String>();
        Matcher m = KEY.matcher(readAll());
        int n = 0;
        while (m.find()) {
            n++;
            if (lang.raw(m.group(1)) == null) {
                missing.add(m.group(1));
            }
        }
        for (com.heartlion.shadowfish.plugin.menu.Page p : com.heartlion.shadowfish.plugin.menu.Page.values()) {
            for (String k : new String[]{p.titleKey(), p.tabKey()}) {
                if (lang.raw(k) == null) {
                    missing.add(k);
                }
            }
        }
        assertTrue(n > 80, "找到的文案键太少：" + n);
        assertTrue(missing.isEmpty(), "lang_zh.yml 缺这些键：" + missing);
    }

    private static final Pattern HUD_ID = Pattern.compile("[a-z0-9_.:-]{1,64}");
    private static final Set<String> HUD_TYPES = new HashSet<String>(Arrays.asList("text", "image", "slot", "item",
            "canvas", "entity"));

    @Test
    void biteHudIsValidDeclarativeHud() {
        Lang lang = new Lang(null, DataFiles.bundled("Language/lang_zh.yml"), null);
        for (boolean tex : new boolean[]{true, false}) {
            JsonObject hud = HudView.bite(lang, tex, "shadowfish/wafu/", "#2A2421");
            assertTrue(HUD_ID.matcher(hud.get("id").getAsString()).matches());
            JsonArray comps = hud.getAsJsonArray("components");
            assertTrue(comps.size() > 0);
            Set<String> ids = new HashSet<String>();
            for (JsonElement e : comps) {
                JsonObject c = e.getAsJsonObject();
                assertTrue(HUD_TYPES.contains(c.get("type").getAsString()), c.toString());
                assertTrue(ids.add(c.get("id").getAsString()), "重复 id " + c);
                if (c.get("type").getAsString().equals("image")) {
                    assertTrue(c.get("texture").getAsString().startsWith("shadowfish/wafu/hud_"), c.toString());
                }
                assertTrue(!c.has("text") || !c.get("text").getAsString().contains("Shadow."), "缺文案 " + c);
            }
        }
    }

    @Test
    void bundledThemesParse() throws IOException {
        for (String name : new String[]{"wafu", "plain"}) {
            String json = new String(Files.readAllBytes(Paths.get("src/main/resources/panels/" + name + ".json")),
                    StandardCharsets.UTF_8);
            PanelTheme t = PanelTheme.parse(json);
            assertEquals(name.equals("wafu"), t.textures());
            assertTrue(t.color("hudText").startsWith("#"));
        }
    }

    /** 代码里写死的贴图名都要在 tools/themes 画出来的贴图里。 */
    @Test
    void referencedTexturesAreDrawn() throws IOException {
        Path dir = Paths.get("../resourcepack/assets/shadowui/textures/gui/shadowfish/wafu");
        if (!Files.isDirectory(dir)) {
            return;
        }
        Set<String> drawn = new HashSet<String>();
        try (Stream<Path> s = Files.list(dir)) {
            s.forEach(p -> drawn.add(p.getFileName().toString().replace(".png", "")));
        }
        Matcher m = Pattern.compile("\"((?:hud|cell|bar|panel|tab|btn)[a-z0-9_]*)\"").matcher(readAll());
        List<String> missing = new ArrayList<String>();
        while (m.find()) {
            String t = m.group(1);
            if (t.endsWith("_") || t.equals("panel") && false) {
                continue;
            }
            if (!drawn.contains(t) && !missing.contains(t)) {
                missing.add(t);
            }
        }
        missing.removeIf(t -> !t.startsWith("hud_") && !t.startsWith("cell") && !t.startsWith("bar_")
                && !t.equals("panel"));
        assertTrue(missing.isEmpty(), "没画的贴图：" + missing);
    }
}
