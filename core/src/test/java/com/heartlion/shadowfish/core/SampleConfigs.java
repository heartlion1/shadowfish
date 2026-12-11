package com.heartlion.shadowfish.core;

import com.heartlion.shadowfish.core.config.EntryParser;
import com.heartlion.shadowfish.core.config.Node;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map;
import org.yaml.snakeyaml.Yaml;

/** 读插件自带的样例配置（plugin/src/main/resources/Configuration）。 */
public final class SampleConfigs {
    private SampleConfigs() {
    }

    public static Node load(String name) throws IOException {
        File f = new File("../plugin/src/main/resources/Configuration/" + name);
        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        Object o = new Yaml().load(text);
        return new Node((Map<?, ?>) o);
    }

    public static EntryParser parser() {
        return new EntryParser((m, d) -> m.isEmpty() ? "材料没写" : null, 1, 20, 100, Arrays.asList("杂项"));
    }
}
