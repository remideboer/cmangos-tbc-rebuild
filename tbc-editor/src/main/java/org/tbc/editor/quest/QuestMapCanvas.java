package org.tbc.editor.quest;

import org.tbc.world.map.FloorCandidates;
import org.tbc.world.map.RegionMinimap;
import org.tbc.world.map.WorldMapArea;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Draws the map of a zone with the marks of a quest and the NPCs on it, and passes on the mouse.
 *
 * <p>Changes when: the map looks different, or reacts to the mouse in another way.
 * <p>Works with: {@link QuestMapModel} (the marks, and what the mouse does), {@link MapSpawnLayer} (who stands there),
 * {@link RegionMinimap} (the ground), {@link NpcGround} (the height at a place), {@link QuestDomain} (the screen
 * around it).
 */
public final class QuestMapCanvas extends JPanel {
    private QuestMapModel model = new QuestMapModel();
    private Path overlayPath;
    private BufferedImage regionImage;
    private String hoverText = "";
    private Consumer<String> hoverListener = s -> {};
    private boolean panning;
    private int lastX;
    private int lastY;
    private float popupImgX;
    private float popupImgY;
    private JPopupMenu contextMenu = new JPopupMenu();
    private final List<MapSpawnLayer.Pin> spawns = new ArrayList<>();
    private boolean showSpawns = true;
    private MapSpawnLayer.Pin selectedSpawn;
    private boolean draggingSpawn;
    private boolean spawnDragged;
    private Consumer<MapSpawnLayer.Pin> selectionListener = pin -> {};
    private Consumer<SpawnMove> spawnMoved = move -> {};
    private NpcGround.Query ground = (map, x, y) -> FloorCandidates.unresolved();
    private JPopupMenu npcEditMenu;
    private Runnable hideNpcMenu = () -> {};
    private Map<Integer, EnumSet<QuestRoles.Role>> creatureMarks = Map.of();
    private Map<Integer, EnumSet<QuestRoles.Role>> objectMarks = Map.of();

    /** A creature pin after a drag, and whether an ADT floor supplied the height. */
    public record SpawnMove(MapSpawnLayer.Pin pin, boolean heightFound) {}

