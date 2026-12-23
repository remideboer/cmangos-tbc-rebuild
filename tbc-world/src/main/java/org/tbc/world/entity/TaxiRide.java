package org.tbc.world.entity;

import java.util.ArrayList;
import java.util.List;

/** A flight under way: the curve the client also draws through the points, and how far along it the player is. */
public final class TaxiRide {
    /** MoveSpline::SetFly with TAXI_FLIGHT_SPEED, yards per second. */
    private static final double SPEED = 32.0;
    /** Spline.cpp STEPS_PER_SEGMENT: the length of a curve is that of three chords. */
    private static final int STEPS = 3;

    /** Points after the start; the client gets these. */
    public final List<float[]> points;
    public final int durationMs;
    /** TaxiNodes.dbc id where the flight ends. */
    public final int destination;
    public int elapsedMs;
    public int revealInMs;
    private final List<float[]> curve = new ArrayList<>();
    private final double[] reached;

    /** @param all the place of the player, then at least one point of the route */
    public TaxiRide(List<float[]> all, int destination) {
        this.points = List.copyOf(all.subList(1, all.size()));
        this.destination = destination;
        curve.add(all.get(0));
        for (int i = 0; i + 1 < all.size(); i++) {
            float[] a = i == 0 ? mirrored(all.get(0), all.get(1)) : all.get(i - 1);
            float[] d = all.get(Math.min(i + 2, all.size() - 1));
            for (int s = 1; s <= STEPS; s++) {
                curve.add(catmullRom(a, all.get(i), all.get(i + 1), d, (float) s / STEPS));
            }
        }
        reached = new double[curve.size()];
        for (int i = 1; i < reached.length; i++) {
            float[] p = curve.get(i - 1);
            float[] q = curve.get(i);
            reached[i] = reached[i - 1] + Math.sqrt(square(q[0] - p[0]) + square(q[1] - p[1]) + square(q[2] - p[2]));
        }
        durationMs = Math.max(1, (int) (reached[reached.length - 1] / SPEED * 1000));
    }

    public boolean over() {
        return elapsedMs >= durationMs;
    }

    /** x, y, z and heading now. */
    public float[] place() {
        double gone = Math.min(1.0, (double) elapsedMs / durationMs) * reached[reached.length - 1];
        int i = 1;
        while (i < reached.length - 1 && reached[i] < gone) {
            i++;
        }
        float[] p = curve.get(i - 1);
        float[] q = curve.get(i);
        double part = reached[i] - reached[i - 1];
        float t = part <= 0 ? 1f : (float) ((gone - reached[i - 1]) / part);
        double o = Math.atan2(q[1] - p[1], q[0] - p[0]);
        return new float[] {p[0] + (q[0] - p[0]) * t, p[1] + (q[1] - p[1]) * t, p[2] + (q[2] - p[2]) * t,
                (float) (o < 0 ? o + 2 * Math.PI : o)};
    }

    private static float[] mirrored(float[] a, float[] b) {
        return new float[] {2 * a[0] - b[0], 2 * a[1] - b[1], 2 * a[2] - b[2]};
    }

    private static float[] catmullRom(float[] a, float[] b, float[] c, float[] d, float t) {
        float[] out = new float[3];
        for (int i = 0; i < 3; i++) {
            out[i] = 0.5f * (2 * b[i] + (c[i] - a[i]) * t + (2 * a[i] - 5 * b[i] + 4 * c[i] - d[i]) * t * t
                    + (3 * b[i] - a[i] - 3 * c[i] + d[i]) * t * t * t);
        }
        return out;
    }

    private static double square(double v) {
        return v * v;
    }
}
