package org.tbc.world.content;

/** The place of a spell among its ranks, and the spell that must be known first. From the table spell_chain. */
public record SpellChainNode(int spellId, int prev, int first, int rank, int req) {}
