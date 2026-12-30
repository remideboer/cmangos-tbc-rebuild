package org.tbc.world.escort;

import org.tbc.world.dbscript.SpawnCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;

import static org.tbc.world.escort.EscortPlan.stand;

/**
 * Triage, for doctors in the making: wounded soldiers are carried in and lose their life by the second. Fifteen of
 * them saved is enough, six lost is too many (CMaNGOS npc_doctor and npc_injured_patient).
 *
 * <p>Changes when: this event has to go in another way.
 * <p>Works with: {@link EscortBook} (finds it by quest), {@link Escort} (the timers around the doctor),
 * {@link SpawnCommands} (takes the soldiers away).
 */
final class Triage {
    private static final int TRIAGE_BANDAGE = 20804;
    private static final int TO_SAVE = 15;
    private static final int TOO_MANY_LOST = 6;
    private static final int FIRST_MS = 10_000;
    private static final int BLEED_MS = 1_000;
    /** Injured, badly injured and critically injured: how much life each has left. */
    private static final int[] LIFE_PCT = {75, 50, 30};
    /**
     * And how many seconds that lasts: 30 points a second of the health that a level 43, 44 or 46 has in
     * creature_template_classlevelstats. MinLevelHealth, which this server uses, differs too much between both sides.
     */
    private static final int[] LASTS_S = {43, 30, 24};

    private record Ward(int[] soldiers, float[][] beds, float[] door) {
    }

    private record Patient(Creature who, float[] bed, int blood) {
    }

    private static final Ward THERAMORE = new Ward(new int[] {12938, 12936, 12937}, new float[][] {
        {-3757.38f, -4533.05f, 14.16f, 3.62f}, {-3754.36f, -4539.13f, 14.16f, 5.13f},
        {-3749.54f, -4540.25f, 14.28f, 3.34f}, {-3742.10f, -4536.85f, 14.28f, 3.64f},
        {-3755.89f, -4529.07f, 14.05f, 0.57f}, {-3749.51f, -4527.08f, 14.07f, 5.26f},
        {-3746.37f, -4525.35f, 14.16f, 5.22f}}, new float[] {-3742.96f, -4531.52f, 11.91f});
    private static final Ward HAMMERFALL = new Ward(new int[] {12923, 12924, 12925}, new float[][] {
        {-1013.75f, -3492.59f, 62.62f, 4.34f}, {-1017.72f, -3490.92f, 62.62f, 4.34f},
        {-1015.77f, -3497.15f, 62.82f, 4.34f}, {-1019.51f, -3495.49f, 62.82f, 4.34f},
        {-1017.25f, -3500.85f, 62.98f, 4.34f}, {-1020.95f, -3499.21f, 62.98f, 4.34f}},
            new float[] {-1016.44f, -3508.48f, 62.96f});

    private final Escort doctor;
    private final Ward ward;
    private final List<float[]> free;
    private final List<Patient> patients = new ArrayList<>();
    private int saved;
    private int lost;

    private Triage(Escort doctor, Ward ward) {
        this.doctor = doctor;
        this.ward = ward;
        free = new ArrayList<>(List.of(ward.beds));
    }

    static List<EscortPlan> all() {
        return List.of(triage(6624, THERAMORE), triage(6622, HAMMERFALL));
    }

    private static EscortPlan triage(int quest, Ward ward) {
        return stand(quest).start(e -> {
            Triage t = new Triage(e, ward);
            e.ward(TRIAGE_BANDAGE, t::bandaged);
            e.afterAll(FIRST_MS, x -> t.carryIn());
            e.afterAll(BLEED_MS, x -> t.bleed());
        });
    }

    /** There are two or three to look after, as long as there are beds. */
    private void carryIn() {
        int coming = switch (patients.size()) {
            case 0 -> 2 + doctor.random(2);
            case 1 -> 1 + doctor.random(2);
            default -> 0;
        };
        for (int i = 0; i < coming; i++) {
            float[] bed = free.remove(doctor.random(free.size()));
            int wound = doctor.random(ward.soldiers.length);
            Creature c = doctor.summon(ward.soldiers[wound], bed[0], bed[1], bed[2], bed[3], 0);
            if (c != null) {
                int life = Math.max(1, c.maxHealth() * LIFE_PCT[wound] / 100);
                c.setHealth(life);
                c.posture.applyStandState(Posture.UNIT_STAND_STATE_DEAD);
                doctor.show(c, UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_FIELD_BYTES_1);
                patients.add(new Patient(c, bed, life / LASTS_S[wound]));
            }
        }
        int next = switch (coming) {
            case 0 -> 2_000 + doctor.random(1_001);
            case 1 -> 8_000 + doctor.random(1_001);
            default -> FIRST_MS;
        };
        doctor.afterAll(next, x -> carryIn());
    }

    private void bleed() {
        for (Patient p : List.copyOf(patients)) {
            if (p.who.health() > 1 + p.blood) {
                p.who.setHealth(p.who.health() - p.blood);
                doctor.show(p.who, UpdateFields.UNIT_FIELD_HEALTH);
                continue;
            }
            leavesBed(p);
            doctor.dies(p.who);
            SpawnCommands.forcedDespawn(doctor.world, doctor.map, p.who, 1_000);
            if (++lost == TOO_MANY_LOST) {
                doctor.fail();
                doctor.settle();
                return;
            }
        }
        doctor.afterAll(BLEED_MS, x -> bleed());
    }

    private void bandaged(Creature who) {
        for (Patient p : List.copyOf(patients)) {
            if (p.who == who) {
                leavesBed(p);
                who.posture.applyStandState(Posture.UNIT_STAND_STATE_STAND);
                who.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                        who.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_UNINTERACTIBLE);
                doctor.show(who, UpdateFields.UNIT_FIELD_FLAGS, UpdateFields.UNIT_FIELD_BYTES_1);
                doctor.speak(who, null, -1000201 - doctor.random(3));
                doctor.hurry(who, ward.door[0], ward.door[1], ward.door[2]);
                if (++saved == TO_SAVE) {
                    doctor.complete();
                    doctor.settle();
                }
            }
        }
    }

    private void leavesBed(Patient p) {
        patients.remove(p);
        free.add(p.bed);
    }
}
