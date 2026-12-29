package org.tbc.launcher;

import org.tbc.common.Conf;

import javax.swing.BorderFactory;
import javax.swing.JFormattedTextField;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import javax.swing.text.DefaultFormatter;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;

/** How fast a character walks, and runs out of combat, on the Settings tab. docs/features/calm-pace.md */
final class SpeedPanel extends JPanel {
    static final String WALK = "CalmPace.WalkSpeed";
    static final String RUN = "CalmPace.Speed";
    /** The limits of the server, which keeps to them for a conf file that was changed by hand. */
    private static final double SLOWEST_WALK = 1;
    private static final double SLOWEST_RUN = 4.5;
    private static final double FASTEST_RUN = 7;
    private static final double STEP = 0.25;

    private final Path home;
    private final Consumer<String> status;
    private final JSpinner walk;
    private final JSpinner run;

    SpeedPanel(Path home, Consumer<String> status) {
        super(new FlowLayout(FlowLayout.LEFT, 8, 0));
        this.home = home;
        this.status = status;
        setBorder(BorderFactory.createTitledBorder("Speed in yards per second (next world start)"));
        walk = field(WALK, 2.5, SLOWEST_WALK, SLOWEST_RUN);
        run = field(RUN, 4.75, SLOWEST_RUN, FASTEST_RUN);
        add(new JLabel("Walking (1 to 4.5)"));
        add(walk);
        add(new JLabel("Running out of combat (4.5 to 7)"));
        add(run);
        add(new JLabel("In combat you run at 7."));
    }

    private JSpinner field(String key, double otherwise, double least, double most) {
        JSpinner field = new JSpinner(new SpinnerNumberModel(read(key, otherwise, least, most), least, most, STEP));
        JSpinner.NumberEditor editor = new JSpinner.NumberEditor(field, "0.00");
        editor.getFormat().setDecimalFormatSymbols(java.text.DecimalFormatSymbols.getInstance(Locale.ROOT));
        field.setEditor(editor);
        JFormattedTextField text = editor.getTextField();
        text.setColumns(4);
        text.setValue(field.getValue());
        // A typed number counts at once, also when the window closes right after it.
        ((DefaultFormatter) text.getFormatter()).setCommitsOnValidEdit(true);
        field.addChangeListener(e -> save(key, ((Number) field.getValue()).doubleValue()));
        return field;
    }

    private double read(String key, double otherwise, double least, double most) {
        try {
            double value = Double.parseDouble(Conf.load(WorldSwitch.file(home), null).get(key, "" + otherwise).trim());
            return Double.isNaN(value) ? otherwise : Math.clamp(value, least, most);
        } catch (IOException | NumberFormatException e) {
            return otherwise;
        }
    }

    private void save(String key, double value) {
        try {
            WorldSwitch.put(home, key, String.valueOf(value));
        } catch (IOException e) {
            status.accept("Could not save the " + key + " setting.");
        }
    }

    /** The running speed has no use while the character runs as in 2.4.3. */
    void calm(boolean on) {
        run.setEnabled(on);
    }

    JSpinner walkField() {
        return walk;
    }

    JSpinner runField() {
        return run;
    }

    /** Keeps its own height in the box layout of the Settings tab. */
    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }
}
