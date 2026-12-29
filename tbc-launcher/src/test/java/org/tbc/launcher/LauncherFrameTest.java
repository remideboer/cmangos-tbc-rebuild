package org.tbc.launcher;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

@DisabledIfSystemProperty(named = "java.awt.headless", matches = "true")
class LauncherFrameTest {
    @TempDir
    Path home;
    private RecordingStarter starter;
    private ServerProcessService svc;
    private ClientLauncher client;
    private FakeDialogs dialogs;
    private Path exe;

    @BeforeEach
    void setUp() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        exe = home.resolve("client").resolve("Wow.exe");
        Files.createDirectories(exe.getParent());
        Files.writeString(exe, "exe");
        dialogs = new FakeDialogs();
        Path jdk = home.resolve("jdk");
        Files.createDirectories(jdk.resolve("bin"));
        Files.writeString(jdk.resolve("bin").resolve("java.exe"), "java");
        touch(ServerProcessService.EDITOR_JAR);
        Files.createDirectories(home.resolve("conf"));
        Files.writeString(home.resolve(ServerProcessService.LOCAL_MANGOSD), "mangosd");
        starter = new RecordingStarter();
        svc = new ServerProcessService(home, starter, jdk.toString(), home.resolve("user").toString(), 1L);
        client = new ClientLauncher(home.resolve("conf").resolve(ClientLauncher.SETTINGS_FILE), starter);
    }

    @Test
    void givenFrameWhenShownThenOpenEditorButtonIsFullyVisible() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> {
                frame.setVisible(true);
                frame.validate();
            });
            for (String text : new String[]{
                    "Fresh build", "Open editor", "Open quest editor", "Start client", "Client path…"}) {
                JButton btn = findButton(frame, text);
                assertNotNull(btn, text);
                onEdt(() -> {
                    assertTrue(btn.getWidth() > 0 && btn.getHeight() > 0);
                    Container parent = btn.getParent();
                    Rectangle b = btn.getBounds();
                    assertTrue(b.y + b.height <= parent.getHeight(),
                            text + " clipped at y=" + b.y + " h=" + b.height + " parentH=" + parent.getHeight());
                    assertTrue(b.x + b.width <= parent.getWidth(),
                            text + " clipped at x=" + b.x + " w=" + b.width + " parentW=" + parent.getWidth());
                });
            }
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenFrameWhenShownThenAuthAndWorldLogPanesAreScrollableTenRows() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> {
                frame.setVisible(true);
                frame.validate();
                JTextArea auth = frame.authLogArea();
                JTextArea world = frame.worldLogArea();
                assertEquals(LauncherFrame.LOG_ROWS, auth.getRows());
                assertEquals(LauncherFrame.LOG_ROWS, world.getRows());
                assertFalse(auth.isEditable());
                assertFalse(world.isEditable());
                assertTrue(auth.getParent().getParent() instanceof JScrollPane);
                assertTrue(world.getParent().getParent() instanceof JScrollPane);
            });
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenLogListenerWhenScriptRegistrySpamThenPaneKeepsListeningLine() throws Exception {
        touch(ServerProcessService.AUTH_JAR);
        touch(ServerProcessService.WORLD_JAR);
        Files.writeString(home.resolve(ServerProcessService.LOCAL_REALMD), "realmd");
        LauncherFrame frame = constructFrame();
        try {
            StringBuilder worldOut = new StringBuilder();
            for (int i = 0; i < LauncherFrame.LOG_MAX_LINES + 50; i++) {
                worldOut.append("WARN  o.t.w.s.ScriptRegistry - unknown ScriptName boss_")
                        .append(i)
                        .append(", falling back to generic AI\n");
            }
            worldOut.append("INFO  o.t.world.WorldMain - tbc-world listening 0.0.0.0:8085 tick 50ms\n");
            starter.authStdout = "auth-line\n";
            starter.worldStdout = worldOut.toString();
            svc.startServers();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (System.nanoTime() < deadline) {
                AtomicReference<String> worldText = new AtomicReference<>();
                onEdt(() -> worldText.set(frame.worldLogArea().getText()));
                if (worldText.get().contains("tbc-world listening")) {
                    break;
                }
                Thread.sleep(20);
            }
            onEdt(() -> {
                String text = frame.worldLogArea().getText();
                assertTrue(text.contains("tbc-world listening"), text);
                assertFalse(text.contains("unknown ScriptName"), text);
            });
            assertTrue(Files.readString(home.resolve("logs").resolve("world.log")).contains("unknown ScriptName"));
            svc.stopServers();
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenLogListenerWhenLineArrivesThenAuthPaneShowsText() throws Exception {
        touch(ServerProcessService.AUTH_JAR);
        touch(ServerProcessService.WORLD_JAR);
        Files.writeString(home.resolve(ServerProcessService.LOCAL_REALMD), "realmd");
        LauncherFrame frame = constructFrame();
        try {
            starter.authStdout = "auth-line\n";
            starter.worldStdout = "world-line\n";
            svc.startServers();
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (System.nanoTime() < deadline) {
                AtomicReference<String> authText = new AtomicReference<>();
                AtomicReference<String> worldText = new AtomicReference<>();
                onEdt(() -> {
                    authText.set(frame.authLogArea().getText());
                    worldText.set(frame.worldLogArea().getText());
                });
                if (authText.get().contains("auth-line") && worldText.get().contains("world-line")) {
                    break;
                }
                Thread.sleep(20);
            }
            onEdt(() -> {
                assertTrue(frame.authLogArea().getText().contains("auth-line"));
                assertTrue(frame.worldLogArea().getText().contains("world-line"));
            });
            svc.stopServers();
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenFreshBuildWhenClickedThenRunsBuildBatAndShowsOutput() throws Exception {
        Files.writeString(home.resolve("build.bat"), "@echo off\n");
        starter.buildStdout = "packaged\n";
        LauncherFrame frame = constructFrame();
        try {
            JButton build = findButton(frame, "Fresh build");
            assertNotNull(build, "Fresh build");
            onEdt(() -> build.doClick());
            awaitCalls(1);
            String joined = String.join(" ", starter.calls.get(0));
            assertTrue(joined.contains("cmd.exe"), joined);
            assertTrue(joined.contains("build.bat"), joined);
            awaitAuthLog(frame, "packaged");
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenServersRunningWhenFreshBuildClickedThenStopsThemBeforeBuildBat() throws Exception {
        touch(ServerProcessService.AUTH_JAR);
        touch(ServerProcessService.WORLD_JAR);
        Files.writeString(home.resolve(ServerProcessService.LOCAL_REALMD), "realmd");
        Files.writeString(home.resolve("build.bat"), "@echo off\n");
        svc.startServers();
        LauncherFrame frame = constructFrame();
        try {
            JButton build = findButton(frame, "Fresh build");
            assertNotNull(build, "Fresh build");
            onEdt(() -> build.doClick());
            awaitCalls(3);
            String joined = String.join(" ", starter.calls.get(2)).replace('\\', '/');
            assertTrue(joined.contains("build.bat"), joined);
            assertFalse(svc.isAuthRunning());
            assertFalse(svc.isWorldRunning());
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenOpenEditorWhenClickedThenSpawnsEditorJar() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            JButton editor = findButton(frame, "Open editor");
            onEdt(() -> editor.doClick());
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
            while (starter.calls.isEmpty() && System.nanoTime() < deadline) {
                Thread.sleep(20);
            }
            assertTrue(starter.calls.size() >= 1);
            String joined = String.join(" ", starter.calls.get(0)).replace('\\', '/');
            assertTrue(joined.contains("tbc-editor/"), joined);
            assertTrue(joined.contains("local-mangosd.conf"), joined);
            assertFalse(joined.contains("--quest"), joined);
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenOpenQuestEditorWhenClickedThenSpawnsEditorJarWithQuestFlag() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            JButton editor = findButton(frame, "Open quest editor");
            assertNotNull(editor, "Open quest editor");
            onEdt(() -> editor.doClick());
            awaitCalls(1);
            String joined = String.join(" ", starter.calls.get(0)).replace('\\', '/');
            assertTrue(joined.contains("tbc-editor/"), joined);
            assertTrue(joined.contains("local-mangosd.conf"), joined);
            assertTrue(joined.contains("--quest"), joined);
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenNoClientPathWhenStartClientClickedThenAsksForExeAndStartsIt() throws Exception {
        dialogs.browseResult = exe;
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> findButton(frame, "Start client").doClick());
            awaitCalls(1);
            assertEquals(1, dialogs.browseCalls);
            assertEquals(List.of(exe.toString()), starter.calls.get(0));
            assertEquals(exe, client.clientPath().orElseThrow());
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenNoClientPathWhenBrowseCancelledThenNothingStartsAndPathStaysUnset() throws Exception {
        dialogs.browseResult = null;
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> findButton(frame, "Start client").doClick());
            Thread.sleep(100);
            assertEquals(1, dialogs.browseCalls);
            assertTrue(starter.calls.isEmpty());
            assertFalse(client.hasClientPath());
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void crossFactionBoxShouldDefaultOnAndWriteTheWorldConf() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> assertTrue(frame.crossFactionBox().isSelected()));
            onEdt(() -> frame.crossFactionBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf")).contains("CrossFactionNeutral = 0"));
            onEdt(() -> frame.crossFactionBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf")).contains("CrossFactionNeutral = 1"));
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void hunterBeastControlBoxShouldDefaultOnAndWriteTheWorldConf() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> assertTrue(frame.hunterBeastControlBox().isSelected()));
            onEdt(() -> frame.hunterBeastControlBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf"))
                    .contains("HunterBeastControlSpells = 0"));
            onEdt(() -> frame.hunterBeastControlBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf"))
                    .contains("HunterBeastControlSpells = 1"));
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void freeEquipmentBoxShouldDefaultOffAndWriteTheWorldConf() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> assertFalse(frame.freeEquipmentBox().isSelected()));
            onEdt(() -> frame.freeEquipmentBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf"))
                    .contains("FreeEquipment.Enable = 1"));
            onEdt(() -> frame.freeEquipmentBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf"))
                    .contains("FreeEquipment.Enable = 0"));
        } finally {
            onEdt(frame::dispose);
        }
    }

    /** TP-SL34-1126: both speeds show the default, are written as they are chosen and are there the next time. */
    @Test
    void speedsShouldBeWrittenToTheWorldConf() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> {
                assertEquals(2.5, frame.speedPanel().walkField().getValue());
                assertEquals(4.75, frame.speedPanel().runField().getValue());
                frame.speedPanel().walkField().setValue(3.0);
                frame.speedPanel().runField().setValue(5.5);
            });
            String conf = Files.readString(home.resolve("conf/local-mangosd.conf"));
            assertTrue(conf.contains("CalmPace.WalkSpeed = 3.0"), conf);
            assertTrue(conf.contains("CalmPace.Speed = 5.5"), conf);
        } finally {
            onEdt(frame::dispose);
        }
        LauncherFrame next = constructFrame();
        try {
            onEdt(() -> assertEquals(3.0, next.speedPanel().walkField().getValue()));
            onEdt(() -> assertEquals(5.5, next.speedPanel().runField().getValue()));
        } finally {
            onEdt(next::dispose);
        }
    }

    /** TP-SL34-1127: typed text counts within the limits only; the running speed goes with the checkbox of the calm pace. */
    @Test
    void speedsShouldKeepToTheirLimits() throws Exception {
        Path conf = home.resolve("conf/local-mangosd.conf");
        Files.writeString(conf, "CalmPace.WalkSpeed = 40\nCalmPace.Speed = quick\n");
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> {
                assertEquals(4.5, frame.speedPanel().walkField().getValue());
                assertEquals(4.75, frame.speedPanel().runField().getValue());
                type(frame.speedPanel().runField(), "9");
                assertEquals(4.75, frame.speedPanel().runField().getValue());
                type(frame.speedPanel().runField(), "6.25");
                assertEquals(6.25, frame.speedPanel().runField().getValue());
                assertTrue(frame.speedPanel().runField().isEnabled());
                frame.deviationBox("CalmPace.Enable").doClick();
                assertFalse(frame.speedPanel().runField().isEnabled());
                assertTrue(frame.speedPanel().walkField().isEnabled());
            });
            assertTrue(Files.readString(conf).contains("CalmPace.Speed = 6.25"));
        } finally {
            onEdt(frame::dispose);
        }
    }

    private static void type(JSpinner field, String text) {
        ((JSpinner.DefaultEditor) field.getEditor()).getTextField().setText(text);
    }

    /** TP-SL34-841 */
    @Test
    void travelDonkeyBoxShouldDefaultOnAndWriteTheWorldConf() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> assertTrue(frame.travelDonkeyBox().isSelected()));
            onEdt(() -> frame.travelDonkeyBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf")).contains("TravelDonkey.Enable = 0"));
        } finally {
            onEdt(frame::dispose);
        }
        LauncherFrame next = constructFrame();
        try {
            onEdt(() -> assertFalse(next.travelDonkeyBox().isSelected(), "remembered the next time"));
            onEdt(() -> next.travelDonkeyBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf")).contains("TravelDonkey.Enable = 1"));
        } finally {
            onEdt(next::dispose);
        }
    }

    @Test
    void deviationBoxesShouldShowAndWriteTheWorldConf() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            for (WorldSwitch setting : WorldSwitch.DEVIATIONS.values()) {
                onEdt(() -> assertEquals(setting.byDefault(), frame.deviationBox(setting.key()).isSelected(), setting.key()));
                onEdt(() -> frame.deviationBox(setting.key()).doClick());
                assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf"))
                        .contains(setting.key() + " = " + (setting.byDefault() ? "0" : "1")), setting.key());
            }
        } finally {
            onEdt(frame::dispose);
        }
        LauncherFrame next = constructFrame();
        try {
            for (WorldSwitch setting : WorldSwitch.DEVIATIONS.values()) {
                onEdt(() -> assertEquals(!setting.byDefault(), next.deviationBox(setting.key()).isSelected(), setting.key()));
            }
        } finally {
            onEdt(next::dispose);
        }
    }

    @Test
    void holidaysBoxShouldDefaultOnAndWriteTheWorldConf() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> assertTrue(frame.holidaysBox().isSelected()));
            onEdt(() -> frame.holidaysBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf")).contains("Holidays.Enable = 0"));
        } finally {
            onEdt(frame::dispose);
        }
        LauncherFrame next = constructFrame();
        try {
            onEdt(() -> assertFalse(next.holidaysBox().isSelected(), "remembered the next time"));
            onEdt(() -> next.holidaysBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf")).contains("Holidays.Enable = 1"));
        } finally {
            onEdt(next::dispose);
        }
    }

    @Test
    void debugMcpBoxShouldDefaultOffAndWriteTheWorldConf() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> assertFalse(frame.debugMcpBox().isSelected()));
            onEdt(() -> frame.debugMcpBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf"))
                    .contains("DebugMcp.Enable = 1"));
            onEdt(() -> frame.debugMcpBox().doClick());
            assertTrue(Files.readString(home.resolve("conf/local-mangosd.conf"))
                    .contains("DebugMcp.Enable = 0"));
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void realmlistFieldsShouldShowTheClientFileAndSaveBackToIt() throws Exception {
        Path wtf = exe.resolveSibling("realmlist.wtf");
        Files.writeString(wtf, "set realmlist 127.0.0.1\r\n");
        client.setClientPath(exe);
        LauncherFrame frame = constructFrame();
        try {
            RealmlistPanel panel = frame.realmlistPanel();
            onEdt(() -> {
                assertTrue(isUnder(frame.tabs().getComponentAt(1), panel));
                assertEquals("127.0.0.1", panel.hostField().getText());
                assertEquals("3724", panel.portField().getText());
                panel.hostField().setText("192.168.1.20");
                panel.portField().setText("3725");
                findButton(panel, "Save").doClick();
            });
            assertEquals("set realmlist 192.168.1.20:3725\r\n", Files.readString(wtf));
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void realmlistShouldKeepTheFileAndSayWhyWhenTheHostIsWrong() throws Exception {
        Path wtf = exe.resolveSibling("realmlist.wtf");
        Files.writeString(wtf, "set realmlist 127.0.0.1\r\n");
        client.setClientPath(exe);
        LauncherFrame frame = constructFrame();
        try {
            RealmlistPanel panel = frame.realmlistPanel();
            onEdt(() -> {
                panel.hostField().setText("not a host");
                findButton(panel, "Save").doClick();
                assertTrue(frame.statusText().startsWith("Host"), frame.statusText());
            });
            assertEquals("set realmlist 127.0.0.1\r\n", Files.readString(wtf));
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void realmlistFieldsShouldFollowTheClientPath() throws Exception {
        Files.writeString(exe.resolveSibling("realmlist.wtf"), "set realmlist lab.example\r\n");
        dialogs.browseResult = exe;
        LauncherFrame frame = constructFrame();
        try {
            RealmlistPanel panel = frame.realmlistPanel();
            onEdt(() -> {
                assertFalse(panel.hostField().isEnabled());
                assertFalse(findButton(panel, "Save").isEnabled());
                findButton(frame, "Client path…").doClick();
                assertTrue(panel.hostField().isEnabled());
                assertEquals("lab.example", panel.hostField().getText());
            });
            dialogs.manageResult = ClientPathDialogs.Choice.CLEAR;
            onEdt(() -> {
                findButton(frame, "Client path…").doClick();
                assertFalse(panel.hostField().isEnabled());
                assertEquals("", panel.hostField().getText());
            });
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenFrameWhenShownThenSettingsTabHoldsWorldToggles() throws Exception {
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> {
                frame.setVisible(true);
                frame.validate();
                JTabbedPane tabs = frame.tabs();
                assertNotNull(tabs);
                assertEquals("Play", tabs.getTitleAt(0));
                assertEquals("Settings", tabs.getTitleAt(1));
                assertTrue(isUnder(tabs.getComponentAt(1), frame.crossFactionBox()));
                assertTrue(isUnder(tabs.getComponentAt(1), frame.hunterBeastControlBox()));
                assertTrue(isUnder(tabs.getComponentAt(1), frame.freeEquipmentBox()));
                assertTrue(isUnder(tabs.getComponentAt(1), frame.holidaysBox()));
                assertTrue(isUnder(tabs.getComponentAt(1), frame.travelDonkeyBox()));
                assertTrue(isUnder(tabs.getComponentAt(1), frame.debugMcpBox()));
                assertFalse(isUnder(tabs.getComponentAt(0), frame.crossFactionBox()));
            });
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenClientPathSetWhenStartClientClickedThenStartsWithoutAsking() throws Exception {
        client.setClientPath(exe);
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> findButton(frame, "Start client").doClick());
            awaitCalls(1);
            assertEquals(0, dialogs.browseCalls);
            assertEquals(List.of(exe.toString()), starter.calls.get(0));
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenClientPathSetWhenClientPathClickedAndClearChosenThenPathIsReset() throws Exception {
        client.setClientPath(exe);
        dialogs.manageResult = ClientPathDialogs.Choice.CLEAR;
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> findButton(frame, "Client path…").doClick());
            assertEquals(exe, dialogs.managedCurrent);
            assertFalse(client.hasClientPath());
            assertTrue(starter.calls.isEmpty());
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenClientPathSetWhenClientPathClickedAndBrowseChosenThenPathChanges() throws Exception {
        client.setClientPath(exe);
        Path other = home.resolve("client2").resolve("Wow.exe");
        Files.createDirectories(other.getParent());
        Files.writeString(other, "exe");
        dialogs.manageResult = ClientPathDialogs.Choice.BROWSE;
        dialogs.browseResult = other;
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> findButton(frame, "Client path…").doClick());
            assertEquals(other, client.clientPath().orElseThrow());
            assertTrue(starter.calls.isEmpty());
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenNoClientPathWhenClientPathClickedThenBrowsesDirectly() throws Exception {
        dialogs.browseResult = exe;
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> findButton(frame, "Client path…").doClick());
            assertNull(dialogs.managedCurrent);
            assertEquals(exe, client.clientPath().orElseThrow());
        } finally {
            onEdt(frame::dispose);
        }
    }

    @Test
    void givenClientPathSetWhenClientPathClickedAndCancelledThenPathKept() throws Exception {
        client.setClientPath(exe);
        dialogs.manageResult = ClientPathDialogs.Choice.CANCEL;
        LauncherFrame frame = constructFrame();
        try {
            onEdt(() -> findButton(frame, "Client path…").doClick());
            assertEquals(exe, client.clientPath().orElseThrow());
        } finally {
            onEdt(frame::dispose);
        }
    }

    private void awaitAuthLog(LauncherFrame frame, String needle) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (System.nanoTime() < deadline) {
            AtomicReference<String> text = new AtomicReference<>();
            onEdt(() -> text.set(frame.authLogArea().getText()));
            if (text.get() != null && text.get().contains(needle)) {
                return;
            }
            Thread.sleep(20);
        }
        onEdt(() -> assertTrue(frame.authLogArea().getText().contains(needle), frame.authLogArea().getText()));
    }

    private void awaitCalls(int n) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (starter.calls.size() < n && System.nanoTime() < deadline) {
            Thread.sleep(20);
        }
        assertTrue(starter.calls.size() >= n);
    }

    private LauncherFrame constructFrame() throws Exception {
        AtomicReference<LauncherFrame> out = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> out.set(
                new LauncherFrame(svc, client, dialogs, new ProjectBuild(home, starter))));
        return out.get();
    }

    private static final class FakeDialogs implements ClientPathDialogs {
        Path browseResult;
        int browseCalls;
        Choice manageResult = Choice.CANCEL;
        Path managedCurrent;

        @Override
        public java.util.Optional<Path> browse() {
            browseCalls++;
            return java.util.Optional.ofNullable(browseResult);
        }

        @Override
        public Choice manage(Path current) {
            managedCurrent = current;
            return manageResult;
        }
    }

    private static void onEdt(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    private void touch(String relative) throws IOException {
        Path p = home.resolve(relative);
        Files.createDirectories(p.getParent());
        Files.writeString(p, "x");
    }

    private static boolean isUnder(Component root, Component child) {
        for (Component c = child; c != null; c = c.getParent()) {
            if (c == root) {
                return true;
            }
        }
        return false;
    }

    private static JButton findButton(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof JButton b && text.equals(b.getText())) {
                return b;
            }
            if (c instanceof Container nested) {
                JButton found = findButton(nested, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static final class RecordingStarter implements ProcessStarter {
        final List<List<String>> calls = new ArrayList<>();
        String authStdout = "";
        String worldStdout = "";
        String buildStdout = "";

        @Override
        public Process start(List<String> command, Path workDir, Path logFile, boolean pipeOutput) {
            calls.add(List.copyOf(command));
            String joined = String.join(" ", command).replace('\\', '/');
            String stdout = joined.contains("tbc-auth/") ? authStdout
                    : joined.contains("tbc-world/") ? worldStdout
                    : joined.contains("build.bat") ? buildStdout : "";
            return new FakeProcess(stdout);
        }
    }

    private static final class FakeProcess extends Process {
        private final byte[] stdout;
        private InputStream in;

        FakeProcess(String stdout) {
            this.stdout = stdout.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        }

        @Override
        public OutputStream getOutputStream() {
            return new ByteArrayOutputStream();
        }

        @Override
        public synchronized InputStream getInputStream() {
            if (in == null) {
                in = new ByteArrayInputStream(stdout);
            }
            return in;
        }

        @Override
        public InputStream getErrorStream() {
            return new ByteArrayInputStream(new byte[0]);
        }

        @Override
        public int waitFor() {
            return 0;
        }

        @Override
        public int exitValue() {
            return 0;
        }

        @Override
        public void destroy() {
        }

        @Override
        public boolean isAlive() {
            return true;
        }
    }
}
