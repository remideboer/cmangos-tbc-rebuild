package org.tbc.editor.quest;

import org.tbc.world.map.WorldMapArea;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;

/**
 * Finds a creature by name, type, level, faction and zone, to give it a part in a quest.
 *
 * <p>Changes when: there is another way to look for a creature. What happens with the one that is found is up to
 * {@link QuestDomain}.
 */
final class CreatureSearch {
    private final QuestService service;
    private final Consumer<String> status;
    private final Supplier<WorldMapArea> shownArea;
    private final DefaultListModel<QuestService.CreatureHit> searchModel = new DefaultListModel<>();
    private final JList<QuestService.CreatureHit> searchList = new JList<>(searchModel);
    private final JTextField creatureQuery = new JTextField(12);
    private final JTextField minLevel = new JTextField(4);
    private final JTextField maxLevel = new JTextField(4);
    private final JTextField factionFilter = new JTextField(6);
    private final JComboBox<CreatureTypeChoice> creatureType = new JComboBox<>(CreatureTypeChoice.values());
    private final JCheckBox zoneOnly = new JCheckBox("This zone only", true);

    CreatureSearch(QuestService service, Consumer<String> status, Supplier<WorldMapArea> shownArea) {
        this.service = service;
        this.status = status;
        this.shownArea = shownArea;
        searchList.setVisibleRowCount(6);
        searchList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public java.awt.Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                                   boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof QuestService.CreatureHit hit) {
                    setText(hit.label());
                }
                return this;
            }
        });
    }

    /** The filters and the list of what they found. */
    JPanel panel() {
        JPanel find = new JPanel(new BorderLayout());
        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT));
        filters.add(creatureQuery);
        filters.add(creatureType);
        filters.add(new JLabel("Lv"));
        filters.add(minLevel);
        filters.add(new JLabel("–"));
        filters.add(maxLevel);
        filters.add(new JLabel("Faction"));
        filters.add(factionFilter);
        filters.add(zoneOnly);
        JButton searchBtn = new JButton("Search");
        searchBtn.addActionListener(e -> runCreatureSearch());
        filters.add(searchBtn);
        find.add(filters, BorderLayout.NORTH);
        find.add(new JScrollPane(searchList), BorderLayout.CENTER);
        return find;
    }

    /** The creature that is selected in the list, or null. */
    QuestService.CreatureHit selected() {
        return searchList.getSelectedValue();
    }

    private void runCreatureSearch() {
        WorldMapArea zone = zoneOnly.isSelected() ? shownArea.get() : null;
        Integer min = blankToNull(minLevel.getText());
        Integer max = blankToNull(maxLevel.getText());
        Integer faction = blankToNull(factionFilter.getText());
        CreatureTypeChoice type = (CreatureTypeChoice) creatureType.getSelectedItem();
        int typeId = type == null ? -1 : type.type;
        List<QuestService.CreatureHit> hits = service.searchCreatures(new QuestService.CreatureQuery(
                creatureQuery.getText(), typeId, min, max, faction, zone));
        searchModel.clear();
        for (QuestService.CreatureHit hit : hits) {
            searchModel.addElement(hit);
        }
        status.accept(hits.size() + " creatures");
    }

    private static Integer blankToNull(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            return Integer.valueOf(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
