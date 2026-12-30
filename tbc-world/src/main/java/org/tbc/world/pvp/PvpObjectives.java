package org.tbc.world.pvp;

/**
 * Times, scores, area triggers and world states of the battlegrounds and outdoor PvP, taken from spec/05-domain. A
 * number that is not in the spec does not belong here.
 *
 * <p>Changes when: the spec turns out to be wrong. The rules that use these numbers are in the classes of each
 * battleground.
 * <p>Works with: {@link AbBattlefield}, {@link AvBattlefield} and {@link OutdoorPvp} (play with them),
 * {@code AreaTriggerHandler} (flag rooms), {@code BattlegroundHandler} (what the client is shown).
 */
public final class PvpObjectives {
    public static final int AV_CAP_MS = 240_000;
    public static final int AV_SNOWFALL_MS = 300_000;
    public static final int AV_MINE_TICK_MS = 45_000;
    public static final int GO_AV_IRONDEEP = 178785;
    public static final int GO_AV_COLDTOOTH = 178784;
    public static final int AB_CONTEST_MS = 60_000;
    public static final int[] AB_TICK_MS = {0, 12_000, 9_000, 6_000, 3_000, 1_000};
    public static final int AB_STABLES = 180087;
    public static final int AB_BLACKSMITH = 180088;
    public static final int AB_FARM = 180089;
    public static final int AB_LUMBER_MILL = 180090;
    public static final int AB_GOLD_MINE = 180091;
    public static final int EY_FLAG_AURA = 34976;
    public static final int SILITHYST_MAX = 200;
    public static final int SILITHYST_WIN = 30754;
    public static final int WS_SILITHYST_A = 2313;
    public static final int WS_SILITHYST_H = 2314;
    public static final int TEROKKAR_BLESSING = 33377;
    public static final int HALAA_BUFF = 33795;
    public static final int HALAA_GY = 993;
    public static final int IDLE_AFK = 43680;
    public static final int GHOST_AURA = 8326;
    public static final int SICKNESS = 15007;
    public static final int WSG_FLAG_A = 23333;
    public static final int WSG_FLAG_H = 23335;
    public static final int WS_WSG_A = 1545;
    public static final int WS_WSG_H = 1546;
    public static final int WS_WSG_CAPTURES_A = 1581;
    public static final int WS_WSG_CAPTURES_H = 1582;
    /** BattleGroundWS.h Silverwing / Warsong flag rooms. */
    public static final int AT_WSG_SILVERWING = 3646;
    public static final int AT_WSG_WARSONG = 3647;
    public static final int WS_HF_TOWER_A = 2476;
    public static final int WS_HF_TOWER_H = 2478;
    public static final int WS_AB_RES_A = 1776;
    public static final int WS_AB_RES_H = 1777;
    public static final int WS_AB_BLACKSMITH_A = 1782;
    public static final int WS_AB_BLACKSMITH_H = 1783;
    public static final int WS_AB_BLACKSMITH_CONT_A = 1784;
    public static final int WS_AB_BLACKSMITH_CONT_H = 1785;
    /** battleground-ab.md Stables node 0 */
    public static final int WS_AB_STABLES_OCC_A = 1767;
    public static final int WS_AB_STABLES_OCC_H = 1768;
    public static final int WS_AB_STABLES_CONT_A = 1769;
    public static final int WS_AB_STABLES_CONT_H = 1770;
    public static final int WS_AB_FARM_OCC_A = 1772;
    public static final int WS_AB_FARM_OCC_H = 1773;
    public static final int WS_AB_FARM_CONT_A = 1774;
    public static final int WS_AB_FARM_CONT_H = 1775;
    public static final int WS_AB_GOLD_OCC_A = 1787;
    public static final int WS_AB_GOLD_OCC_H = 1788;
    public static final int WS_AB_GOLD_CONT_A = 1789;
    public static final int WS_AB_GOLD_CONT_H = 1790;
    public static final int WS_AB_LUMBER_OCC_A = 1792;
    public static final int WS_AB_LUMBER_OCC_H = 1793;
    public static final int WS_AB_LUMBER_CONT_A = 1794;
    public static final int WS_AB_LUMBER_CONT_H = 1795;
    public static final int WS_AV_SCORE_A = 3127;
    public static final int WS_AV_SCORE_H = 3128;
    public static final int[] EY_FLAG_POINTS = {75, 85, 100, 500};
    /** battleground-ey.md — every 2000 ms for n towers owned. */
    public static final int EY_TICK_MS = 2_000;
    public static final int[] EY_TICK_POINTS = {1, 2, 5, 10};
    public static final int TIMER_TF_LOCK_MS = 6 * 60 * 60 * 1000;
    public static final int WS_TF_LOCK_A = 2767;
    public static final int WS_TF_LOCK_H = 2768;
    public static final int WS_TF_COUNT_A = 2621;
    public static final int WS_TF_COUNT_H = 2622;
    /** outdoor-pvp.md Terokkar towers West/North/East/SE/South */
    public static final long[] GO_TF_TOWERS = {183104, 183411, 183412, 183413, 183414};
    public static final int WS_EP_NORTHPASS_A = 2372;
    public static final int WS_EP_NORTHPASS_H = 2373;
    public static final int WS_EP_NORTHPASS_N = 2352;
    public static final int GO_EP_NORTHPASS = 181899;
    public static final int WS_EP_CROWNGUARD_A = 2378;
    public static final int WS_EP_CROWNGUARD_H = 2379;
    public static final int WS_EP_CROWNGUARD_N = 2355;
    public static final int GO_EP_CROWNGUARD = 182096;
    public static final int WS_EP_EASTWALL_A = 2354;
    public static final int WS_EP_EASTWALL_H = 2356;
    public static final int WS_EP_EASTWALL_N = 2361;
    public static final int GO_EP_EASTWALL = 182097;
    public static final int WS_EP_PLAGUEWOOD_A = 2370;
    public static final int WS_EP_PLAGUEWOOD_H = 2371;
    public static final int WS_EP_PLAGUEWOOD_N = 2353;
    public static final int GO_EP_PLAGUEWOOD = 182098;
    public static final int GO_ZM_EAST = 182523;
    public static final int WS_ZM_EAST_A = 2558;
    public static final int WS_ZM_EAST_H = 2559;
    public static final int WS_ZM_EAST_N = 2560;
    public static final int GO_ZM_WEST = 182522;
    public static final int WS_ZM_WEST_A = 2555;
    public static final int WS_ZM_WEST_H = 2556;
    public static final int WS_ZM_WEST_N = 2557;
    public static final int GO_ZM_CENTER_N = 182529;
    public static final int WS_ZM_GY_A = 2648;
    public static final int WS_ZM_GY_H = 2649;
    public static final int WS_ZM_GY_N = 2647;
    public static final int ZM_GY = 969;
    public static final int ZM_TWIN_SPIRE_BLESSING = 33779;
    public static final int SPELL_BATTLE_STANDARD_A = 32430;
    public static final int SPELL_BATTLE_STANDARD_H = 32431;
    public static final int WS_EY_RES_A = 2749;
    public static final int WS_EY_RES_H = 2750;
    public static final int WS_EY_TOWERS_A = 2752;
    public static final int WS_EY_TOWERS_H = 2753;
    public static final int HALAA_GUARDS = 15;
    public static final int GO_HALAA_BANNER = 182210;
    /** outdoor-pvp.md Nagrand controlled A/H/N */
    public static final int WS_HALAA_A = 2673;
    public static final int WS_HALAA_H = 2672;
    public static final int WS_HALAA_N = 2671;

