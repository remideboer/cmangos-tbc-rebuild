package org.tbc.launcher;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.util.Optional;
import java.util.function.Consumer;

/** Host and port of the client's {@code realmlist.wtf} on the Settings tab. */
final class RealmlistPanel extends JPanel {
    private final ClientLauncher client;
    private final Consumer<String> status;
    private final JTextField host = new JTextField(24);
    private final JTextField port = new JTextField(6);
    private final JButton save = new JButton("Save");
    private final JLabel hint = new JLabel(" ");

    RealmlistPanel(ClientLauncher client, Consumer<String> status) {
        super(new BorderLayout());
        this.client = client;
        this.status = status;
        setBorder(BorderFactory.createTitledBorder("Client realmlist"));
        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        fields.add(new JLabel("Host"));
        fields.add(host);
        fields.add(new JLabel("Port"));
        fields.add(port);
        fields.add(save);
        hint.setBorder(BorderFactory.createEmptyBorder(0, 8, 4, 8));
        add(fields, BorderLayout.CENTER);
        add(hint, BorderLayout.SOUTH);
        save.addActionListener(e -> save());
        host.addActionListener(e -> save());
        port.addActionListener(e -> save());
        reload();
    }

    /** Shows the file of the current client, or locks the fields while no client is chosen. */
    void reload() {
        Optional<RealmlistFile> file = file();
        Optional<Realmlist> current = Optional.empty();
        String text = "Choose the client first: Client path… on the Play tab.";
        if (file.isPresent()) {
            text = file.get().path() + " (next client start)";
            try {
                current = file.get().read();
            } catch (IOException e) {
                text = "Could not read " + file.get().path();
            }
        }
        hint.setText(text);
        host.setText(current.map(Realmlist::host).orElse(""));
        port.setText(current.map(r -> String.valueOf(r.port())).orElse(""));
        host.setEnabled(file.isPresent());
        port.setEnabled(file.isPresent());
        save.setEnabled(file.isPresent());
    }

    private void save() {
        RealmlistFile file = file().orElseThrow();
        try {
            Realmlist next = Realmlist.parse(host.getText(), port.getText());
            file.write(next);
            reload();
            status.accept("Realmlist saved: " + next.value() + ". The client reads it at its next start.");
        } catch (IllegalArgumentException e) {
            status.accept(e.getMessage());
        } catch (IOException e) {
            status.accept("Could not save " + file.path() + ". Is it read-only?");
        }
    }

    private Optional<RealmlistFile> file() {
        return client.clientPath().map(RealmlistFile::besideClient);
    }

    JTextField hostField() {
        return host;
    }

    JTextField portField() {
        return port;
    }

    /** Keeps its own height in the box layout of the Settings tab. */
    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }
}
