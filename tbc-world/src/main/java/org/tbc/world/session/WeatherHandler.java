package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ZoneWeather;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/** The weather that a player sees. Layout: spec/03-protocol/packets/weather.md */
public final class WeatherHandler {
    private WeatherHandler() {}

    /** Player::UpdateZone: at login and in every new zone, where nothing in game_weather means a clear sky. */
    public static void sendSnapshot(WorldSession s, World world, int zoneId) {
        ZoneWeather row = world.objectMgr.weather.getOrDefault(zoneId, ZoneWeather.fine(zoneId, List.of()));
        WowBuffer b = new WowBuffer(9);
        b.putU32(row.state());
        b.putFloat(row.grade());
        b.putU8(Content.WEATHER_INSTANT_SMOOTH);
        s.send(Opcodes.SMSG_WEATHER, b.array());
    }

    /** Weather::Update when the interval has passed. */
    public static void onTimer(World world) {
        if (world != null) {
            onTimer(world, ZoneWeather.season(LocalDate.now().getDayOfYear() - 1),
                    () -> ThreadLocalRandom.current().nextDouble());
        }
    }

    static void onTimer(World world, int season, DoubleSupplier roll) {
        for (ZoneWeather row : new ArrayList<>(world.objectMgr.weather.values())) {
            set(world, row.next(season, roll));
        }
    }

    /** Weather::SetWeather: everyone in the zone sees it change. */
    public static void set(World world, ZoneWeather now) {
        ZoneWeather before = world.objectMgr.weather.put(now.zone(), now);
        if (now.equals(before)) {
            return;
        }
        world.maps.all().stream().flatMap(m -> m.players.values().stream())
                .filter(p -> p.zoneId == now.zone() && p.session != null)
                .forEach(p -> sendSnapshot(p.session, world, now.zone()));
    }

    /** {@code .wchange type grade}: 0 fine, 1 rain, 2 snow or 3 a sandstorm, from 0 to 1. */
    public static String command(World world, Player p, String[] parts) {
        ZoneWeather.Kind[] kinds = ZoneWeather.Kind.values();
        try {
            ZoneWeather.Kind kind = kinds[Integer.parseInt(parts[1])];
            float grade = Float.parseFloat(parts[2]);
            ZoneWeather here = world.objectMgr.weather.getOrDefault(p.zoneId, ZoneWeather.fine(p.zoneId, List.of()));
            set(world, here.with(kind, Math.max(0f, grade)));
            return "Weather changed.";
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            return "Usage: .wchange type grade (type 0 fine, 1 rain, 2 snow, 3 storm; grade 0 to 1)";
        }
    }
}
