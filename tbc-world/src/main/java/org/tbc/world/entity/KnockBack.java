package org.tbc.world.entity;

/** The throw that a unit has just been given: its direction and its speed, until the client has been told. */
public final class KnockBack {
    boolean knockBackPending;
    float knockBackVcos;
    float knockBackVsin;
    float knockBackHoriz;
    float knockBackVert;

    public boolean hasKnockBack() {
        return knockBackPending;
    }

    public float knockBackVcos() {
        return knockBackVcos;
    }

    public float knockBackVsin() {
        return knockBackVsin;
    }

    public float knockBackHoriz() {
        return knockBackHoriz;
    }

    public float knockBackVert() {
        return knockBackVert;
    }
}
