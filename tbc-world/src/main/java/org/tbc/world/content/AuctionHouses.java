package org.tbc.world.content;

import org.tbc.world.entity.Creature;

/**
 * AuctionHouse.dbc of 2.4.3 and AuctionHouseMgr::GetAuctionHouseEntry: which house an auctioneer works for and what
 * it charges. The three houses of one side share their listings.
 */
public final class AuctionHouses {
    public static final int STORMWIND = 1;
    public static final int IRONFORGE = 2;
    public static final int DARNASSUS = 3;
    public static final int UNDERCITY = 4;
    public static final int THUNDER_BLUFF = 5;
    public static final int ORGRIMMAR = 6;
    public static final int BLACKWATER = 7;
    private static final int CITY_DEPOSIT = 5;
    private static final int CITY_CUT = 5;
    private static final int BLACKWATER_DEPOSIT = 25;
    private static final int BLACKWATER_CUT = 15;

    /** Who sees each other's listings. */
    public enum Side { ALLIANCE, HORDE, NEUTRAL }

    private AuctionHouses() {}

    /** The house by the faction template of the auctioneer; anyone unknown works for the goblins. */
    public static int of(Creature auctioneer) {
        return switch (auctioneer.templateFaction) {
            case 12 -> STORMWIND;
            case 55, 534, 1638 -> IRONFORGE;
            case 80 -> DARNASSUS;
            case 68 -> UNDERCITY;
            case 104 -> THUNDER_BLUFF;
            case 29, 1604 -> ORGRIMMAR;
            default -> BLACKWATER;
        };
    }

    public static Side side(int house) {
        return house <= DARNASSUS ? Side.ALLIANCE : house <= ORGRIMMAR ? Side.HORDE : Side.NEUTRAL;
    }

    /** What selling costs, in percent of the vendor price for every four hours. */
    public static int depositPercent(int house) {
        return house == BLACKWATER ? BLACKWATER_DEPOSIT : CITY_DEPOSIT;
    }

    /** What the house keeps of the winning bid, in percent. */
    public static int cutPercent(int house) {
        return house == BLACKWATER ? BLACKWATER_CUT : CITY_CUT;
    }
}
