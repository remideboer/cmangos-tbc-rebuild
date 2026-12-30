package org.tbc.editor.quest;

import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.map.WorldMapArea;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ItemEvent;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * The form for one NPC on the map: its name, race, type, gear and faction, and the list of changes that still have to be
 * saved. Dragging an NPC on the map ends up here too.
 *
 * <p>Changes when: something else about an NPC can be edited, or saving it works in another way for the user.
 * <p>Works with: {@link NpcEditSession} (the unsaved changes), {@link QuestMapCanvas} (which NPC is selected),
 * {@link QuestService} (writes them to the database), {@link NpcGear} and {@link NpcFactions} (what there is to choose).
 */
final class NpcForm {
    private final QuestService service;
    private final Consumer<String> status;
    private final QuestMapCanvas canvas;
    private final Supplier<WorldMapArea> shownArea;
    private final NpcEditSession npcEdits = new NpcEditSession();
    private final JTextField npcName = new JTextField(16);
    private final JComboBox<NpcRaces.Race> npcRace = new JComboBox<>();
    private final JComboBox<CreatureTypeChoice> npcType = new JComboBox<>();
    private final JComboBox<Object> npcGear = new JComboBox<>();
    private final JComboBox<Object> npcFaction = new JComboBox<>();
    private final NpcFactions factionCatalog = NpcFactions.load(null);
    private final JPopupMenu npcPopup = new JPopupMenu();
    private final JButton saveNpc = new JButton("Save map changes");
    private final JButton clearNpc = new JButton("Clear map changes");
    private final DefaultListModel<NpcEditSession.Change> npcChangeModel = new DefaultListModel<>();
    private final JList<NpcEditSession.Change> npcChangeList = new JList<>(npcChangeModel);
    private final List<NpcRaces.Race> races = NpcRaces.load(null);
    private boolean fillingNpc;
    private boolean fillingChanges;

    NpcForm(QuestService service, Consumer<String> status, QuestMapCanvas canvas, Supplier<WorldMapArea> shownArea) {
        this.service = service;
        this.status = status;
        this.canvas = canvas;
        this.shownArea = shownArea;
        canvas.setSelectionListener(this::showNpc);
        canvas.setSpawnMoved(this::noteSpawnMove);
        service.setFactionNames(factionCatalog);
        for (NpcGear.Gear gear : NpcGear.choices(service.creatures())) {
            npcGear.addItem(gear);
        }
        for (NpcFactions.Choice choice : factionCatalog.choices()) {
            npcFaction.addItem(choice);
        }
        for (CreatureTypeChoice choice : CreatureTypeChoice.values()) {
            if (choice != CreatureTypeChoice.ANY) {
                npcType.addItem(choice);
            }
        }
        npcRace.setLightWeightPopupEnabled(false);
        npcType.setLightWeightPopupEnabled(false);
        npcGear.setLightWeightPopupEnabled(false);
        npcFaction.setLightWeightPopupEnabled(false);
        npcPopup.setLightWeightPopupEnabled(false);
        npcPopup.add(selectedNpcPanel());
        canvas.setNpcEditMenu(npcPopup);
        canvas.setHideNpcMenu(() -> npcPopup.setVisible(false));
        npcChangeList.setName("npcChanges");
        npcChangeList.setVisibleRowCount(5);
        npcChangeList.addListSelectionListener(e -> {
            if (e.getValueIsAdjusting() || fillingChanges) {
                return;
            }
            NpcEditSession.Change change = npcChangeList.getSelectedValue();
            if (change == null) {
                return;
            }
            if (change.kind() == NpcEditSession.Change.Kind.MOVED) {
                canvas.selectGuid(change.guid());
            } else {
                canvas.selectEntry(change.entry());
            }
        });
        saveNpc.setEnabled(false);
        clearNpc.setEnabled(false);
        saveNpc.addActionListener(e -> saveMapChanges());
        clearNpc.addActionListener(e -> clearNpcEdits());
    }

    /** The form itself, which opens at the NPC that is clicked. */
    JPopupMenu menu() {
        return npcPopup;
    }

