package org.tbc.world.entity;

/**
 * The options in the gossip window that a character has open, and what each of them does.
 *
 * <p>Changes when: an option can lead to something else. Filling the window is in {@code Gossip}.
 */
public final class GossipChoices {
    private int gossipMenuId;
    private int[] gossipOptionIds;
    private int[] gossipActionMenus;
    private int[] gossipActionPois;
    private int[] gossipActionScripts = new int[0];

    public void prepareGossipMenu(int menuId, int[] optionIds) {
        prepareGossipMenu(menuId, optionIds, null, null);
    }

    public void prepareGossipMenu(int menuId, int[] optionIds, int[] actionMenus) {
        prepareGossipMenu(menuId, optionIds, actionMenus, null);
    }

    public void prepareGossipMenu(int menuId, int[] optionIds, int[] actionMenus, int[] actionPois) {
        gossipMenuId = menuId;
        gossipOptionIds = optionIds == null ? new int[0] : optionIds.clone();
        gossipActionMenus = actionMenus == null ? new int[gossipOptionIds.length] : actionMenus.clone();
        gossipActionPois = actionPois == null ? new int[gossipOptionIds.length] : actionPois.clone();
    }

    public boolean hasGossipOption(int menuId, int listId) {
        return gossipOptionIds != null && menuId == gossipMenuId
                && listId >= 0 && listId < gossipOptionIds.length;
    }

    public int gossipOptionId(int listId) {
        return gossipOptionIds[listId];
    }

    public int gossipActionMenu(int listId) {
        return gossipActionMenus[listId];
    }

    /** action_script_id per option of the menu that {@link #prepareGossipMenu} set. */
    public void gossipActionScripts(int[] scripts) {
        gossipActionScripts = scripts;
    }

    public int gossipActionScript(int listId) {
        return listId < gossipActionScripts.length ? gossipActionScripts[listId] : 0;
    }

    public int gossipActionPoi(int listId) {
        return gossipActionPois[listId];
    }
}
