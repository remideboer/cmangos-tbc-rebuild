package org.tbc.launcher;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaleJavaProcessesTest {
    private static final String AUTH = ServerProcessService.AUTH_JAR;

    @Test
    void commandMatchesWhenJavaDashJarUsesBackslashes() {
        String cmd = "\"C:\\\\java.exe\" -Djava.library.path=native\\tbc-nav -jar "
                + "tbc-auth\\target\\tbc-auth-0.1.0-SNAPSHOT.jar conf\\local-realmd.conf";
        assertTrue(StaleJavaProcesses.commandMatches(cmd, AUTH));
    }

    @Test
    void commandMatchesWhenClasspathMentionsTheJarShouldBeFalse() {
        String cmd = "java -classpath tbc-auth/target/tbc-auth-0.1.0-SNAPSHOT.jar org.tbc.auth.AuthMain";
        assertFalse(StaleJavaProcesses.commandMatches(cmd, AUTH));
    }

    @Test
    void commandMatchesWhenMissingOrOtherJarShouldBeFalse() {
        assertFalse(StaleJavaProcesses.commandMatches(null, AUTH));
        assertFalse(StaleJavaProcesses.commandMatches("-jar " + AUTH, null));
        assertFalse(StaleJavaProcesses.commandMatches("-jar " + AUTH, ""));
        assertFalse(StaleJavaProcesses.commandMatches("-jar " + ServerProcessService.WORLD_JAR, AUTH));
    }

    @Test
    void pidsWhenOutputListsAMatchingJarShouldReturnThatPid() {
        String output = "12|java -classpath something\n"
                + "28720|java -jar tbc-auth\\target\\tbc-auth-0.1.0-SNAPSHOT.jar conf\\local-realmd.conf\n"
                + "no-bar\n"
                + "|missing pid\n"
                + "nope|java -jar tbc-auth\\target\\tbc-auth-0.1.0-SNAPSHOT.jar\n";
        assertEquals(List.of(28720L), StaleJavaProcesses.pids(output, AUTH));
        assertEquals(List.of(), StaleJavaProcesses.pids(null, AUTH));
    }
}
