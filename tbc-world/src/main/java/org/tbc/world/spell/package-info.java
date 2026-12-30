/**
 * Spells and auras. {@link SpellEngine} goes through a cast, {@link AuraEngine} knows what each kind of aura does, and
 * {@link SpellRules} holds a class for every other subject: stacking, immunity, procs, channels, totems. Most data
 * comes from {@code spell_template}; what the database only calls a script is in the classes named Dummy.
 */
package org.tbc.world.spell;
