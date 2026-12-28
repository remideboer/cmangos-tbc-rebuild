package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-939: the name of a family is in column 8 of CreatureFamily.dbc (DBCfmt.h CreatureFamilyfmt). */
class PetFamilyNameTest {
    private static final int CAT = 2;
    private static final int WDBC = 0x43424457;

    @Test
    void theNameOfAFamilyComesFromTheClientTable(@TempDir Path data) throws IOException {
        Path dbc = Files.createDirectory(data.resolve("dbc"));
        int[] cat = new int[26];
        cat[0] = CAT;
        cat[8] = 1;
        Files.write(dbc.resolve("CreatureFamily.dbc"), table(cat, "\0Cat\0"));
        Files.write(dbc.resolve("SkillLineAbility.dbc"), table(new int[15], "\0"));
        PetCare care = new PetCare();
        Creature tiger = new Creature();
        tiger.name = "Young Stranglethorn Tiger";

        assertEquals(tiger.name, care.firstName(tiger(CAT), tiger), "before the table is there");
        care.load(data);
        assertEquals("Cat", care.firstName(tiger(CAT), tiger));
        assertEquals(tiger.name, care.firstName(tiger(CAT + 1), tiger), "an unknown family");
        assertEquals(tiger.name, care.firstName(null, tiger));
        tiger.name = null;
        assertEquals("", care.firstName(null, tiger));
    }

    private static CreatureTemplate tiger(int family) {
        return new CreatureTemplate(681, "Young Stranglethorn Tiger", 1, 7, 40, 30, 0, "", "", 0,
                "", "", 0, 0, 0, 1, 1, family, 0, 0, 1f, 1f, 0);
    }

    private static byte[] table(int[] row, String strings) {
        byte[] text = strings.getBytes(StandardCharsets.UTF_8);
        ByteBuffer b = ByteBuffer.allocate(20 + row.length * 4 + text.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(WDBC).putInt(1).putInt(row.length).putInt(row.length * 4).putInt(text.length);
        for (int field : row) {
            b.putInt(field);
        }
        return b.put(text).array();
    }
}
