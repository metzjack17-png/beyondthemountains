package com.darkwastes.terrain;

/** The world as the decorator sees it. Only columns of the chunk being decorated are touched. */
public interface Canvas {
    /** Y of the highest solid ground block, ignoring plants and trees. */
    int surfaceY(int x, int z);

    /** Solid ground that may be repainted (not air, fluid, bedrock or wood). */
    boolean isGround(int x, int y, int z);

    boolean isAir(int x, int y, int z);

    void set(int x, int y, int z, Mat mat);
}
