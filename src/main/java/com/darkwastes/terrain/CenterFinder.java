package com.darkwastes.terrain;

import java.util.function.ToDoubleBiFunction;

/** Picks a haven center that is mostly dry land, as close to 0,0 as possible. */
public final class CenterFinder {
    private CenterFinder() {}

    /** Vanilla treats continentalness above about -0.11 as inland. */
    private static final double LAND = -0.11;

    public static int[] find(ToDoubleBiFunction<Integer, Integer> continentalness) {
        int[] best = {0, 0};
        double bestScore = -1;
        for (int ring = 0; ring <= 16; ring++) {
            for (int i = -ring; i <= ring; i++) {
                for (int j = -ring; j <= ring; j++) {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring) continue;
                    int x = i * 256, z = j * 256;
                    double score = landShare(continentalness, x, z);
                    if (score > bestScore) {
                        bestScore = score;
                        best = new int[] {x, z};
                    }
                }
            }
            if (bestScore >= 0.96) break;
        }
        return best;
    }

    /** Share of sample points that are land. The very middle must be land to count at all. */
    public static double landShare(ToDoubleBiFunction<Integer, Integer> continentalness, int cx, int cz) {
        if (continentalness.applyAsDouble(cx, cz) <= LAND) return 0;
        int land = 0, total = 0;
        for (int dx = -480; dx <= 480; dx += 64) {
            for (int dz = -480; dz <= 480; dz += 64) {
                if (dx * dx + dz * dz > 500 * 500) continue;
                total++;
                if (continentalness.applyAsDouble(cx + dx, cz + dz) > LAND) land++;
            }
        }
        return (double) land / total;
    }
}
