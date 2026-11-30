package com.darkwastes.terrain;

/** Paints the rock and adds riverbeds, moss patches, spikes and cavern litter, one chunk at a time. */
public final class Decorator {
    private final Layout layout;
    private final long seed;

    public Decorator(Layout layout) {
        this.layout = layout;
        this.seed = layout.seed();
    }

    /** Spike size class: grid spacing, chance, height range and base radius range. */
    public record SpikeSize(String name, int cell, double chance, int minHeight, int maxHeight,
                            double minRadius, double maxRadius, int salt) {}

    public static final SpikeSize SMALL = new SpikeSize("small", 18, 0.38, 3, 6, 1.0, 1.8, 100);
    public static final SpikeSize MEDIUM = new SpikeSize("medium", 40, 0.38, 8, 15, 2.0, 3.2, 120);
    public static final SpikeSize LARGE = new SpikeSize("large", 88, 0.38, 18, 35, 3.8, 6.0, 140);
    private static final SpikeSize[] SIZES = {LARGE, MEDIUM, SMALL};

    public static final int MOSS_CELL = 64;
    public static final double MOSS_CHANCE = 0.12;
    public static final double MOSS_CHANCE_RIVERBED = 0.4;

    private static final Mat[] BANDS = {
            Mat.TERRACOTTA, Mat.TERRACOTTA, Mat.ORANGE_TERRACOTTA, Mat.TERRACOTTA, Mat.BROWN_TERRACOTTA,
            Mat.RED_TERRACOTTA, Mat.RED_TERRACOTTA, Mat.ORANGE_TERRACOTTA, Mat.YELLOW_TERRACOTTA,
            Mat.TERRACOTTA, Mat.WHITE_TERRACOTTA, Mat.BROWN_TERRACOTTA, Mat.RED_SANDSTONE};

