package com.heartlion.shadowfish.plugin;

import com.heartlion.shadowfish.core.config.Node;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * 读写配置文件。所有 yml 由插件自己按 UTF-8 读（去掉 BOM；不是合法 UTF-8 时按 GBK 读），
 * 再交给 YamlConfiguration.loadFromString，这样 Windows 上存成 GBK 的中文文件、或者服务器默认编码不是 UTF-8 时都不会乱码。
 * 插件从不改写已经存在的配置文件。
 */
public final class DataFiles {
    private final File dir;
    private final Logger log;

    public DataFiles(File dir, Logger log) {
        this.dir = dir;
        this.log = log;
    }

    public File dir() {
        return dir;
    }

    public File file(String path) {
        return new File(dir, path);
    }

    /**
     * 第一次启动（plugins/ShadowFish/ 下还没有 Configuration/）并且有 plugins/DreamFish/ 时，把它整个复制过来。
     * 原来的 DreamFish 文件夹不动。返回是否复制了。
     */
    public boolean importDreamFish(File pluginsDir) {
        File source = new File(pluginsDir, "DreamFish");
        if (!source.isDirectory() || new File(dir, "Configuration").exists()) {
            return false;
        }
        final Path from = source.toPath();
        final Path to = dir.toPath();
        try {
            Files.walkFileTree(from, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) throws IOException {
                    Files.createDirectories(to.resolve(from.relativize(d).toString()));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path f, BasicFileAttributes attrs) throws IOException {
                    Path target = to.resolve(from.relativize(f).toString());
                    if (!Files.exists(target)) {
                        Files.copy(f, target, StandardCopyOption.COPY_ATTRIBUTES);
                    }
                    return FileVisitResult.CONTINUE;
                }
            });
            log.info("第一次启动：已把 plugins/DreamFish/ 复制到 plugins/ShadowFish/（原文件夹没动）");
            return true;
        } catch (IOException e) {
            log.log(Level.WARNING, "复制 plugins/DreamFish/ 失败，改用自带的样例配置", e);
            return false;
        }
    }

    /** 文件不存在时，从 jar 里复制自带的那份。 */
    public void saveDefault(String path) {
        File f = file(path);
        if (f.exists()) {
            return;
        }
        InputStream in = DataFiles.class.getResourceAsStream("/" + path);
        if (in == null) {
            return;
        }
        try {
            Files.createDirectories(f.getParentFile().toPath());
            Files.copy(in, f.toPath());
        } catch (IOException e) {
            log.log(Level.WARNING, "写不出默认文件 " + f, e);
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // 读完了
            }
        }
    }

    /** 读一个 yml 文件成 Node；文件不存在返回空 Node，格式错误时报错并返回 null。 */
    public Node load(String path) {
        File f = file(path);
        if (!f.isFile()) {
            return new Node(new LinkedHashMap<String, Object>());
        }
        try {
            return parse(decode(Files.readAllBytes(f.toPath())), path);
        } catch (IOException | InvalidConfigurationException e) {
            log.severe("配置文件 " + f + " 格式有错，没有读进来：" + e.getMessage());
            return null;
        }
    }

    /** jar 里自带的那份（语言文件缺键时拿来补）。 */
    public static Node bundled(String path) {
        InputStream in = DataFiles.class.getResourceAsStream("/" + path);
        if (in == null) {
            return new Node(new LinkedHashMap<String, Object>());
        }
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return parse(decode(out.toByteArray()), path);
        } catch (IOException | InvalidConfigurationException e) {
            return new Node(new LinkedHashMap<String, Object>());
        } finally {
            try {
                in.close();
            } catch (IOException ignored) {
                // 读完了
            }
        }
    }

    static String decode(byte[] bytes) {
        int start = bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB
                && (bytes[2] & 0xFF) == 0xBF ? 3 : 0;
        ByteBuffer buf = ByteBuffer.wrap(bytes, start, bytes.length - start);
        try {
            return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(buf).toString();
        } catch (CharacterCodingException e) {
            return new String(bytes, start, bytes.length - start, Charset.forName("GBK"));
        }
    }

    private static Node parse(String text, String name) throws InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(text);
        return new Node(toMap(y));
    }

    /** YamlConfiguration → 普通 Map（保持顺序），给 core 的 Node 用。 */
    static Map<String, Object> toMap(ConfigurationSection s) {
        Map<String, Object> m = new LinkedHashMap<String, Object>();
        for (String k : s.getKeys(false)) {
            Object v = s.get(k);
            if (v instanceof ConfigurationSection) {
                m.put(k, toMap((ConfigurationSection) v));
            } else {
                m.put(k, v);
            }
        }
        return m;
    }
}
