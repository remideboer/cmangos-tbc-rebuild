package org.tbc.world.vmap;

import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

/** A height ray through a deep tile must miss instead of walking off the 64-node stack. */
class BihTest {
    @Test
    void intersectRayWhenTraversalStackIsFullShouldMissInsteadOfThrowing() {
        int nodes = 65;
        int[] tree = new int[nodes * 3];
        for (int i = 0; i < nodes; i++) {
            int n = i * 3;
            tree[n] = (2 << 30) | n;
        }
        Bih bih = new Bih(new float[]{-1f, -1f, -1f}, new float[]{1f, 1f, 1f}, tree, new int[0]);
        float[] maxDist = {10f};
        boolean[] hit = {false};
        bih.intersectRay(Ray.of(0f, 0f, 0f, 0f, 0f, -1f), (ray, entry, dist) -> {
            hit[0] = true;
            return true;
        }, maxDist);
        assertFalse(hit[0]);
    }
}
