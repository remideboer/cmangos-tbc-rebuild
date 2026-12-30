package org.tbc.launcher;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.BoxLayout;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

/**
 * The window of the launcher: lights for the servers, buttons to start and stop, their logs, and the settings.
 *
 * <p>Changes when: the window looks or works in another way.
 * <p>Works with: {@link ServerProcessService} (starts and stops), {@link StatusPoller} (keeps the lights right),
 * {@link ClientLauncher} (starts the game), {@link WorldSwitch}, {@link SpeedPanel} and {@link RealmlistPanel} (the
 * settings).
 */
public final class LauncherFrame extends JFrame {
    static final int LOG_ROWS = 10;
    static final int LOG_MAX_LINES = 500;
    private final ServerProcessService service;
    private final StatusPoller poller;
    private final JLabel mysqlLight = lightLabel("MySQL");
    private final JLabel authLight = lightLabel("Auth");
    private final JLabel worldLight = lightLabel("World");
    private final JLabel authStatus = new JLabel("Auth: stopped");
    private final JLabel worldStatus = new JLabel("World: stopped");
    private final JTextArea authLog = logArea();
    private final JTextArea worldLog = logArea();
    private final JLabel status = new JLabel("MySQL and the 8606 client stay external. This is not a slice.");
    private final JButton startBtn = new JButton("Start servers");
    private final JButton stopBtn = new JButton("Stop servers");
    private final JButton restartBtn = new JButton("Restart servers");
    private final JButton freshBuildBtn = new JButton("Fresh build");
    private final JButton adminBtn = new JButton("Open admin");
    private final JButton editorBtn = new JButton("Open editor");
    private final JButton questEditorBtn = new JButton("Open quest editor");
    private final JButton clientBtn = new JButton("Start client");
    private final JButton clientPathBtn = new JButton("Client path…");
    private final JCheckBox crossFaction = new JCheckBox("Neutral opposing factions");
    private final JCheckBox hunterBeastControl = new JCheckBox("Hunter beast-control spells");
    private final JCheckBox holidays = new JCheckBox("Holidays such as Winter Veil and Hallow's End (next world start)");
    private final JCheckBox travelDonkey = new JCheckBox("Everyone rides a travel donkey from level 1 (next world start)");
    private final JCheckBox freeEquipment = new JCheckBox("Everyone wears everything, with proficiency (next world start)");
    private final Map<WorldSwitch, JCheckBox> deviations = new LinkedHashMap<>();
    private final JCheckBox debugMcp = new JCheckBox("Debug MCP (localhost inspect)");
    private final RealmlistPanel realmlist;
    private final SpeedPanel speed;
    private final JTabbedPane tabs = new JTabbedPane();
    private final ClientLauncher client;
    private final ClientPathDialogs dialogs;
    private final ProjectBuild build;
    private boolean closing;

    public LauncherFrame(ServerProcessService service, ClientLauncher client) {
        this(service, client, null, new ProjectBuild(service.home(), new ProcessBuilderStarter()));
    }

    LauncherFrame(ServerProcessService service, ClientLauncher client, ClientPathDialogs dialogs) {
        this(service, client, dialogs, new ProjectBuild(service.home(), new ProcessBuilderStarter()));
    }

