package com.darkwastes.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * The shape of a Dark Wastes world: the haven circle, the rim mountains, the rock plain,
 * the dry riverbeds and the cyclops caverns. Everything is a pure function of the seed and
 * the haven center. Tune the world by editing the constants below.
 */
public final class Layout {
    /** Average radius of the normal Minecraft / Terralith circle. */
    public static final double HAVEN_RADIUS = 500;
    /** How far the edge wanders in and out. */
    public static final double EDGE_WOBBLE = 45;
    /** Horizontal distance from the circle edge to the top of the mountains. */
    public static final double RIM_WIDTH = 200;
    /** Between these distances past the edge, natural terrain fades out. */
    public static final double BLEND_START = 100;
    public static final double BLEND_END = 200;
    /** Distance past the edge where the wasteland biomes take over. */
    public static final double BIOME_EDGE = 60;
    /** Average height of the rock plain. */
    public static final double PLATEAU_Y = 136;
    /** Number of gentle routes up the mountains. */
    public static final int PASSES = 7;
    /** One cavern at most per square of this size. */
    public static final int CAVERN_CELL = 1100;
    /** Chance that a square has a cavern. */
    public static final double CAVERN_CHANCE = 0.6;

    /** The ramp runs this far past its nominal top so it always breaks the surface. */
    public static final double TUNNEL_OVERSHOOT = 1.35;

    private static final int CACHE_SIZE = 4096;

    private final long seed;
    private final int centerX, centerZ;
    private final ThreadLocal<Column[]> cache = ThreadLocal.withInitial(() -> new Column[CACHE_SIZE]);

    public Layout(long seed, int centerX, int centerZ) {
        this.seed = seed;
        this.centerX = centerX;
        this.centerZ = centerZ;
    }

    public long seed() { return seed; }
    public int centerX() { return centerX; }
    public int centerZ() { return centerZ; }

    /** Everything about one x/z column. */
    public static final class Column {
        public final int x, z;
        /** Blocks past the haven edge. Zero or less means inside the haven. */
        public final double edge;
        /** Height of the wasteland rock: blocks below this are solid. */
        public final double height;
        /** 0 outside riverbeds, up to 1 in the middle of one. */
        public final double river;
        /** 0 for gray rock, 1 for mesa. */
        public final double mesa;
        /** Carved air spans [lo, hi) for the cavern dome and its entrance tunnel. */
        public final int domeLo, domeHi, tunnelLo, tunnelHi;

        Column(int x, int z, double edge, double height, double river, double mesa, int[] carve) {
            this.x = x;
            this.z = z;
            this.edge = edge;
            this.height = height;
            this.river = river;
            this.mesa = mesa;
            this.domeLo = carve[0];
            this.domeHi = carve[1];
            this.tunnelLo = carve[2];
            this.tunnelHi = carve[3];
        }

        public boolean carved(int y) {
            return (y >= domeLo && y < domeHi) || (y >= tunnelLo && y < tunnelHi);
        }

        /** True when the entrance tunnel breaks or nearly breaks the surface here. */
        public boolean openToSky() {
            return tunnelHi > tunnelLo && tunnelHi >= height - 2 && tunnelLo < height;
        }
    }

    /** A cavern, its entrance and the things placed inside it. */
    public record Cavern(int x, int z, double radiusX, double radiusZ, double height, int floorY,
                         double entranceAngle, double tunnelStart, double tunnelEnd, double tunnelTopY,
                         List<int[]> cyclops, List<int[]> chests, int[] campfire) {}

    public static double clamp(double v, double lo, double hi) {
        return v < lo ? lo : Math.min(v, hi);
    }

