package org.tbc.content.mpq;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Strips an 8606 M2 to the parts drawn with the skin of the creature, so a pack animal loses its load.
 * Vertices, bones, animations and attachment points stay where they are: only the draw list of each view gets shorter.
 */
public final class SkinOnlyModel {
    private static final int MAGIC = 0x3032444D; // MD20
    private static final int VIEWS = 19 * 4;
    private static final int TEXTURES = 23 * 4;
    private static final int TEXTURE_LOOKUP = 37 * 4;
    private static final int VIEW_SIZE = 44;
    private static final int VIEW_BATCHES = 32;
    private static final int BATCH_SIZE = 24;
    private static final int BATCH_TEXTURE = 16;
    private static final int TEXTURE_SIZE = 16;
    /** Texture type of the first skin in CreatureDisplayInfo. */
    private static final int CREATURE_SKIN = 11;

    private SkinOnlyModel() {}

    public static byte[] of(byte[] model) throws IOException {
        byte[] out = model.clone();
        ByteBuffer m2 = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN);
        try {
            if (m2.getInt(0) != MAGIC) {
                throw new IOException("not an M2 model");
            }
            int views = m2.getInt(VIEWS);
            for (int i = 0; i < views; i++) {
                strip(m2, m2.getInt(VIEWS + 4) + i * VIEW_SIZE);
            }
        } catch (IndexOutOfBoundsException e) {
            throw new IOException("damaged M2 model", e);
        }
        return out;
    }

    private static void strip(ByteBuffer m2, int view) throws IOException {
        int count = m2.getInt(view + VIEW_BATCHES);
        int batches = m2.getInt(view + VIEW_BATCHES + 4);
        int kept = 0;
        for (int i = 0; i < count; i++) {
            int batch = batches + i * BATCH_SIZE;
            if (textureType(m2, m2.getShort(batch + BATCH_TEXTURE) & 0xFFFF) == CREATURE_SKIN) {
                m2.put(batches + kept++ * BATCH_SIZE, m2.array(), batch, BATCH_SIZE);
            }
        }
        if (kept == 0) {
            throw new IOException("no part of the model has the skin of the creature");
        }
        m2.putInt(view + VIEW_BATCHES, kept);
    }

    private static int textureType(ByteBuffer m2, int lookup) {
        int texture = m2.getShort(m2.getInt(TEXTURE_LOOKUP + 4) + lookup * 2) & 0xFFFF;
        return m2.getInt(m2.getInt(TEXTURES + 4) + texture * TEXTURE_SIZE);
    }
}
