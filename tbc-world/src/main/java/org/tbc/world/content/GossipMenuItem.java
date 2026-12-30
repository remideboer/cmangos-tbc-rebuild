package org.tbc.world.content;

/** One option in the menu of an NPC, and what it opens ({@code gossip_menu_option}). */
public record GossipMenuItem(int menuId, int id, int icon, String text, int optionId, int npcFlag,
                             int coded, int boxMoney, String boxText, int actionMenu, int actionPoi,
                             int conditionId, int actionScript) {
    public GossipMenuItem(int menuId, int id, int icon, String text, int optionId, int npcFlag,
                          int coded, int boxMoney, String boxText, int actionMenu, int actionPoi, int conditionId) {
        this(menuId, id, icon, text, optionId, npcFlag, coded, boxMoney, boxText, actionMenu, actionPoi, conditionId, 0);
    }

    public GossipMenuItem(int menuId, int id, int icon, String text, int optionId, int npcFlag,
                          int coded, int boxMoney, String boxText, int actionMenu) {
        this(menuId, id, icon, text, optionId, npcFlag, coded, boxMoney, boxText, actionMenu, 0, 0);
    }

    public GossipMenuItem(int menuId, int id, int icon, String text, int optionId, int npcFlag,
                          int coded, int boxMoney, String boxText, int actionMenu, int actionPoi) {
        this(menuId, id, icon, text, optionId, npcFlag, coded, boxMoney, boxText, actionMenu, actionPoi, 0);
    }
}
