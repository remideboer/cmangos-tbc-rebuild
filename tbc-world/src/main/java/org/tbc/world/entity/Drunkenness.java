package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * How drunk a character is, and what that shows: a blurred screen, and things that a sober one cannot see.
 *
 * <p>Changes when: drink has another effect. Who gets sober and when is in {@code Drink}.
 */
public final class Drunkenness {
    /** Whoever is DRUNKEN_DRUNK sees pink elekks. */
    private static final int DRUNK = 12_800;
    private static final int INVISIBILITY_DRUNK = 6;
    private final Player player;
    private int drunk;
    public long soberAtMs;

    Drunkenness(Player player) {
        this.player = player;
    }

    public int drunkValue() {
        return drunk;
    }

    /** CMaNGOS Player::SetDrunkValue — PLAYER_BYTES_3 low 16: gender | (drunk & 0xFFFE). */
    public void setDrunkValue(int newDrunk) {
        if (newDrunk < 0) {
            newDrunk = 0;
        }
        if (newDrunk > 0xFFFF) {
            newDrunk = 0xFFFF;
        }
        drunk = newDrunk;
        player.concealment.addInvisibilityDetectValue(INVISIBILITY_DRUNK, drunk - player.concealment.invisibilityDetectValue(INVISIBILITY_DRUNK));
        player.concealment.setInvisibilityDetectMask(INVISIBILITY_DRUNK, drunk >= DRUNK);
        int bytes = player.getInt(UpdateFields.PLAYER_BYTES_3);
        int packed = (player.gender & 0xFF) | (drunk & 0xFFFE);
        player.setInt(UpdateFields.PLAYER_BYTES_3, (bytes & ~0xFFFF) | packed);
    }
}
