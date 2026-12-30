package org.tbc.editor.quest;

import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * The fields of the quest that is open: title, text, who gives it, who takes it in, and which quest comes before it.
 *
 * <p>Changes when: another field of a quest can be filled in.
 * <p>Works with: {@link QuestDocument} (what the fields stand for).
 */
final class QuestForm {
    private final JTextField title = new JTextField(20);
    private final JTextArea details = new JTextArea(4, 20);
    private final JTextField giver = new JTextField(8);
    private final JTextField turnIn = new JTextField(8);
    private final JTextField prevQuest = new JTextField(8);
    private final JLabel idCaption = new JLabel(" ");

    JPanel questPanel(JButton copyDraft) {
        JPanel thisQuest = new JPanel(new GridLayout(0, 2, 4, 4));
        thisQuest.add(new JLabel("Title"));
        thisQuest.add(title);
        thisQuest.add(new JLabel("Id"));
        thisQuest.add(idCaption);
        thisQuest.add(new JLabel("Previous quest"));
        thisQuest.add(prevQuest);
        thisQuest.add(new JLabel("Details"));
        thisQuest.add(new JScrollPane(details));
        thisQuest.add(new JLabel(" "));
        thisQuest.add(copyDraft);
        return thisQuest;
    }

    JPanel whoPanel() {
        JPanel who = new JPanel(new GridLayout(0, 2, 4, 4));
        who.add(new JLabel("Giver"));
        who.add(giver);
        who.add(new JLabel("Turn-in"));
        who.add(turnIn);
        return who;
    }

    void show(QuestDocument doc, String id) {
        idCaption.setText(id);
        title.setText(doc.title());
        details.setText(doc.details());
        giver.setText(Integer.toString(doc.giverNpc()));
        turnIn.setText(Integer.toString(doc.turnInNpc()));
        prevQuest.setText(Integer.toString(doc.prevQuestId()));
    }

    void writeTo(QuestDocument doc) {
        doc.setTitle(title.getText());
        doc.setDetails(details.getText());
        doc.setObjectives(details.getText());
        doc.setGiverNpc(parseInt(giver.getText()));
        doc.setTurnInNpc(parseInt(turnIn.getText()));
        doc.setPrevQuestId(parseInt(prevQuest.getText()));
    }

    void giver(int entry) {
        giver.setText(Integer.toString(entry));
    }

    void turnIn(int entry) {
        turnIn.setText(Integer.toString(entry));
    }

    void focus() {
        title.requestFocusInWindow();
    }

    static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }
}
