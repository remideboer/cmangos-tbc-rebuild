package org.tbc.world.content;

public record SpellChainNode(int spellId, int prev, int first, int rank, int req) {}
