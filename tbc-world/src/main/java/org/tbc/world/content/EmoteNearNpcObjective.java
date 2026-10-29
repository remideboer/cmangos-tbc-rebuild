package org.tbc.world.content;

/** Hero quest: text emote within interact range of an NPC, who then casts. */
public record EmoteNearNpcObjective(int textEmote, int npcEntry, int castSpellId) {}