    public QuestMapCanvas() {
        setPreferredSize(new Dimension(640, 480));
        setBackground(new Color(32, 40, 32));
        setFocusable(true);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON2) {
                    panning = true;
                    lastX = e.getX();
                    lastY = e.getY();
                    setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
                    return;
                }
                if (e.getButton() == MouseEvent.BUTTON3 || e.isPopupTrigger()) {
                    showPopup(e);
                    return;
                }
                if (e.getButton() == MouseEvent.BUTTON1) {
                    requestFocusInWindow();
                    MapSpawnLayer.Pin pin = pinAt(e.getX(), e.getY());
                    if (pin != null && pin.kind() == MapSpawnLayer.Kind.CREATURE) {
                        selectedSpawn = pin;
                        selectionListener.accept(pin);
                        draggingSpawn = true;
                        spawnDragged = false;
                        repaint();
                        return;
                    }
                    if (pin != null) {
                        repaint();
                        return;
                    }
                    float[] img = viewToImage(e.getX(), e.getY());
                    model.clickPixel(img[0], img[1]);
                    repaint();
                }
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON1 && draggingSpawn) {
                    boolean moved = spawnDragged;
                    draggingSpawn = false;
                    spawnDragged = false;
                    if (moved) {
                        finishSpawnDrag();
                    }
                }
                if (e.getButton() == MouseEvent.BUTTON2) {
                    panning = false;
                    setCursor(Cursor.getDefaultCursor());
                }
                if (e.isPopupTrigger() && e.getButton() == MouseEvent.BUTTON3) {
                    showPopup(e);
                }
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (draggingSpawn && (e.getModifiersEx() & MouseEvent.BUTTON1_DOWN_MASK) != 0) {
                    float[] img = viewToImage(e.getX(), e.getY());
                    float[] world = model.viewToWorld(img[0], img[1]);
                    MapSpawnLayer.Pin pin = selectedSpawn;
                    if (pin != null) {
                        putPin(pin.moved(world[0], world[1], pin.z()));
                        spawnDragged = true;
                        repaint();
                    }
                    return;
                }
                if (!panning && (e.getModifiersEx() & MouseEvent.BUTTON2_DOWN_MASK) == 0) {
                    return;
                }
                panning = true;
                int dx = e.getX() - lastX;
                int dy = e.getY() - lastY;
                lastX = e.getX();
                lastY = e.getY();
                model.pan(dx, dy);
                repaint();
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                MapSpawnLayer.Pin pin = pinAt(e.getX(), e.getY());
                if (pin == null) {
                    float[] img = viewToImage(e.getX(), e.getY());
                    float[] world = model.viewToWorld(img[0], img[1]);
                    hoverText = String.format("X %.2f  Y %.2f", world[0], world[1]);
                    setToolTipText(null);
                } else {
                    hoverText = pin.name() + "\n" + pin.typeName() + "\n" + pin.entry();
                    setToolTipText("<html>" + escape(pin.name()) + "<br>" + escape(pin.typeName())
                            + "<br>" + pin.entry() + "</html>");
                }
                hoverListener.accept(hoverText);
                repaint();
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                double next = model.zoom() * (e.getWheelRotation() < 0 ? 1.1 : 0.9);
                model.setZoom(Math.max(0.1, Math.min(8, next)));
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clearSpawn");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "rotateRight");
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "rotateLeft");
        getActionMap().put("clearSpawn", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                clearSelection();
            }
        });
        getActionMap().put("rotateRight", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                rotateSelected(true);
            }
        });
        getActionMap().put("rotateLeft", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                rotateSelected(false);
            }
        });
    }

    public JPopupMenu contextMenu() {
        return contextMenu;
    }

    public void setNpcEditMenu(JPopupMenu npcEditMenu) {
        this.npcEditMenu = npcEditMenu;
    }

    public void setHideNpcMenu(Runnable hideNpcMenu) {
        this.hideNpcMenu = hideNpcMenu == null ? () -> {} : hideNpcMenu;
    }

    private void showPopup(MouseEvent e) {
        float[] img = viewToImage(e.getX(), e.getY());
        popupImgX = img[0];
        popupImgY = img[1];
        MapSpawnLayer.Pin pin = pinAt(e.getX(), e.getY());
        if (pin != null && pin.kind() == MapSpawnLayer.Kind.CREATURE && npcEditMenu != null) {
            selectedSpawn = pin;
            selectionListener.accept(pin);
            if (isShowing()) {
                npcEditMenu.show(QuestMapCanvas.this, e.getX(), e.getY());
            }
            repaint();
            return;
        }
        contextMenu = buildContextMenu();
        if (isShowing()) {
            contextMenu.show(QuestMapCanvas.this, e.getX(), e.getY());
        }
    }

    /** Menu a right-click at this view point would open. */
    public JPopupMenu menuFor(int viewX, int viewY) {
        MapSpawnLayer.Pin pin = pinAt(viewX, viewY);
        if (pin != null && pin.kind() == MapSpawnLayer.Kind.CREATURE && npcEditMenu != null) {
            return npcEditMenu;
        }
        contextMenu = buildContextMenu();
        return contextMenu;
    }

    public void clearSelection() {
        if (selectedSpawn == null) {
            hideNpcMenu.run();
            return;
        }
        selectedSpawn = null;
        draggingSpawn = false;
        spawnDragged = false;
        selectionListener.accept(null);
        hideNpcMenu.run();
        repaint();
    }

    public void setQuestHighlights(QuestRoles.Marks marks) {
        if (marks == null) {
            creatureMarks = Map.of();
            objectMarks = Map.of();
        } else {
            creatureMarks = marks.creatures();
            objectMarks = marks.objects();
        }
        repaint();
    }

    public QuestRoles.Marks questHighlights() {
        return new QuestRoles.Marks(creatureMarks, objectMarks);
    }

    public void setHoverListener(Consumer<String> hoverListener) {
        this.hoverListener = hoverListener == null ? s -> {} : hoverListener;
    }

    public void setModel(QuestMapModel model) {
        this.model = model == null ? new QuestMapModel() : model;
        repaint();
    }

    public QuestMapModel model() {
        return model;
    }

    public void loadRegion(WorldMapArea area, RegionMinimap.Raster raster) {
        if (raster == null || raster.empty()) {
            regionImage = null;
            model.setRegion(area, 1, 1);
            repaint();
            return;
        }
        BufferedImage img = new BufferedImage(raster.width(), raster.height(), BufferedImage.TYPE_INT_ARGB);
        img.setRGB(0, 0, raster.width(), raster.height(), raster.argb(), 0, raster.width());
        regionImage = img;
        model.setRegion(area, raster.width(), raster.height());
        repaint();
    }

    public void setSpawns(List<MapSpawnLayer.Pin> next) {
        MapSpawnLayer.Pin previous = selectedSpawn;
        int guid = previous == null ? 0 : previous.guid();
        MapSpawnLayer.Kind kind = previous == null ? null : previous.kind();
        spawns.clear();
        if (next != null) {
            spawns.addAll(next);
        }
        selectedSpawn = null;
        if (guid != 0 && kind != null) {
            for (MapSpawnLayer.Pin pin : spawns) {
                if (pin.kind() == kind && pin.guid() == guid) {
                    selectedSpawn = pin;
                    break;
                }
            }
        }
        if (previous != selectedSpawn) {
            selectionListener.accept(selectedSpawn);
        }
        repaint();
    }

    public List<MapSpawnLayer.Pin> spawns() {
        return List.copyOf(spawns);
    }

    public void setSelectionListener(Consumer<MapSpawnLayer.Pin> selectionListener) {
        this.selectionListener = selectionListener == null ? pin -> {} : selectionListener;
    }

    public void setSpawnMoved(Consumer<SpawnMove> spawnMoved) {
        this.spawnMoved = spawnMoved == null ? move -> {} : spawnMoved;
    }

    public void setGround(NpcGround.Query ground) {
        this.ground = ground == null ? (map, x, y) -> FloorCandidates.unresolved() : ground;
    }

    /** Rename every creature pin of this entry so the map matches the shared template name. */
    public void renameEntry(int entry, String name) {
        for (int i = 0; i < spawns.size(); i++) {
            MapSpawnLayer.Pin pin = spawns.get(i);
            if (pin.kind() != MapSpawnLayer.Kind.CREATURE || pin.entry() != entry) {
                continue;
            }
            MapSpawnLayer.Pin next = pin.named(name);
            spawns.set(i, next);
            if (selectedSpawn != null && selectedSpawn.guid() == pin.guid()) {
                selectedSpawn = next;
            }
        }
        repaint();
    }

    public void setShowSpawns(boolean showSpawns) {
        this.showSpawns = showSpawns;
        repaint();
    }

    public void setOverlayPath(Path overlayPath) {
        this.overlayPath = overlayPath;
        repaint();
    }

    public boolean overlayMissing() {
        return overlayPath != null && !Files.isRegularFile(overlayPath);
    }

    public String hoverText() {
        return hoverText;
    }

    public MapSpawnLayer.Pin selectedSpawn() {
        return selectedSpawn;
    }

    public void selectGuid(int guid) {
        for (MapSpawnLayer.Pin pin : spawns) {
            if (pin.kind() == MapSpawnLayer.Kind.CREATURE && pin.guid() == guid) {
                selectedSpawn = pin;
                selectionListener.accept(pin);
                repaint();
                return;
            }
        }
    }

    public void selectEntry(int entry) {
        for (MapSpawnLayer.Pin pin : spawns) {
            if (pin.kind() == MapSpawnLayer.Kind.CREATURE && pin.entry() == entry) {
                selectedSpawn = pin;
                selectionListener.accept(pin);
                repaint();
                return;
            }
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;
        int dw = (int) Math.max(1, model.imageWidth() * model.zoom());
        int dh = (int) Math.max(1, model.imageHeight() * model.zoom());
        int ox = (int) model.panX();
        int oy = (int) model.panY();
        if (regionImage != null) {
            g2.drawImage(regionImage, ox, oy, dw, dh, null);
        } else {
            g2.setColor(new Color(48, 56, 48));
            g2.fillRect(ox, oy, dw, dh);
            g2.setColor(Color.GRAY);
            WorldMapArea region = model.region();
            g2.drawString(region == null ? "No region" : region.displayName() + " (no map tiles)", ox + 8, oy + 20);
        }
        if (showSpawns) {
            for (MapSpawnLayer.Pin pin : spawns) {
                float[] pix = model.worldToPixel(pin.x(), pin.y());
                int px = ox + (int) (pix[0] * model.zoom());
                int py = oy + (int) (pix[1] * model.zoom());
                g2.setColor(pin.kind() == MapSpawnLayer.Kind.CREATURE
                        ? new Color(80, 160, 255) : new Color(255, 170, 40));
                g2.fillOval(px - 5, py - 5, 10, 10);
                g2.setColor(Color.BLACK);
                g2.drawOval(px - 5, py - 5, 10, 10);
                if (pin.kind() == MapSpawnLayer.Kind.CREATURE) {
                    drawFacing(g2, px, py, pin.o());
                }
                if (pin.equals(selectedSpawn)) {
                    g2.setColor(Color.WHITE);
                    g2.drawOval(px - 8, py - 8, 16, 16);
                }
                drawQuestRings(g2, px, py, rolesOf(pin));
            }
        }
        if (overlayMissing()) {
            g2.setColor(Color.ORANGE);
            g2.drawString("Overlay image missing", 12, getHeight() - 8);
        }
        int i = 0;
        for (QuestMapModel.Marker m : model.visibleMarkers()) {
            float[] pix = model.markerPixel(m);
            int px = ox + (int) (pix[0] * model.zoom());
            int py = oy + (int) (pix[1] * model.zoom());
            g2.setColor(color(m.kind()));
            g2.fillOval(px - 4, py - 4, 8, 8);
            g2.setColor(Color.WHITE);
            g2.drawString(m.kind().name(), px + 6, py);
            i++;
        }
        g2.setColor(Color.LIGHT_GRAY);
        if (i == 0) {
            g2.drawString("No markers", 12, getHeight() - 24);
        }
        if (!hoverText.isEmpty()) {
            g2.drawString(hoverText, 12, 16);
        }
    }

    private JPopupMenu buildContextMenu() {
        JPopupMenu menu = new JPopupMenu();
        addTool(menu, "Select", QuestMapModel.Tool.SELECT);
        addTool(menu, "Place giver", QuestMapModel.Tool.PLACE_GIVER);
        addTool(menu, "Place turn-in", QuestMapModel.Tool.PLACE_TURN_IN);
        addTool(menu, "Place kill", QuestMapModel.Tool.PLACE_KILL);
        addTool(menu, "Place object", QuestMapModel.Tool.PLACE_OBJECT);
        addTool(menu, "Place area", QuestMapModel.Tool.PLACE_AREA);
        addTool(menu, "Place route", QuestMapModel.Tool.PLACE_ROUTE);
        addTool(menu, "Place note", QuestMapModel.Tool.PLACE_NOTE);
        menu.addSeparator();
        JMenuItem undo = new JMenuItem("Undo");
        undo.addActionListener(e -> {
            model.undo();
            repaint();
        });
        JMenuItem redo = new JMenuItem("Redo");
        redo.addActionListener(e -> {
            model.redo();
            repaint();
        });
        JMenuItem fit = new JMenuItem("Fit to region");
        fit.addActionListener(e -> {
            model.fitToRegion();
            repaint();
        });
        JMenuItem del = new JMenuItem("Delete selected");
        del.setEnabled(model.selected() != null);
        del.addActionListener(e -> {
            model.deleteSelected();
            repaint();
        });
        menu.add(undo);
        menu.add(redo);
        menu.add(fit);
        menu.add(del);
        return menu;
    }

    private void addTool(JPopupMenu menu, String label, QuestMapModel.Tool tool) {
        JMenuItem item = new JMenuItem(label);
        item.addActionListener(e -> {
            model.setTool(tool);
            if (tool != QuestMapModel.Tool.SELECT) {
                model.clickPixel(popupImgX, popupImgY);
            }
            repaint();
        });
        menu.add(item);
    }

    private EnumSet<QuestRoles.Role> rolesOf(MapSpawnLayer.Pin pin) {
        Map<Integer, EnumSet<QuestRoles.Role>> marks = pin.kind() == MapSpawnLayer.Kind.CREATURE
                ? creatureMarks : objectMarks;
        EnumSet<QuestRoles.Role> roles = marks.get(pin.entry());
        return roles == null ? EnumSet.noneOf(QuestRoles.Role.class) : roles;
    }

    private void rotateSelected(boolean right) {
        MapSpawnLayer.Pin pin = selectedSpawn;
        if (pin == null || pin.kind() != MapSpawnLayer.Kind.CREATURE || pin.guid() == 0) {
            return;
        }
        float o = right ? NpcFacing.right(pin.o()) : NpcFacing.left(pin.o());
        MapSpawnLayer.Pin next = pin.faced(o);
        putPin(next);
        spawnMoved.accept(new SpawnMove(next, true));
        repaint();
    }

    private static void drawFacing(Graphics2D g2, int px, int py, float o) {
        float[] dir = NpcFacing.screenDir(o);
        float dx = dir[0];
        float dy = dir[1];
        int tipX = px + Math.round(dx * 12);
        int tipY = py + Math.round(dy * 12);
        int bx = px + Math.round(dx * 3);
        int by = py + Math.round(dy * 3);
        int pxp = Math.round(-dy * 4);
        int pyp = Math.round(dx * 4);
        g2.setColor(Color.WHITE);
        g2.fillPolygon(new int[] {tipX, bx + pxp, bx - pxp}, new int[] {tipY, by + pyp, by - pyp}, 3);
        g2.setColor(Color.BLACK);
        g2.drawPolygon(new int[] {tipX, bx + pxp, bx - pxp}, new int[] {tipY, by + pyp, by - pyp}, 3);
    }

    private static void drawQuestRings(Graphics2D g2, int px, int py, EnumSet<QuestRoles.Role> roles) {
        if (roles.contains(QuestRoles.Role.GIVER)) {
            g2.setColor(Color.GREEN);
            g2.drawOval(px - 11, py - 11, 22, 22);
        }
        if (roles.contains(QuestRoles.Role.OBJECTIVE)) {
            g2.setColor(Color.RED);
            g2.drawOval(px - 14, py - 14, 28, 28);
        }
        if (roles.contains(QuestRoles.Role.TURN_IN)) {
            g2.setColor(Color.CYAN);
            g2.drawOval(px - 17, py - 17, 34, 34);
        }
    }

    private boolean canDrag(MapSpawnLayer.Pin pin) {
        return pin.kind() == MapSpawnLayer.Kind.CREATURE
                && pin.guid() != 0
                && selectedSpawn != null
                && selectedSpawn.kind() == MapSpawnLayer.Kind.CREATURE
                && selectedSpawn.guid() == pin.guid();
    }

    private void putPin(MapSpawnLayer.Pin next) {
        for (int i = 0; i < spawns.size(); i++) {
            MapSpawnLayer.Pin pin = spawns.get(i);
            if (pin.kind() == next.kind() && pin.guid() == next.guid() && next.guid() != 0) {
                spawns.set(i, next);
                if (selectedSpawn != null && selectedSpawn.kind() == next.kind()
                        && selectedSpawn.guid() == next.guid()) {
                    selectedSpawn = next;
                }
                return;
            }
        }
    }

    private void finishSpawnDrag() {
        MapSpawnLayer.Pin pin = selectedSpawn;
        WorldMapArea area = model.region();
        if (pin == null || area == null) {
            return;
        }
        FloorCandidates floors = ground.at(area.mapId(), pin.x(), pin.y());
        float z = NpcGround.snap(floors, pin.z());
        MapSpawnLayer.Pin moved = pin.moved(pin.x(), pin.y(), z);
        putPin(moved);
        spawnMoved.accept(new SpawnMove(moved, NpcGround.found(floors)));
        repaint();
    }

    private MapSpawnLayer.Pin pinAt(int viewX, int viewY) {
        if (!showSpawns) {
            return null;
        }
        float[] img = viewToImage(viewX, viewY);
        float[] world = model.viewToWorld(img[0], img[1]);
        return MapSpawnLayer.nearest(spawns, world[0], world[1], hoverReachYards());
    }

    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** At least 30 yards, or 8 screen pixels when the zone is zoomed out. */
    private float hoverReachYards() {
        WorldMapArea area = model.region();
        if (area == null || model.imageWidth() <= 0 || model.imageHeight() <= 0) {
            return 30f;
        }
        float perPixel = Math.max(
                Math.abs(area.locTop() - area.locBottom()) / model.imageWidth(),
                Math.abs(area.locLeft() - area.locRight()) / model.imageHeight());
        double z = model.zoom() <= 0 ? 1 : model.zoom();
        return Math.max(30f, (float) (perPixel * 8 / z));
    }

    private float[] viewToImage(int viewX, int viewY) {
        double z = model.zoom() <= 0 ? 1 : model.zoom();
        return new float[]{
                (float) ((viewX - model.panX()) / z),
                (float) ((viewY - model.panY()) / z)
        };
    }

    private static Color color(QuestMapModel.MarkerKind kind) {
        return switch (kind) {
            case GIVER -> Color.GREEN;
            case TURN_IN -> Color.CYAN;
            case KILL_TARGET -> Color.RED;
            case QUEST_OBJECT -> Color.YELLOW;
            case AREA, ROUTE -> Color.MAGENTA;
            case NOTE -> Color.GRAY;
        };
    }

    public JComponent view() {
        return this;
    }
}
