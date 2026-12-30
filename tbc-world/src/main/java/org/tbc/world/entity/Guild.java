package org.tbc.world.entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A guild with its ranks, its members and its bank. It is only kept in memory. */
public final class Guild {
    public int id;
    public String name = "";
    public String motd = "";
    public String info = "";
    public long leaderGuid;
    public int emblemStyle;
    public int emblemColor;
    public int borderStyle;
    public int borderColor;
    public int backgroundColor;
    public int purchasedTabs;
    public long bankMoney;
    /** Guild::m_CreatedDay / Month / Year — local date at create. */
    public int createdDay;
    public int createdMonth;
    public int createdYear;
    public final String[] tabTexts = new String[6];
    public final String[] tabNames = new String[] {"", "", "", "", "", ""};
    public final String[] tabIcons = new String[] {"", "", "", "", "", ""};
    public final List<Long> members = new ArrayList<>();
    public final Map<Long, String> publicNotes = new HashMap<>();
    public final Map<Long, String> officerNotes = new HashMap<>();
    public final List<Rank> ranks = new ArrayList<>();

    public static final class Rank {
        public String name;
        public int rights;

        public Rank(String name, int rights) {
            this.name = name;
            this.rights = rights;
        }
    }
}
