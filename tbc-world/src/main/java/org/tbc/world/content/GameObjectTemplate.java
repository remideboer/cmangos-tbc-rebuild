package org.tbc.world.content;

/** gameobject_template row used by queries and GO spawn. */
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

    public GameObjectTemplate(int entry, int type, int displayId, String name, String iconName,
                              String openingText, String closingText, int[] data, float size) {
        this(entry, type, displayId, name, iconName, openingText, closingText, data, size, 0);
    }

    public GameObjectTemplate(int entry, int type, int displayId, String name, String iconName,
                              String openingText, String closingText, int[] data, float size, int flags) {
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
    }
}
