package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ZoneWeather;
import org.tbc.world.content.ZoneWeather.Kind;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.Arrays;
import java.util.Iterator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-774 to 776: rain, snow and sandstorms come and go by the chances of game_weather. */
class WeatherTest extends NpcScriptFixture {
    private static final int ZONE = 12;
    private static final int DRY_ZONE = 141;
    private static final int TEN_MINUTES = 600_000;
    /** Rain in spring, snow in winter, and a storm in summer. */
    private static final List<Integer> CHANCES = List.of(50, 0, 0, 0, 0, 50, 0, 0, 0, 0, 50, 0);

    private static ZoneWeather next(ZoneWeather now, int season, double... rolls) {
        Iterator<Double> left = Arrays.stream(rolls).iterator();
        return now.next(season, left::next);
    }

    private static ZoneWeather bad(float grade) {
        return new ZoneWeather(ZONE, Kind.RAIN, grade, CHANCES);
    }

    private int shown() {
        return WowClientDouble.u32le(client.payload(Opcodes.SMSG_WEATHER), 0);
    }

    private void enterZone(int zone) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(zone);
        client.handle(world, Opcodes.CMSG_ZONEUPDATE, b.array());
    }

    /** TP-SL34-774 */
    @Test
    void shouldStartByTheChanceOfTheSeason() {
        ZoneWeather fine = ZoneWeather.fine(ZONE, CHANCES);
        assertEquals(Kind.FINE, next(fine, 0, 0.29).kind());
        assertEquals(Kind.FINE, next(fine, 0, 0.5, 0.5).kind());
        assertEquals(Kind.RAIN, next(fine, 0, 0.5, 0.49, 0.9).kind());
        assertEquals(Kind.STORM, next(fine, 1, 0.5, 0.49, 0.9).kind());
        assertEquals(Kind.FINE, next(fine, 2, 0.5, 0.0).kind());
        assertEquals(Kind.SNOW, next(fine, 3, 0.5, 0.49, 0.9).kind());
        assertEquals(3, next(fine, 0, 0.5, 0.49, 0.9).state());
        assertEquals(4, next(fine, 0, 0.95, 0.49, 0.1, 0.9).state());
        assertEquals(5, next(fine, 0, 0.95, 0.49, 0.9, 0.9).state());
        assertEquals(0, next(fine, 0, 0.5, 0.49, 0.1).state());
    }

    /** TP-SL34-774 */
    @Test
    void shouldGetBetterAndWorseAndTurn() {
        assertEquals(bad(0.5f), next(bad(0.5f), 0, 0.1));
        assertEquals(0.17f, next(bad(0.5f), 0, 0.5).grade(), 0.01f);
        assertEquals(0.83f, next(bad(0.5f), 0, 0.8).grade(), 0.01f);
        assertEquals(0.9999f, next(bad(0.9f), 0, 0.8).grade());
        assertEquals(Kind.FINE, next(bad(0.3f), 0, 0.5, 0.9).kind());
        assertEquals(0.9999f, next(bad(0.3f), 0, 0.95).grade());
        assertEquals(0.23f, next(bad(0.9f), 0, 0.95, 0.4).grade(), 0.01f);
        assertEquals(Kind.FINE, next(bad(0.9f), 0, 0.95, 0.6, 0.9).kind());
    }

    /** TP-SL34-774 */
    @Test
    void shouldKnowTheSeasonOfADay() {
        assertEquals(3, ZoneWeather.season(0));
        assertEquals(0, ZoneWeather.season(79));
        assertEquals(1, ZoneWeather.season(180));
        assertEquals(2, ZoneWeather.season(270));
        assertEquals(3, ZoneWeather.season(360));
    }

    /** TP-SL34-775 */
    @Test
    void shouldChangeForThePlayersInTheZoneOnly() {
        p.zoneId = ZONE;
        world.objectMgr.weather.put(ZONE, ZoneWeather.fine(ZONE, List.of(100, 0, 0, 100, 0, 0, 100, 0, 0, 100, 0, 0)));
        client.clear();
        for (int i = 0; i < 200 && !client.saw(Opcodes.SMSG_WEATHER); i++) {
            world.tick(TEN_MINUTES);
        }
        assertTrue(client.saw(Opcodes.SMSG_WEATHER));

        p.zoneId = DRY_ZONE;
        client.clear();
        for (int i = 0; i < 50; i++) {
            world.tick(TEN_MINUTES);
        }
        assertFalse(client.saw(Opcodes.SMSG_WEATHER));
    }

    /** TP-SL34-775 */
    @Test
    void shouldShowTheWeatherOfEachZoneThatThePlayerEnters() {
        world.objectMgr.weather.put(ZONE, bad(0.8f));
        enterZone(ZONE);
        assertEquals(5, shown());
        enterZone(DRY_ZONE);
        assertEquals(0, shown());
    }

    /** TP-SL34-776 */
    @Test
    void shouldFollowTheCommandOfAGameMaster() {
        p.gmLevel = 3;
        p.zoneId = ZONE;
        client.say(world, ".wchange 2 0.8");
        assertEquals(8, shown());
        client.say(world, ".wchange 0 0");
        assertEquals(0, shown());
        client.clear();
        client.say(world, ".wchange 9 1");
        client.say(world, ".wchange 1");
        assertFalse(client.saw(Opcodes.SMSG_WEATHER));
    }
}
