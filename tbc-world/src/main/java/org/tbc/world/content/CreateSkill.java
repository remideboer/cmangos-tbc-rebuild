package org.tbc.world.content;

/** One skill that a new character of some races and classes has ({@code playercreateinfo_skills}). */
public record CreateSkill(int raceMask, int classMask, int skill, int step) {}
