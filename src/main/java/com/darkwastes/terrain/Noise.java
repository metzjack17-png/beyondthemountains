package com.darkwastes.terrain;

/** Seeded 2D gradient noise. Pure Java, safe to call from many threads. */
public final class Noise {
    private Noise() {}

    public static long hash(long seed, int x, int z, int salt) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xC2B2AE3D27D4EB4FL) ^ (salt * 0x165667B19E3779F9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return h ^ (h >>> 31);
    }

    /** Uniform value in [0, 1). */
    public static double unit(long seed, int x, int z, int salt) {
        return (hash(seed, x, z, salt) >>> 11) * 0x1.0p-53;
    }

    private static double grad(long seed, int ix, int iz, int salt, double dx, double dz) {
        double angle = unit(seed, ix, iz, salt) * Math.PI * 2.0;
        return Math.cos(angle) * dx + Math.sin(angle) * dz;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    /** Roughly in [-1, 1]. */
    public static double perlin(long seed, double x, double z, int salt) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = x - x0, fz = z - z0;
        double a = grad(seed, x0, z0, salt, fx, fz);
        double b = grad(seed, x0 + 1, z0, salt, fx - 1, fz);
        double c = grad(seed, x0, z0 + 1, salt, fx, fz - 1);
        double d = grad(seed, x0 + 1, z0 + 1, salt, fx - 1, fz - 1);
        double u = fade(fx), v = fade(fz);
        double top = a + (b - a) * u, bottom = c + (d - c) * u;
        return (top + (bottom - top) * v) * 1.41421356;
    }

    /** Two octaves of detail on top of the base shape. */
    public static double fbm(long seed, double x, double z, int salt) {
        return (perlin(seed, x, z, salt)
                + 0.5 * perlin(seed, x * 2.03, z * 2.03, salt + 1)
                + 0.25 * perlin(seed, x * 4.11, z * 4.11, salt + 2)) / 1.75;
    }
}
