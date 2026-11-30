package com.darkwastes.world;

import com.darkwastes.terrain.Canvas;
import com.darkwastes.terrain.Decorator;
import com.darkwastes.terrain.Layout;
import com.darkwastes.terrain.Mat;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Runs once per chunk in the wastes, before ores: paints the rock and adds the surface features. */
public final class WastelandFeature extends Feature<NoneFeatureConfiguration> {
    public WastelandFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        HavenState.Active haven = HavenState.active();
        WorldGenLevel level = context.level();
        if (haven == null || level.getLevel().dimension() != Level.OVERWORLD) return false;
        ChunkPos chunk = new ChunkPos(context.origin());
        Layout layout = haven.layout();
        new Decorator(layout).decorate(chunk.x, chunk.z, new LevelCanvas(level));
        return true;
    }

    private static BlockState state(Mat mat) {
        return (switch (mat) {
            case STONE -> Blocks.STONE;
            case ANDESITE -> Blocks.ANDESITE;
            case TUFF -> Blocks.TUFF;
            case COBBLESTONE -> Blocks.COBBLESTONE;
            case GRAVEL -> Blocks.GRAVEL;
            case COARSE_DIRT -> Blocks.COARSE_DIRT;
            case CLAY -> Blocks.CLAY;
            case RED_SAND -> Blocks.RED_SAND;
            case RED_SANDSTONE -> Blocks.RED_SANDSTONE;
            case TERRACOTTA -> Blocks.TERRACOTTA;
            case ORANGE_TERRACOTTA -> Blocks.ORANGE_TERRACOTTA;
            case RED_TERRACOTTA -> Blocks.RED_TERRACOTTA;
            case BROWN_TERRACOTTA -> Blocks.BROWN_TERRACOTTA;
            case YELLOW_TERRACOTTA -> Blocks.YELLOW_TERRACOTTA;
            case WHITE_TERRACOTTA -> Blocks.WHITE_TERRACOTTA;
            case MOSS_BLOCK -> Blocks.MOSS_BLOCK;
            case MOSS_CARPET -> Blocks.MOSS_CARPET;
            case PODZOL -> Blocks.PODZOL;
            case BROWN_MUSHROOM -> Blocks.BROWN_MUSHROOM;
            case RED_MUSHROOM -> Blocks.RED_MUSHROOM;
            case BONE_BLOCK -> Blocks.BONE_BLOCK;
        }).defaultBlockState();
    }

    private static final class LevelCanvas implements Canvas {
        private final WorldGenLevel level;
        private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        LevelCanvas(WorldGenLevel level) {
            this.level = level;
        }

        private BlockState get(int x, int y, int z) {
            return level.getBlockState(pos.set(x, y, z));
        }

        private static boolean solidGround(BlockState state) {
            return !state.isAir() && state.getFluidState().isEmpty() && !state.canBeReplaced()
                    && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES) && !state.is(Blocks.BEDROCK);
        }

        @Override
        public int surfaceY(int x, int z) {
            int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z) - 1;
            while (y > level.getMinBuildHeight() && !solidGround(get(x, y, z))) y--;
            return y;
        }

        @Override
        public boolean isGround(int x, int y, int z) {
            return solidGround(get(x, y, z));
        }

        @Override
        public boolean isAir(int x, int y, int z) {
            return y < level.getMaxBuildHeight() && get(x, y, z).isAir();
        }

        @Override
        public void set(int x, int y, int z, Mat mat) {
            level.setBlock(pos.set(x, y, z), state(mat), Block.UPDATE_CLIENTS);
        }
    }
}
