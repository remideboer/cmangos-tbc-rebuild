package org.tbc.e2e;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One row of {@code tools/client-e2e/scenarios.csv}: what the script of a client test needs from the world.
 * {@code round} is the place in the next round, {@code no} for a test that may not run, or empty.
 * {@code start} is empty for the place in {@code content/testers}, {@code map x y} when the script checks that place,
 * {@code placed map x y z} when another script brings the character there, and {@code any} when it goes on where it was.
 * The first of {@code enemies}, the target, is within {@code within} yards when the first key is pressed, or at some moment
 * until {@code by} seconds; without {@code within} the test needs none, and those named may join. {@code contact} has the second at which the character stands beside it, and {@code heals} the
 * spell that the script casts on the character when it is wounded, or with {@code always} behind it as often as it is ready.
 * With {@code on Punchbag} behind it that companion gets it when it is wounded.
 * {@code companions} may be left out: who comes along, {@code Verger/Almoner healer passive}; one that is passive stays with the character and only heals. They attack the target from the first contact on, also when the character itself keeps away.
 * {@code talk} may be left out too: the NPC that the script speaks to with {@code .tester talk}, and the packet that opens its window.
 * {@code walks} may be left out: the points {@code x y/x y} of the {@code Route} steps of the script, all behind each other.
 * {@code follows} may be left out: {@code 2-24}, from the second to the twenty-fourth second after the contact the companions stay
 * with the character ({@code /petfollow}) and the character does not strike.
 */
record ClientScenario(String test, String round, String character, String start, List<String> enemies, int within, int by,
                      Contact contact, int contactAt, int alive, int seconds, Map<Integer, Integer> casts, Map<Integer, Integer> carries,
                      int heals, boolean always, String healed, boolean kills, boolean moves, String remark, List<String> companions, String talk, List<float[]> walks, int followsFrom, int followsUntil) {
    /** The runner presses its first key about 12 seconds after the login. */
    static final int FIRST_KEY_SECONDS = 12;
    private static final int FIRST_CONTACT_SECONDS = 14;

    /** What the character does with the enemy: nothing to fight, let it come, walk up and be struck, or walk up and strike. */
    enum Contact { NONE, LEAVE, MEET, STRIKE }

    boolean refused() {
        return round.equals("no");
    }

    boolean inRound() {
        return !round.isEmpty() && !refused();
    }

    /** Whether the companions stay with the character so many seconds after the contact. */
    boolean follows(int afterContact) {
        return afterContact >= followsFrom && afterContact < followsUntil;
    }

    boolean needsEnemy() {
        return !enemies.isEmpty() && within > 0;
    }

    /** The target has one of these names: {@code |} stands between those of a place where the world chooses. */
    List<String> target() {
        return enemies.isEmpty() ? List.of() : List.of(enemies.get(0).split("\\|"));
    }

    /** Every name that may fight in this test. */
    List<String> names() {
        return enemies.stream().flatMap(names -> Arrays.stream(names.split("\\|"))).toList();
    }

    /** The numbers of {@code start}, or an empty array. */
    float[] place() {
        String[] parts = start.replace("placed ", "").split(" ");
        if (parts.length < 3) {
            return new float[0];
        }
        float[] out = new float[parts.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = Float.parseFloat(parts[i]);
        }
        return out;
    }

    static List<ClientScenario> read(Path file) throws IOException {
        return Files.readAllLines(file).stream().skip(1).filter(line -> !line.isBlank()).map(ClientScenario::parse).toList();
    }

    static ClientScenario parse(String line) {
        String[] c = line.split(";", -1);
        if (c.length < 16 || c.length > 20) {
            throw new IllegalArgumentException("16 to 20 columns expected: " + line);
        }
        String[] contact = c[7].split(" ");
        String[] follows = c.length < 20 || c[19].isEmpty() ? new String[] {"0", "0"} : c[19].split("-");
        return new ClientScenario(c[0], c[1], c[2], c[3], c[4].isEmpty() ? List.of() : Arrays.asList(c[4].split("/")),
                number(c[5]), number(c[6]), Contact.valueOf(contact[0].toUpperCase()),
                contact.length > 1 ? number(contact[1]) : FIRST_CONTACT_SECONDS, number(c[8]), number(c[9]),
                amounts(c[10]), amounts(c[11]), number(c[12].split(" ")[0]), c[12].endsWith(" always"),
                c[12].contains(" on ") ? c[12].substring(c[12].indexOf(" on ") + 4) : "", c[13].equals("yes"), c[14].equals("yes"), c[15],
                c.length < 17 || c[16].isEmpty() ? List.of() : Arrays.asList(c[16].split("/")),
                c.length < 18 ? "" : c[17], c.length < 19 ? List.of() : points(c[18]),
                number(follows[0]), number(follows[1]));
    }

    /** {@code -74.5 -830/-73.5 -820} */
    private static List<float[]> points(String text) {
        return Arrays.stream(text.split("/")).filter(p -> !p.isEmpty()).map(p -> p.split(" "))
                .map(p -> new float[] {Float.parseFloat(p[0]), Float.parseFloat(p[1])}).toList();
    }

    private static int number(String text) {
        return text.isEmpty() ? 0 : Integer.parseInt(text);
    }

    /** {@code 133*4/116*1} */
    private static Map<Integer, Integer> amounts(String text) {
        Map<Integer, Integer> out = new LinkedHashMap<>();
        for (String part : text.isEmpty() ? new String[0] : text.split("/")) {
            String[] pair = part.split("\\*");
            out.put(Integer.parseInt(pair[0]), Integer.parseInt(pair[1]));
        }
        return out;
    }
}
