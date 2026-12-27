package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** TP-SL34-969: Shadowfang Keep, test for test, with content/script-trials/arugal.lua instead of ArugalAI. */
class ArugalLuaTest extends ShadowfangKeepInstanceTest {
    @TempDir
    Path dir;

    private World world;

    @Override
    void prepare(World world) throws Exception {
        this.world = world;
        Path conf = dir.resolve("world.conf");
        Files.writeString(conf, "Scripts.Enable = 1\nScripts.Dir = " + dir + "\n");
        Files.copy(Path.of("..", "content", "script-trials", "arugal.lua"), dir.resolve("arugal.lua"));
        world.scripts.host.start(world, Conf.load(conf, null));
    }

    @AfterEach
    void everyArugalWasTheOneInLua() {
        for (GameMap map : world.maps()) {
            for (Creature c : map.creatures.values()) {
                if ("boss_arugal".equals(c.scriptName)) {
                    assertNotNull(c.npcScript, "his script failed, see the log");
                    assertNotEquals("ScriptedAI", c.ai.aiName());
                }
            }
        }
    }
}