    public static int avCaptureMs(boolean snowfallFirstClaim) {
        return snowfallFirstClaim ? AV_SNOWFALL_MS : AV_CAP_MS;
    }

    public static int abTickMs(int ownedNodes) {
        int i = ownedNodes;
        if (i < 0) {
            i = 0;
        }
        if (i >= AB_TICK_MS.length) {
            i = AB_TICK_MS.length - 1;
        }
        return AB_TICK_MS[i];
    }

    public static int eyFlagPoints(int towersOwned) {
        if (towersOwned <= 0) {
            return 0;
        }
        int i = towersOwned - 1;
        if (i >= EY_FLAG_POINTS.length) {
            i = EY_FLAG_POINTS.length - 1;
        }
        return EY_FLAG_POINTS[i];
    }

    /** eyTickPoints[n−1] for n towers owned. */
    public static int eyTickPoints(int towersOwned) {
        if (towersOwned <= 0) {
            return 0;
        }
        int i = towersOwned - 1;
        if (i >= EY_TICK_POINTS.length) {
            i = EY_TICK_POINTS.length - 1;
        }
        return EY_TICK_POINTS[i];
    }

    public static boolean isTfTower(long guid) {
        for (long id : GO_TF_TOWERS) {
            if (id == guid) {
                return true;
            }
        }
        return false;
    }

    private PvpObjectives() {}
}
