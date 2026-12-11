package com.heartlion.shadowfish.core;

import static org.junit.jupiter.api.Assertions.*;

import com.heartlion.shadowfish.core.storage.Database;
import com.heartlion.shadowfish.core.storage.FishStore;
import com.heartlion.shadowfish.core.storage.PlayerData;
import java.io.File;
import java.nio.file.Files;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 验收 10 的数据部分：存了再读回来一样（SQLite 和 MySQL 兼容模式的 H2 都测）。 */
class StoreTest {
    private static void roundTrip(Database db, boolean sqlite) throws Exception {
        try (FishStore store = new FishStore(db, "test_shadowfish_", sqlite)) {
            store.init();
            store.init();
            UUID id = UUID.randomUUID();
            PlayerData d = store.load(id, "Lion");
            assertEquals(1, d.level);
            d.level = 16;
            d.exp = 12.5;
            d.hookedBait = "机械饵";
            d.lastBait = "机械饵";
            assertTrue(d.recordCatch("彩虹鱼", 1000L));
            assertFalse(d.recordCatch("彩虹鱼", 2000L));
            d.recordCatch("大白鲨", 3000L);
            store.save(d.snapshot());
            d.recordCatch("大白鲨", 4000L);
            store.save(d.snapshot());
            PlayerData back = store.load(id, "Lion");
            assertEquals(16, back.level);
            assertEquals(12.5, back.exp);
            assertEquals(4, back.totalCaught);
            assertEquals("机械饵", back.hookedBait);
            assertEquals(2, back.count("彩虹鱼"));
            assertEquals(1000L, back.catches.get("彩虹鱼").first);
            assertEquals(2, back.count("大白鲨"));
        }
    }

    @Test
    void sqlite() throws Exception {
        File dir = Files.createTempDirectory("sf").toFile();
        String url = "jdbc:sqlite:" + new File(dir, "player.db").getAbsolutePath();
        roundTrip(new Database(url, null, null, null, 1, 10), true);
    }

    @Test
    void mysqlMode() throws Exception {
        String url = "jdbc:h2:mem:sf" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        roundTrip(new Database(url, "sa", "", "org.h2.Driver", 2, 10), false);
    }
}
