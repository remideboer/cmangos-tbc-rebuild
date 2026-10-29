package org.tbc.world.content;

import java.util.ArrayList;
import java.util.List;

/** petition / petition_sign. PetitionsHandler.cpp. */
public final class Petition {
    public int guidLow;
    public long ownerGuid;
    public int ownerAccount;
    public String name = "";
    public int type;
    public final List<Long> signers = new ArrayList<>();
    public final List<Integer> signerAccounts = new ArrayList<>();
}

