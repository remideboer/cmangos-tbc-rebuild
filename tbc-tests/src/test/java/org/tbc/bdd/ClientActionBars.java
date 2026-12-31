package org.tbc.bdd;

import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

import java.util.HashSet;
import java.util.Set;

/**
 * The action bars as the 8606 client keeps them (client-re/notes/ui-glue.md, {@code 005d9c70} and {@code 005ef060}).
 * It holds the last list of the server apart, copies it to the bars each time that the own character appears, and
 * skips a 0 and a spell that the character does not know. Only the character screen empties the bars.
 */
public final class ClientActionBars {
    public static final int BUTTONS = 132;
    private static final int KIND = 0xF0000000;
    private static final int MACRO = 0x40000000;

    private final WowClientDouble client;
    private final Set<Integer> macros;
    private final int[] received = new int[BUTTONS];
    private final int[] bars = new int[BUTTONS];
    private final Set<Integer> known = new HashSet<>();

    public ClientActionBars(WowClientDouble client, Set<Integer> macros) {
        this.client = client;
        this.macros = macros;
    }

    /** The own character appears, with what the server sent since the last {@link WowClientDouble#clear}. */
    public void enterWorld() {
        readSpells(client.payload(Opcodes.SMSG_INITIAL_SPELLS));
        readButtons(client.payload(Opcodes.SMSG_ACTION_BUTTONS));
        for (int slot = 0; slot < BUTTONS; slot++) {
            if ((received[slot] & KIND) != 0 || known.contains(received[slot])) {
                bars[slot] = received[slot];
            }
        }
    }

    /** The player drags a button to a place, or off the bars with 0. */
    public void place(World world, int slot, int button) {
        bars[slot] = button;
        client.setActionButton(world, slot, button);
    }

    /** What the player sees: a macro that the client does not have is an empty button. */
    public int[] shown() {
        int[] seen = bars.clone();
        for (int slot = 0; slot < BUTTONS; slot++) {
            if ((seen[slot] & KIND) == MACRO && !macros.contains(seen[slot])) {
                seen[slot] = 0;
            }
        }
        return seen;
    }

    private void readButtons(byte[] list) {
        for (int slot = 0; slot * 4 < list.length; slot++) {
            received[slot] = WowClientDouble.u32le(list, slot * 4);
        }
    }

    private void readSpells(byte[] list) {
        if (list.length == 0) {
            return;
        }
        known.clear();
        int count = (list[1] & 0xFF) | (list[2] & 0xFF) << 8;
        for (int i = 0; i < count; i++) {
            known.add((list[3 + i * 4] & 0xFF) | (list[4 + i * 4] & 0xFF) << 8);
        }
    }
}