    public static double smooth(double t) {
        t = clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static double lerp(double t, double a, double b) {
        return a + (b - a) * t;
    }

    /** Signed distance past the wobbly haven edge. */
    public double edgeDistance(double x, double z) {
        double dx = x - centerX, dz = z - centerZ;
        double r = Math.sqrt(dx * dx + dz * dz);
        double cos = r < 1e-6 ? 1 : dx / r, sin = r < 1e-6 ? 0 : dz / r;
        double wobble = clamp(Noise.fbm(seed, cos * 2.7, sin * 2.7, 11) * 1.8, -1, 1) * EDGE_WOBBLE;
        double detail = Noise.perlin(seed, x / 38.0, z / 38.0, 15) * 7;
        return r - (HAVEN_RADIUS + wobble + detail);
    }

    private double mesaAt(double x, double z) {
        return smooth((Noise.fbm(seed, x / 330.0, z / 330.0, 21) - 0.12) / 0.14);
    }

    /** 0 away from a pass, 1 in the middle of one. */
    private double passAt(double x, double z, double edge) {
        double dx = x - centerX, dz = z - centerZ;
        double r = Math.max(1, Math.sqrt(dx * dx + dz * dz));
        double angle = Math.atan2(dz, dx);
        double best = Double.MAX_VALUE;
        for (int i = 0; i < PASSES; i++) {
            double base = (i + 0.2 + 0.6 * Noise.unit(seed, i, 0, 31)) * Math.PI * 2 / PASSES;
            double bend = Noise.perlin(seed, edge / 70.0, i * 7.3, 33) * 0.045;
            double diff = Math.abs(Math.IEEEremainder(angle - base - bend, Math.PI * 2));
            best = Math.min(best, diff * r);
        }
        return 1 - smooth((best - 10) / 35);
    }

    private double plateauHeight(double x, double z, double edge) {
        double h = PLATEAU_Y
                + Noise.fbm(seed, x / 190.0, z / 190.0, 41) * 6
                + Noise.perlin(seed, x / 33.0, z / 33.0, 45) * 1.5;
        double outcrop = smooth((Noise.fbm(seed, x / 75.0, z / 75.0, 47) - 0.32) / 0.25);
        return h + outcrop * 9 * smooth((edge - RIM_WIDTH) / 60);
    }

    private double riverStrength(double x, double z) {
        double wx = x + Noise.perlin(seed, x / 90.0, z / 90.0, 51) * 28;
        double wz = z + Noise.perlin(seed, x / 90.0, z / 90.0, 52) * 28;
        double n = Math.abs(Noise.fbm(seed, wx / 360.0, wz / 360.0, 53));
        double width = 0.032;
        return n >= width ? 0 : 1 - (n / width) * (n / width);
    }

    private Column compute(int x, int z) {
        double edge = edgeDistance(x, z);
        if (edge <= 0) {
            return new Column(x, z, edge, -64, 0, 0, new int[4]);
        }
        double mesa = mesaAt(x, z);
        double top = plateauHeight(x, z, edge);
        double t = clamp(edge / RIM_WIDTH, 0, 1);
        double height = top;
        if (t < 1) {
            double pass = passAt(x, z, edge);
            double profile = lerp(pass, 0.4 * t + 0.6 * smooth(t), t);
            double crags = (1 - Math.abs(Noise.fbm(seed, x / 55.0, z / 55.0, 61)) * 2.2) * 15
                    + Noise.perlin(seed, x / 17.0, z / 17.0, 65) * 3;
            height = lerp(profile, 52, top) + crags * Math.sin(Math.PI * t) * (1 - 0.95 * pass);
            double step = 7;
            double scaled = height / step;
            double terrace = (Math.floor(scaled) + smooth((scaled - Math.floor(scaled) - 0.55) / 0.45)) * step;
            height = lerp(mesa * (1 - pass) * Math.sin(Math.PI * t), height, terrace);
        }
        double river = riverStrength(x, z) * smooth((edge - RIM_WIDTH - 10) / 60);
        if (river > 0) {
            double depth = 3 + 5 * clamp(0.5 + Noise.perlin(seed, x / 240.0, z / 240.0, 55), 0, 1);
            height -= depth * Math.pow(river, 0.7);
        }
        return new Column(x, z, edge, height, river, mesa, carveAt(x, z));
    }

    public Column column(int x, int z) {
        Column[] local = cache.get();
        int slot = (int) (Noise.hash(0, x, z, 0) & (CACHE_SIZE - 1));
        Column c = local[slot];
        if (c == null || c.x != x || c.z != z) {
            c = compute(x, z);
            local[slot] = c;
        }
        return c;
    }

    /** How much of the natural terrain has been replaced: 0 keeps it, 1 is pure wasteland. */
    public static double replaceWeight(double edge) {
        return smooth((edge - BLEND_START) / (BLEND_END - BLEND_START));
    }

    /** Wasteland rock density; positive is solid. */
    public static double rockDensity(Column c, int y) {
        if (c.carved(y)) return -1;
        return clamp((c.height - y) / 8.0, -1, 1);
    }

    /**
     * Final terrain density: natural terrain inside the haven, rock rising out of it across the rim,
     * and pure rock beyond. {@code original} is only evaluated where it still matters.
     */
    public static double combine(Column c, double rock, DoubleSupplier original) {
        if (c.edge <= 0) return original.getAsDouble();
        double weight = replaceWeight(c.edge);
        if (weight >= 1) return rock;
        double natural = original.getAsDouble();
        return lerp(weight, Math.max(natural, rock), rock);
    }

    /** Cavern owned by the grid square containing (x, z), or null. */
    public Cavern cavernInCell(int x, int z) {
        int i = Math.floorDiv(x - centerX, CAVERN_CELL), j = Math.floorDiv(z - centerZ, CAVERN_CELL);
        if (Noise.unit(seed, i, j, 71) >= CAVERN_CHANCE) return null;
        int margin = 250, room = CAVERN_CELL - margin * 2;
        int cx = centerX + i * CAVERN_CELL + margin + (int) (Noise.unit(seed, i, j, 72) * room);
        int cz = centerZ + j * CAVERN_CELL + margin + (int) (Noise.unit(seed, i, j, 73) * room);
        // Keep the whole cavern and its tunnel clear of the mountains.
        if (edgeDistance(cx, cz) < RIM_WIDTH + 240) return null;
        double rx = 30 + Noise.unit(seed, i, j, 74) * 20;
        double rz = 30 + Noise.unit(seed, i, j, 75) * 20;
        double h = 25 + Noise.unit(seed, i, j, 76) * 15;
        int floor = (int) (PLATEAU_Y - 16 - h - Noise.unit(seed, i, j, 77) * 8);
        double angle = Noise.unit(seed, i, j, 78) * Math.PI * 2;
        double cos = Math.cos(angle), sin = Math.sin(angle);
        // The ramp starts just inside the dome wall, level with the floor.
        double wall = 1 / Math.sqrt(cos * cos / (rx * rx) + sin * sin / (rz * rz));
        double start = wall * 0.6;
        double topY = PLATEAU_Y + 2;
        double end = start + (topY - floor) / 0.55;
        List<int[]> cyclops = new ArrayList<>();
        cyclops.add(new int[] {cx, cz});
        if (Noise.unit(seed, i, j, 79) < 0.4) {
            cyclops.add(new int[] {cx - (int) (sin * rx * 0.4), cz + (int) (cos * rz * 0.4)});
        }
        List<int[]> chests = List.of(
                new int[] {cx - (int) (cos * rx * 0.62), cz - (int) (sin * rz * 0.62)},
                new int[] {cx - (int) (cos * rx * 0.45 - sin * 8), cz - (int) (sin * rz * 0.45 + cos * 8)});
        int[] fire = {cx - (int) (cos * rx * 0.3 + sin * 6), cz - (int) (sin * rz * 0.3 - cos * 6)};
        return new Cavern(cx, cz, rx, rz, h, floor, angle, start, end, topY, cyclops, chests, fire);
    }

    private int[] carveAt(int x, int z) {
        int[] out = new int[4];
        Cavern cv = cavernInCell(x, z);
        if (cv == null) return out;
        double dx = x - cv.x(), dz = z - cv.z();
        double rough = 1 + Noise.fbm(seed, x / 19.0, z / 19.0, 81) * 0.22;
        double q = Math.sqrt(dx * dx / (cv.radiusX() * cv.radiusX()) + dz * dz / (cv.radiusZ() * cv.radiusZ())) / rough;
        if (q < 1) {
            double dome = Math.sqrt(1 - q * q);
            double bumps = Noise.perlin(seed, x / 9.0, z / 9.0, 85);
            out[0] = cv.floorY() + (int) Math.round(Math.max(0, bumps) * 1.5 + smooth((q - 0.8) / 0.2) * 4);
            out[1] = Math.min((int) (PLATEAU_Y - 14), cv.floorY() + (int) Math.round(cv.height() * dome + bumps * 2) + 3);
        }
        double cos = Math.cos(cv.entranceAngle()), sin = Math.sin(cv.entranceAngle());
        double along = dx * cos + dz * sin, across = Math.abs(-dx * sin + dz * cos);
        double t = (along - cv.tunnelStart()) / (cv.tunnelEnd() - cv.tunnelStart());
        double half = 6.5 + Noise.perlin(seed, x / 11.0, z / 11.0, 87) * 1.5;
        if (t >= 0 && t <= TUNNEL_OVERSHOOT && across < half) {
            double floor = lerp(t, cv.floorY(), cv.tunnelTopY());
            double side = across / half;
            out[2] = (int) Math.floor(floor);
            out[3] = (int) Math.floor(floor + 11 * Math.sqrt(1 - 0.6 * side * side));
            // Where the ramp crosses the dome it stays solid underneath, so there is no drop.
            if (out[1] > out[0]) out[0] = Math.max(out[0], out[2]);
        }
        return out;
    }
}
