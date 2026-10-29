package org.tbc.world.content;

/** playercreateinfo_skills race/class mask → skill. */
public record CreateSkill(int raceMask, int classMask, int skill, int step) {}