    public void decorate(int chunkX, int chunkZ, Canvas canvas) {
        int minX = chunkX << 4, minZ = chunkZ << 4;
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                paint(x, z, canvas);
            }
        }
        moss(minX, minZ, canvas);
        for (SpikeSize size : SIZES) spikes(size, minX, minZ, canvas);
        cavernLitter(minX, minZ, canvas);
    }

    /** True when the wasteland rock, not natural terrain, forms the surface here. */
    private boolean isWasteSurface(Layout.Column c, int surface) {
        return c.edge > 0 && (c.edge >= Layout.BLEND_END || surface <= c.height + 1.5);
    }

    private Mat band(int x, int y, int z) {
        int wobble = (int) Math.round(Noise.perlin(seed, x / 120.0, z / 120.0, 91) * 3);
        return BANDS[Math.floorMod((y + wobble) / 2, BANDS.length)];
    }

    private Mat rock(int x, int y, int z) {
        double a = Noise.fbm(seed, (x + y * 0.7) / 27.0, (z - y * 0.4) / 27.0, 93);
        if (a > 0.26) return Mat.ANDESITE;
        if (a < -0.27) return Mat.TUFF;
        double b = Noise.perlin(seed, x / 9.0, (z + y) / 9.0, 97);
        if (b > 0.48) return Mat.COBBLESTONE;
        if (b < -0.55) return Mat.GRAVEL;
        return Mat.STONE;
    }

    private boolean isMesa(Layout.Column c, int x, int z) {
        return c.mesa > 0.5 + Noise.perlin(seed, x / 7.0, z / 7.0, 95) * 0.3;
    }

    private void paint(int x, int z, Canvas canvas) {
        Layout.Column c = layout.column(x, z);
        if (c.edge <= 0) return;
        int top = canvas.surfaceY(x, z);
        if (!isWasteSurface(c, top)) return;
        boolean mesa = isMesa(c, x, z);
        boolean riverbed = c.river > 0.2;
        // Mesa bands run deep so cliffs and trenches show them.
        int depth = mesa ? 30 : 5;
        for (int y = top; y > top - depth; y--) {
            if (!canvas.isGround(x, y, z)) continue;
            Mat mat;
            if (riverbed && y > top - 3) {
                double n = Noise.fbm(seed, x / 11.0, z / 11.0, 99);
                if (n > 0.16) mat = Mat.CLAY;
                else if (n < -0.12) mat = mesa ? Mat.RED_SAND : Mat.GRAVEL;
                else mat = Mat.COARSE_DIRT;
                // Loose blocks need support.
                if ((mat == Mat.GRAVEL || mat == Mat.RED_SAND) && !canvas.isGround(x, y - 1, z)) mat = Mat.COARSE_DIRT;
            } else if (mesa) {
                mat = band(x, y, z);
            } else {
                mat = rock(x, y, z);
                if (mat == Mat.GRAVEL && !canvas.isGround(x, y - 1, z)) mat = Mat.COBBLESTONE;
            }
            canvas.set(x, y, z, mat);
        }
    }

    private void moss(int minX, int minZ, Canvas canvas) {
        int reach = 8;
        for (int i = Math.floorDiv(minX - reach, MOSS_CELL); i <= Math.floorDiv(minX + 15 + reach, MOSS_CELL); i++) {
            for (int j = Math.floorDiv(minZ - reach, MOSS_CELL); j <= Math.floorDiv(minZ + 15 + reach, MOSS_CELL); j++) {
                int px = i * MOSS_CELL + 8 + (int) (Noise.unit(seed, i, j, 161) * (MOSS_CELL - 16));
                int pz = j * MOSS_CELL + 8 + (int) (Noise.unit(seed, i, j, 162) * (MOSS_CELL - 16));
                Layout.Column center = layout.column(px, pz);
                if (center.edge < Layout.BLEND_END) continue;
                double chance = center.river > 0.2 ? MOSS_CHANCE_RIVERBED : MOSS_CHANCE;
                if (Noise.unit(seed, i, j, 163) >= chance) continue;
                double radius = 3 + Noise.unit(seed, i, j, 164) * 3.5;
                for (int x = Math.max(minX, px - reach); x <= Math.min(minX + 15, px + reach); x++) {
                    for (int z = Math.max(minZ, pz - reach); z <= Math.min(minZ + 15, pz + reach); z++) {
                        double d = Math.hypot(x - px, z - pz) + Noise.perlin(seed, x / 3.5, z / 3.5, 165) * 1.8;
                        if (d > radius || layout.column(x, z).openToSky()) continue;
                        int y = canvas.surfaceY(x, z);
                        if (!canvas.isGround(x, y, z) || !canvas.isAir(x, y + 1, z)) continue;
                        double pick = Noise.unit(seed, x, z, 166);
                        if (pick < 0.14) {
                            // Podzol lets mushrooms survive in daylight.
                            canvas.set(x, y, z, Mat.PODZOL);
                            canvas.set(x, y + 1, z, pick < 0.09 ? Mat.BROWN_MUSHROOM : Mat.RED_MUSHROOM);
                        } else {
                            canvas.set(x, y, z, Mat.MOSS_BLOCK);
                            if (pick > 0.82) canvas.set(x, y + 1, z, Mat.MOSS_CARPET);
                        }
                    }
                }
            }
        }
    }

    private void spikes(SpikeSize size, int minX, int minZ, Canvas canvas) {
        int cell = size.cell();
        int reach = (int) Math.ceil(size.maxRadius() + size.maxHeight() * 0.18) + 1;
        for (int i = Math.floorDiv(minX - reach, cell); i <= Math.floorDiv(minX + 15 + reach, cell); i++) {
            for (int j = Math.floorDiv(minZ - reach, cell); j <= Math.floorDiv(minZ + 15 + reach, cell); j++) {
                int s = size.salt();
                if (Noise.unit(seed, i, j, s) >= size.chance()) continue;
                int px = i * cell + (int) (Noise.unit(seed, i, j, s + 1) * cell);
                int pz = j * cell + (int) (Noise.unit(seed, i, j, s + 2) * cell);
                Layout.Column center = layout.column(px, pz);
                if (center.edge < Layout.BLEND_END + 12 || blocksEntrance(px, pz, reach)) continue;
                int height = size.minHeight()
                        + (int) (Noise.unit(seed, i, j, s + 3) * (size.maxHeight() - size.minHeight() + 1));
                double radius = size.minRadius() + Noise.unit(seed, i, j, s + 4) * (size.maxRadius() - size.minRadius());
                double leanAngle = Noise.unit(seed, i, j, s + 5) * Math.PI * 2;
                double lean = Noise.unit(seed, i, j, s + 6) * 0.16;
                int base = (int) Math.floor(center.height) - 1;
                for (int x = Math.max(minX, px - reach); x <= Math.min(minX + 15, px + reach); x++) {
                    for (int z = Math.max(minZ, pz - reach); z <= Math.min(minZ + 15, pz + reach); z++) {
                        int ground = canvas.surfaceY(x, z);
                        for (int dy = -4; dy <= height; dy++) {
                            double up = Math.max(0, dy) / (double) height;
                            double r = radius * Math.pow(1 - up, 0.9) + 0.35
                                    + Noise.perlin(seed, (x + dy) / 2.6, (z - dy) / 2.6, s + 7) * 0.35;
                            double cx = px + Math.cos(leanAngle) * lean * Math.max(0, dy);
                            double cz = pz + Math.sin(leanAngle) * lean * Math.max(0, dy);
                            if (Math.hypot(x - cx, z - cz) > r) continue;
                            int y = base + dy;
                            // Fill any gap down to the ground so nothing floats at the foot of a slope.
                            if (dy <= 0) {
                                for (int fill = Math.max(ground + 1, y - 8); fill < y; fill++) place(canvas, center, x, fill, z);
                            }
                            place(canvas, center, x, y, z);
                        }
                    }
                }
            }
        }
    }

    private void place(Canvas canvas, Layout.Column center, int x, int y, int z) {
        if (!canvas.isAir(x, y, z) || layout.column(x, z).carved(y)) return;
        Mat mat = center.mesa > 0.5 ? band(x, y, z) : rock(x, y, z);
        if (mat == Mat.GRAVEL) mat = Mat.COBBLESTONE;
        canvas.set(x, y, z, mat);
    }

    private boolean blocksEntrance(int x, int z, int reach) {
        for (int dx = -reach; dx <= reach; dx += Math.max(1, reach / 2)) {
            for (int dz = -reach; dz <= reach; dz += Math.max(1, reach / 2)) {
                if (layout.column(x + dx, z + dz).openToSky()) return true;
            }
        }
        return false;
    }

    private void cavernLitter(int minX, int minZ, Canvas canvas) {
        for (int x = minX; x < minX + 16; x++) {
            for (int z = minZ; z < minZ + 16; z++) {
                Layout.Column c = layout.column(x, z);
                if (c.domeHi <= c.domeLo) continue;
                int floor = c.domeLo - 1;
                if (!canvas.isGround(x, floor, z) || !canvas.isAir(x, floor + 1, z)) continue;
                double pick = Noise.unit(seed, x, z, 181);
                if (pick < 0.012) {
                    canvas.set(x, floor + 1, z, Mat.BONE_BLOCK);
                    if (pick < 0.004 && canvas.isAir(x, floor + 2, z)) canvas.set(x, floor + 2, z, Mat.BONE_BLOCK);
                } else if (Noise.perlin(seed, x / 8.0, z / 8.0, 183) > 0.25) {
                    canvas.set(x, floor, z, pick < 0.5 ? Mat.COBBLESTONE : Mat.GRAVEL);
                    if (pick >= 0.5 && !canvas.isGround(x, floor - 1, z)) canvas.set(x, floor, z, Mat.COBBLESTONE);
                }
            }
        }
    }
}
