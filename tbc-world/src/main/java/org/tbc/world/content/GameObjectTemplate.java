package org.tbc.world.content;

/**
 * One kind of object, such as a chest, door or mailbox ({@code gameobject_template}). What the numbers in {@code data}
 * mean depends on its type.
 */
public final class GameObjectTemplate {
    public final int entry;
    public final int type;
    public final int displayId;
    public final String name;
    public final String iconName;
    public final String openingText;
    public final String closingText;
    public final int[] data;
    public final float size;
    /** gameobject_template.flags. 4 is GO_FLAG_INTERACT_COND. */
    public final int flags;
    /** gameobject_template.faction. */
    public final int faction;
    /** A trap: who sets it off, {@link #TRIGGER_FOES} and the others (CustomData1). */
    public final int trigger;
    public static final int TRIGGER_FOES = 0;
    public static final int TRIGGER_FRIENDS = 1;
    public static final int TRIGGER_ALL = 2;
    /** GAMEOBJECT_EXTRA_FLAG_CUSTOM_ANIM_ON_USE. */
    public final boolean animates;

    public GameObjectTemplate(int entry, int type, int displayId, String name, String iconName,
                              String openingText, String closingText, int[] data, float size) {
        this(entry, type, displayId, name, iconName, openingText, closingText, data, size, 0);
    }

    public GameObjectTemplate(int entry, int type, int displayId, String name, String iconName,
                              String openingText, String closingText, int[] data, float size, int flags) {
        this(entry, type, displayId, name, iconName, openingText, closingText, data, size, flags, 0, TRIGGER_FOES, false);
    }

    public GameObjectTemplate(int entry, int type, int displayId, String name, String iconName,
                              String openingText, String closingText, int[] data, float size, int flags,
                              int faction, int trigger, boolean animates) {
        this.entry = entry;
        this.type = type;
        this.displayId = displayId;
        this.name = name == null ? "" : name;
        this.iconName = iconName == null ? "" : iconName;
        this.openingText = openingText == null ? "" : openingText;
        this.closingText = closingText == null ? "" : closingText;
        this.data = data == null ? new int[24] : data;
        this.size = size;
        this.flags = flags;
        this.faction = faction;
        this.trigger = trigger;
        this.animates = animates;
    }
}