    LauncherFrame(ServerProcessService service, ClientLauncher client, ClientPathDialogs dialogs, ProjectBuild build) {
        super("TBC Launcher");
        this.service = service;
        this.client = client;
        this.dialogs = dialogs != null ? dialogs : ClientPathDialogs.swing(this);
        this.build = build;
        this.realmlist = new RealmlistPanel(client, status::setText);
        this.speed = new SpeedPanel(service.home(), status::setText);
        this.poller = new StatusPoller(service);
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        setSize(760, 560);
        setLocationRelativeTo(null);
        JPanel lights = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 4));
        lights.add(mysqlLight);
        lights.add(authLight);
        lights.add(worldLight);
        JPanel servers = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        servers.add(startBtn);
        servers.add(stopBtn);
        servers.add(restartBtn);
        servers.add(freshBuildBtn);
        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        tools.add(adminBtn);
        tools.add(editorBtn);
        tools.add(questEditorBtn);
        tools.add(clientBtn);
        tools.add(clientPathBtn);
        JPanel buttons = new JPanel(new GridLayout(3, 1, 0, 0));
        buttons.add(lights);
        buttons.add(servers);
        buttons.add(tools);
        JPanel play = new JPanel(new BorderLayout());
        play.add(buttons, BorderLayout.NORTH);
        JPanel center = new JPanel(new GridBagLayout());
        center.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 4, 8);
        c.gridx = 0;
        c.gridy = 0;
        c.anchor = GridBagConstraints.NORTHWEST;
        center.add(authStatus, c);
        c.gridx = 1;
        c.weightx = 1;
        c.weighty = 0.5;
        c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(0, 0, 4, 0);
        center.add(scroll(authLog, "Auth log"), c);
        c.gridx = 0;
        c.gridy = 1;
        c.weightx = 0;
        c.weighty = 0;
        c.fill = GridBagConstraints.NONE;
        c.insets = new Insets(0, 0, 0, 8);
        center.add(worldStatus, c);
        c.gridx = 1;
        c.weightx = 1;
        c.weighty = 0.5;
        c.fill = GridBagConstraints.BOTH;
        c.insets = new Insets(0, 0, 0, 0);
        center.add(scroll(worldLog, "World log"), c);
        play.add(center, BorderLayout.CENTER);
        JPanel settings = new JPanel();
        settings.setLayout(new BoxLayout(settings, BoxLayout.Y_AXIS));
        settings.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        crossFaction.setSelected(CrossFactionConf.read(service.home()));
        crossFaction.addActionListener(e -> saveCrossFaction());
        hunterBeastControl.setSelected(HunterBeastControlConf.read(service.home()));
        hunterBeastControl.addActionListener(e -> saveHunterBeastControl());
        freeEquipment.setSelected(WorldSwitch.FREE_EQUIPMENT.read(service.home()));
        freeEquipment.addActionListener(e -> save(WorldSwitch.FREE_EQUIPMENT, freeEquipment, "equipment"));
        travelDonkey.setSelected(WorldSwitch.TRAVEL_DONKEY.read(service.home()));
        travelDonkey.addActionListener(e -> save(WorldSwitch.TRAVEL_DONKEY, travelDonkey, "travel donkey"));
        holidays.setSelected(WorldSwitch.HOLIDAYS.read(service.home()));
        holidays.addActionListener(e -> save(WorldSwitch.HOLIDAYS, holidays, "holiday"));
        debugMcp.setSelected(DebugMcpConf.read(service.home()));
        debugMcp.addActionListener(e -> saveDebugMcp());
        settings.add(crossFaction);
        settings.add(hunterBeastControl);
        settings.add(freeEquipment);
        settings.add(holidays);
        settings.add(travelDonkey);
        settings.add(deviationPanel());
        JCheckBox calm = deviationBox("CalmPace.Enable");
        speed.calm(calm.isSelected());
        calm.addItemListener(e -> speed.calm(calm.isSelected()));
        settings.add(speed);
        settings.add(debugMcp);
        JLabel mcpHint = new JLabel("Debug MCP binds 127.0.0.1 only. Cursor stdio proxy talks to that port.");
        mcpHint.setBorder(BorderFactory.createEmptyBorder(8, 4, 0, 0));
        settings.add(mcpHint);
        settings.add(realmlist);
        for (java.awt.Component row : settings.getComponents()) {
            ((javax.swing.JComponent) row).setAlignmentX(LEFT_ALIGNMENT);
        }
        tabs.addTab("Play", play);
        tabs.addTab("Settings", settings);
        status.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        add(tabs, BorderLayout.CENTER);
        add(status, BorderLayout.SOUTH);
        service.setAuthLogListener(line -> appendLog(authLog, line));
        service.setWorldLogListener(line -> appendLog(worldLog, line));
        startBtn.addActionListener(e -> {
            if (!confirmMysqlForStart()) {
                return;
            }
            authLog.setText("");
            worldLog.setText("");
            run("Starting servers…", () -> {
                service.startServers();
                return "Servers started.";
            });
        });
        stopBtn.addActionListener(e -> run("Stopping servers…", () -> {
            service.stopServers();
            return "Servers stopped.";
        }));
        restartBtn.addActionListener(e -> {
            if (!confirmMysqlForStart()) {
                return;
            }
            authLog.setText("");
            worldLog.setText("");
            run("Restarting servers…", () -> {
                service.restartServers();
                return "Servers restarted.";
            });
        });
        freshBuildBtn.addActionListener(e -> {
            authLog.setText("");
            run("Building…", () -> {
                if (service.isAuthRunning() || service.isWorldRunning()) {
                    service.stopServers();
                }
                build.run(line -> appendLog(authLog, line));
                return "Build finished.";
            });
        });
        adminBtn.addActionListener(e -> run("Opening admin…", () -> {
            service.openAdmin();
            return "Admin opened.";
        }));
        editorBtn.addActionListener(e -> run("Opening editor…", () -> {
            service.openEditor();
            return "Editor opened.";
        }));
        questEditorBtn.addActionListener(e -> run("Opening quest editor…", () -> {
            service.openQuestEditor();
            return "Quest editor opened.";
        }));
        clientBtn.addActionListener(e -> onStartClient());
        clientPathBtn.addActionListener(e -> onClientPath());
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                onClose();
            }
        });
        refreshRunning();
        poller.start(this::applyLights);
    }

    @Override
    public void dispose() {
        poller.close();
        super.dispose();
    }

    JLabel mysqlLight() {
        return mysqlLight;
    }

    JLabel authLight() {
        return authLight;
    }

    JLabel worldLight() {
        return worldLight;
    }

    JCheckBox crossFactionBox() {
        return crossFaction;
    }

    JCheckBox hunterBeastControlBox() {
        return hunterBeastControl;
    }

    JCheckBox travelDonkeyBox() {
        return travelDonkey;
    }

    JCheckBox holidaysBox() {
        return holidays;
    }

    JCheckBox freeEquipmentBox() {
        return freeEquipment;
    }

    JCheckBox deviationBox(String key) {
        return deviations.entrySet().stream().filter(e -> e.getKey().key().equals(key)).findFirst().orElseThrow().getValue();
    }

    JCheckBox debugMcpBox() {
        return debugMcp;
    }

    SpeedPanel speedPanel() {
        return speed;
    }

    RealmlistPanel realmlistPanel() {
        return realmlist;
    }

    String statusText() {
        return status.getText();
    }

    JTabbedPane tabs() {
        return tabs;
    }

    private void saveCrossFaction() {
        try {
            CrossFactionConf.write(service.home(), crossFaction.isSelected());
        } catch (java.io.IOException e) {
            status.setText("Could not save neutral factions setting.");
        }
    }

    private void saveHunterBeastControl() {
        try {
            HunterBeastControlConf.write(service.home(), hunterBeastControl.isSelected());
        } catch (java.io.IOException e) {
            status.setText("Could not save hunter beast-control setting.");
        }
    }

    /** One checkbox for each deviation, in two columns so that the realmlist stays in sight. */
    private JPanel deviationPanel() {
        JPanel panel = new JPanel(new GridLayout(0, 2, 12, 0));
        panel.setBorder(BorderFactory.createTitledBorder("Different from 2.4.3 (next world start)"));
        WorldSwitch.DEVIATIONS.forEach((text, setting) -> {
            JCheckBox box = new JCheckBox(text);
            box.setSelected(setting.read(service.home()));
            box.addActionListener(e -> save(setting, box, setting.key()));
            deviations.put(setting, box);
            panel.add(box);
        });
        panel.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, panel.getPreferredSize().height));
        return panel;
    }

    private void save(WorldSwitch setting, JCheckBox box, String name) {
        try {
            setting.write(service.home(), box.isSelected());
        } catch (java.io.IOException e) {
            status.setText("Could not save the " + name + " setting.");
        }
    }

    private void saveDebugMcp() {
        try {
            DebugMcpConf.write(service.home(), debugMcp.isSelected());
        } catch (java.io.IOException e) {
            status.setText("Could not save debug MCP setting.");
        }
    }

    JTextArea authLogArea() {
        return authLog;
    }

    JTextArea worldLogArea() {
        return worldLog;
    }

    private static JTextArea logArea() {
        JTextArea a = new JTextArea(LOG_ROWS, 48);
        a.setEditable(false);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        return a;
    }

    private static JScrollPane scroll(JTextArea area, String title) {
        JScrollPane sp = new JScrollPane(area);
        sp.setBorder(BorderFactory.createTitledBorder(title));
        sp.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        return sp;
    }

    private static void appendLog(JTextArea area, String line) {
        if (!LogPaneLines.uiVisible(line)) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            area.append(line);
            area.append("\n");
            int lines = area.getLineCount();
            if (lines > LOG_MAX_LINES) {
                try {
                    int end = area.getLineEndOffset(lines - LOG_MAX_LINES - 1);
                    area.replaceRange("", 0, end);
                } catch (javax.swing.text.BadLocationException ignored) {
                }
            }
            area.setCaretPosition(area.getDocument().getLength());
        });
    }

    /** Unset path → ask for the exe first; then start the client in its own folder. */
    private void onStartClient() {
        if (!client.hasClientPath() && !browseClientPath()) {
            status.setText("Client path not set.");
            return;
        }
        run("Starting client…", () -> {
            client.startClient();
            return "Client started.";
        });
    }

    /** Unset → browse; set → change, reset or keep. */
    private void onClientPath() {
        if (!client.hasClientPath()) {
            browseClientPath();
            return;
        }
        ClientPathDialogs.Choice choice = dialogs.manage(client.clientPath().orElseThrow());
        if (choice == ClientPathDialogs.Choice.CLEAR) {
            client.clearClientPath();
            realmlist.reload();
            status.setText("Client path reset.");
        } else if (choice == ClientPathDialogs.Choice.BROWSE) {
            browseClientPath();
        }
    }

    private boolean browseClientPath() {
        var picked = dialogs.browse();
        if (picked.isEmpty()) {
            return false;
        }
        try {
            client.setClientPath(picked.get());
        } catch (LauncherException e) {
            status.setText(e.getMessage());
            return false;
        }
        realmlist.reload();
        status.setText("Client: " + picked.get());
        return true;
    }

    private void onClose() {
        if (closing) {
            return;
        }
        if (!service.isAuthRunning() && !service.isWorldRunning()) {
            dispose();
            return;
        }
        int r = JOptionPane.showOptionDialog(
                this,
                "Servers are running. Stop them before exit?",
                "TBC Launcher",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                new Object[]{"Stop", "Leave running", "Cancel"},
                "Cancel");
        if (r == JOptionPane.CANCEL_OPTION || r == JOptionPane.CLOSED_OPTION) {
            return;
        }
        if (r == JOptionPane.NO_OPTION) {
            dispose();
            return;
        }
        closing = true;
        run("Stopping servers…", () -> {
            service.stopServers();
            return "Servers stopped.";
        }, () -> dispose());
    }

    private void run(String busy, Supplier<String> work) {
        run(busy, work, null);
    }

    private void run(String busy, Supplier<String> work, Runnable afterOk) {
        status.setText(busy);
        setBusy(true);
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return work.get();
            }

            @Override
            protected void done() {
                setBusy(false);
                refreshRunning();
                try {
                    status.setText(get());
                    if (afterOk != null) {
                        afterOk.run();
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    status.setText("Interrupted.");
                    closing = false;
                } catch (ExecutionException e) {
                    closing = false;
                    Throwable c = e.getCause() == null ? e : e.getCause();
                    String msg = c.getMessage() == null ? c.getClass().getSimpleName() : c.getMessage();
                    status.setText(msg);
                    appendLog(authLog, "ERROR: " + msg);
                }
            }
        }.execute();
    }

    private void refreshRunning() {
        authStatus.setText(service.isAuthRunning() ? "Auth: running" : "Auth: stopped");
        worldStatus.setText(service.isWorldRunning() ? "World: running" : "World: stopped");
    }

    private void applyLights(StatusSnapshot snap) {
        paint(mysqlLight, "MySQL", snap.mysql());
        paint(authLight, "Auth", snap.auth());
        paint(worldLight, "World", snap.world());
        refreshRunning();
    }

    private boolean confirmMysqlForStart() {
        StatusSnapshot snap = poller.last();
        StatusView mysql = snap == null
                ? new StatusView(Light.DOWN, "MySQL status unknown")
                : snap.mysql();
        Optional<String> warn = ServiceStatus.mysqlStartWarningOf(mysql);
        if (warn.isEmpty()) {
            return true;
        }
        int r = JOptionPane.showConfirmDialog(
                this,
                warn.get(),
                "TBC Launcher",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);
        return r == JOptionPane.OK_OPTION;
    }

    private static JLabel lightLabel(String name) {
        JLabel label = new JLabel("● " + name);
        label.setForeground(Color.RED.darker());
        label.setToolTipText(name + " down");
        return label;
    }

    private static void paint(JLabel label, String name, StatusView view) {
        label.setText("● " + name);
        label.setToolTipText(view.tooltip());
        label.setForeground(switch (view.light()) {
            case ONLINE -> new Color(0x1B8A1B);
            case STARTING -> new Color(0xC9A000);
            case DOWN -> Color.RED.darker();
        });
    }

    private void setBusy(boolean busy) {
        startBtn.setEnabled(!busy);
        stopBtn.setEnabled(!busy);
        restartBtn.setEnabled(!busy);
        freshBuildBtn.setEnabled(!busy);
        adminBtn.setEnabled(!busy);
        editorBtn.setEnabled(!busy);
        questEditorBtn.setEnabled(!busy);
        clientBtn.setEnabled(!busy);
        clientPathBtn.setEnabled(!busy);
    }
}
