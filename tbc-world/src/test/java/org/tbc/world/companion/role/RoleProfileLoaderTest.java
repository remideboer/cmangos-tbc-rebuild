package org.tbc.world.companion.role;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RoleProfileLoaderTest {
    @AfterEach
    void reset() {
        RoleProfileLoader.reset();
    }

    @Test
    void profileWhenNoYamlShouldReturnDefaults() {
        RoleProfileLoader.reset();
        RoleProfile p = RoleProfileLoader.profile(CompanionRole.HEALER);
        assertEquals(CompanionRole.HEALER, p.role());
        assertTrue(p.dpsWhenIdle());
        assertEquals(AbilityTag.HEAL, p.healPriority().get(0));
    }

    @Test
    void loadDirectoryWhenContentRolesPresentShouldPreferYaml() {
        Path dir = Path.of("content", "companions", "roles");
        if (!java.nio.file.Files.isDirectory(dir)) {
            dir = Path.of("tbc-server", "content", "companions", "roles");
        }
        RoleProfileLoader.loadDirectory(dir);
        RoleProfile tank = RoleProfileLoader.profile(CompanionRole.TANK);
        assertEquals(CompanionRole.TANK, tank.role());
        assertEquals(AbilityTag.TAUNT, tank.damagePriority().get(0));
    }
}