    /** The changes that are not saved yet, with the buttons to save or drop them. */
    JPanel changesPanel() {
        JPanel changes = new JPanel(new BorderLayout(0, 4));
        changes.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        changes.add(new JLabel("Unsaved NPC changes"), BorderLayout.NORTH);
        changes.add(new JScrollPane(npcChangeList), BorderLayout.CENTER);
        JPanel changeButtons = new JPanel(new FlowLayout(FlowLayout.LEFT));
        changeButtons.add(saveNpc);
        changeButtons.add(clearNpc);
        changes.add(changeButtons, BorderLayout.SOUTH);
        return changes;
    }

    /** The spawns with the changes that are not saved yet. */
    List<MapSpawnLayer.Pin> withChanges(List<MapSpawnLayer.Pin> spawns) {
        return npcEdits.overlay(spawns);
    }

    private JPanel selectedNpcPanel() {
        JPanel form = new JPanel(new GridLayout(0, 2, 4, 4));
        form.add(new JLabel("Name"));
        form.add(npcName);
        form.add(new JLabel("Race"));
        form.add(npcRace);
        form.add(new JLabel("Creature type"));
        form.add(npcType);
        form.add(new JLabel("Gear"));
        form.add(npcGear);
        form.add(new JLabel("Faction"));
        form.add(npcFaction);
        npcGear.setEditable(true);
        npcFaction.setEditable(true);
        npcName.setEnabled(false);
        npcRace.setEnabled(false);
        npcType.setEnabled(false);
        npcGear.setEnabled(false);
        npcFaction.setEnabled(false);
        npcName.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                npcNameChanged();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                npcNameChanged();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                npcNameChanged();
            }
        });
        npcRace.addItemListener(e -> {
            if (fillingNpc || e.getStateChange() != ItemEvent.SELECTED) {
                return;
            }
            MapSpawnLayer.Pin pin = canvas.selectedSpawn();
            NpcRaces.Race race = (NpcRaces.Race) npcRace.getSelectedItem();
            if (pin == null || race == null) {
                return;
            }
            npcEdits.setDisplay(pin.entry(), race.displayId());
            refreshNpcButtons();
        });
        npcType.addItemListener(e -> {
            if (fillingNpc || e.getStateChange() != ItemEvent.SELECTED) {
                return;
            }
            MapSpawnLayer.Pin pin = canvas.selectedSpawn();
            CreatureTypeChoice type = (CreatureTypeChoice) npcType.getSelectedItem();
            if (pin == null || type == null || type.type < 0) {
                return;
            }
            npcEdits.setCreatureType(pin.entry(), type.type);
            refreshNpcButtons();
        });
        npcFaction.addItemListener(e -> {
            if (fillingNpc || e.getStateChange() != ItemEvent.SELECTED) {
                return;
            }
            applyFactionFromCombo();
        });
        npcFaction.getEditor().addActionListener(e -> {
            if (!fillingNpc) {
                applyFactionFromCombo();
            }
        });
        npcGear.addItemListener(e -> {
            if (fillingNpc || e.getStateChange() != ItemEvent.SELECTED) {
                return;
            }
            applyGearFromCombo();
        });
        npcGear.getEditor().addActionListener(e -> {
            if (!fillingNpc) {
                applyGearFromCombo();
            }
        });
        JPanel wrap = new JPanel(new BorderLayout(0, 4));
        wrap.add(new JLabel("<html>Name, race, type, gear, and faction change every NPC of this entry. "
                + "The dragged position changes this spawn only. Save writes the database.</html>"),
                BorderLayout.NORTH);
        wrap.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "deselectNpc");
        wrap.getActionMap().put("deselectNpc", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                npcPopup.setVisible(false);
                canvas.clearSelection();
            }
        });
        wrap.add(form, BorderLayout.CENTER);
        return wrap;
    }

    private void npcNameChanged() {
        if (fillingNpc) {
            return;
        }
        MapSpawnLayer.Pin pin = canvas.selectedSpawn();
        if (pin == null || pin.kind() != MapSpawnLayer.Kind.CREATURE) {
            return;
        }
        npcEdits.rename(pin.entry(), npcName.getText());
        canvas.renameEntry(pin.entry(), npcName.getText());
        refreshNpcButtons();
    }

    private void showNpc(MapSpawnLayer.Pin pin) {
        if (pin == null || pin.kind() != MapSpawnLayer.Kind.CREATURE) {
            npcName.setEnabled(false);
            npcRace.setEnabled(false);
            npcType.setEnabled(false);
            npcGear.setEnabled(false);
            npcFaction.setEnabled(false);
            refreshNpcButtons();
            return;
        }
        org.tbc.world.content.ObjectMgr mgr = service.creatures();
        org.tbc.world.content.CreatureTemplate template = mgr.creatures.get(pin.entry());
        int display = template == null ? 0 : template.display();
        int equipment = mgr.equipmentByEntry.getOrDefault(pin.entry(), 0);
        int type = template == null ? 0 : template.type();
        int faction = template == null ? 0 : template.faction();
        npcEdits.remember(pin, display, equipment, type, faction);
        NpcEditSession.Look look = npcEdits.look(pin.entry());
        fillingNpc = true;
        try {
            npcName.setText(look == null ? pin.name() : look.name());
            fillRace(look == null ? display : look.displayId());
            selectType(look == null ? type : look.creatureType());
            selectGear(look == null ? equipment : look.equipmentId());
            selectFaction(look == null ? faction : look.faction());
            npcName.setEnabled(true);
            npcRace.setEnabled(true);
            npcType.setEnabled(true);
            npcGear.setEnabled(true);
            npcFaction.setEnabled(true);
        } finally {
            fillingNpc = false;
        }
        refreshNpcButtons();
    }

    void noteSpawnMove(QuestMapCanvas.SpawnMove move) {
        if (move == null || move.pin() == null) {
            return;
        }
        MapSpawnLayer.Pin pin = move.pin();
        MapSpawnLayer.Pin baseline = pin;
        for (MapSpawnLayer.Pin spawn : canvas.spawns()) {
            if (spawn.kind() == MapSpawnLayer.Kind.CREATURE && spawn.guid() == pin.guid()) {
                baseline = spawn;
                break;
            }
        }
        org.tbc.world.content.ObjectMgr mgr = service.creatures();
        org.tbc.world.content.CreatureTemplate template = mgr.creatures.get(pin.entry());
        npcEdits.remember(baseline, template == null ? 0 : template.display(),
                mgr.equipmentByEntry.getOrDefault(pin.entry(), 0),
                template == null ? 0 : template.type(),
                template == null ? 0 : template.faction());
        npcEdits.move(pin.guid(), pin.x(), pin.y(), pin.z());
        npcEdits.face(pin.guid(), pin.o());
        if (!move.heightFound()) {
            status.accept("No terrain height; kept the previous height.");
        }
        refreshNpcButtons();
    }

    private void fillRace(int displayId) {
        npcRace.removeAllItems();
        boolean found = false;
        for (NpcRaces.Race race : races) {
            npcRace.addItem(race);
            if (race.displayId() == displayId) {
                found = true;
            }
        }
        if (!found) {
            npcRace.insertItemAt(new NpcRaces.Race("Current model (" + displayId + ")", displayId), 0);
        }
        for (int i = 0; i < npcRace.getItemCount(); i++) {
            if (npcRace.getItemAt(i).displayId() == displayId) {
                npcRace.setSelectedIndex(i);
                return;
            }
        }
    }

    private void selectType(int type) {
        for (int i = 0; i < npcType.getItemCount(); i++) {
            CreatureTypeChoice choice = npcType.getItemAt(i);
            if (choice != null && choice.type == type) {
                npcType.setSelectedIndex(i);
                return;
            }
        }
    }

    private void selectFaction(int id) {
        for (int i = 0; i < npcFaction.getItemCount(); i++) {
            if (npcFaction.getItemAt(i) instanceof NpcFactions.Choice choice && choice.templateId() == id) {
                npcFaction.setSelectedIndex(i);
                return;
            }
        }
        String name = factionCatalog.name(id);
        npcFaction.setSelectedItem(new NpcFactions.Choice(id, name.isBlank() ? "" : name));
    }

    private void applyFactionFromCombo() {
        MapSpawnLayer.Pin pin = canvas.selectedSpawn();
        if (pin == null || pin.kind() != MapSpawnLayer.Kind.CREATURE) {
            return;
        }
        int id = factionId(npcFaction.getEditor().getItem());
        if (id < 0) {
            id = factionId(npcFaction.getSelectedItem());
        }
        if (id < 0) {
            return;
        }
        npcEdits.setFaction(pin.entry(), id);
        refreshNpcButtons();
    }

    private static int factionId(Object selected) {
        if (selected instanceof NpcFactions.Choice choice) {
            return choice.templateId();
        }
        if (selected == null) {
            return -1;
        }
        String text = selected.toString().trim();
        int end = 0;
        while (end < text.length() && Character.isDigit(text.charAt(end))) {
            end++;
        }
        if (end == 0) {
            return -1;
        }
        try {
            return Integer.parseInt(text.substring(0, end));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void selectGear(int id) {
        for (int i = 0; i < npcGear.getItemCount(); i++) {
            if (npcGear.getItemAt(i) instanceof NpcGear.Gear gear && gear.id() == id) {
                npcGear.setSelectedIndex(i);
                return;
            }
        }
        npcGear.setSelectedItem(new NpcGear.Gear(id, id == 0 ? "None" : Integer.toString(id)));
    }

    private void applyGearFromCombo() {
        MapSpawnLayer.Pin pin = canvas.selectedSpawn();
        if (pin == null || pin.kind() != MapSpawnLayer.Kind.CREATURE) {
            return;
        }
        int id = gearId(npcGear.getEditor().getItem());
        if (id < 0) {
            id = gearId(npcGear.getSelectedItem());
        }
        if (id < 0) {
            return;
        }
        npcEdits.setEquipment(pin.entry(), id);
        refreshNpcButtons();
    }

    private static int gearId(Object selected) {
        if (selected instanceof NpcGear.Gear gear) {
            return gear.id();
        }
        if (selected == null) {
            return -1;
        }
        String text = selected.toString().trim();
        if (text.isEmpty() || text.equalsIgnoreCase("none")) {
            return 0;
        }
        int colon = text.indexOf(':');
        String head = colon > 0 ? text.substring(0, colon).trim() : text;
        try {
            return Integer.parseInt(head);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void refreshNpcButtons() {
        boolean dirty = npcEdits.dirty();
        saveNpc.setEnabled(dirty);
        clearNpc.setEnabled(dirty);
        fillingChanges = true;
        try {
            npcChangeModel.clear();
            for (NpcEditSession.Change change : npcEdits.changes(guid -> service.creatures().dbCreature(guid))) {
                npcChangeModel.addElement(change);
            }
        } finally {
            fillingChanges = false;
        }
    }

    void saveMapChanges() {
        MapSpawnLayer.Pin pin = canvas.selectedSpawn();
        if (pin != null) {
            npcEdits.rename(pin.entry(), npcName.getText());
            applyGearFromCombo();
            applyFactionFromCombo();
        }
        if (!npcEdits.dirty()) {
            status.accept("Nothing to save.");
            return;
        }
        try {
            NpcEditStore.Result written = service.saveNpcEdits(npcEdits);
            WorldMapArea area = shownArea.get();
            if (area != null) {
                canvas.setSpawns(MapSpawnLayer.inArea(service.creatures(), area));
            }
            showNpc(canvas.selectedSpawn());
            status.accept("Wrote " + written.spawns() + " spawn(s) (" + written.updated() + " updated, "
                    + written.inserted() + " inserted) and " + written.templates()
                    + " template(s) to the world database. Restart the world server.");
        } catch (RuntimeException ex) {
            status.accept(QuestDomain.message(ex));
        }
    }

    private void clearNpcEdits() {
        npcEdits.revert();
        canvas.setSpawns(npcEdits.overlay(canvas.spawns()));
        showNpc(canvas.selectedSpawn());
        status.accept("Cleared unsaved NPC edits.");
    }
}
