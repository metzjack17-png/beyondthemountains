package com.darkwastes.world;

import com.darkwastes.DarkWastes;
import com.darkwastes.mixin.ChunkGeneratorAccessor;
import com.darkwastes.mixin.RandomStateAccessor;
import com.darkwastes.terrain.CenterFinder;
import com.darkwastes.terrain.Layout;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.Lazy;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** The running Dark Wastes world, if the current save is one. */
public final class HavenState {
    /** A world is a Dark Wastes world when it contains this otherwise unused dimension. */
    private static final ResourceKey<LevelStem> MARKER =
            ResourceKey.create(Registries.LEVEL_STEM, DarkWastes.id("haven_marker"));

    public static final ResourceKey<Biome> RIM = ResourceKey.create(Registries.BIOME, DarkWastes.id("rim"));
    public static final ResourceKey<Biome> WASTES = ResourceKey.create(Registries.BIOME, DarkWastes.id("wastes"));
    public static final ResourceKey<Biome> MESA = ResourceKey.create(Registries.BIOME, DarkWastes.id("mesa"));

    public record Active(Layout layout, Holder<Biome> rim, Holder<Biome> wastes, Holder<Biome> mesa) {
        /** The wasteland biome at a block position, or null to keep the normal one. */
        public Holder<Biome> biomeAt(int x, int z) {
            Layout.Column column = layout.column(x, z);
            if (column.edge < Layout.BIOME_EDGE) return null;
            if (column.mesa > 0.5) return mesa;
            return column.edge < Layout.RIM_WIDTH ? rim : wastes;
        }
    }

    private static volatile Active active;

    private HavenState() {}

    public static Active active() {
        return active;
    }

    public static boolean isActive() {
        return active != null;
    }

    public static void clear() {
        active = null;
    }

    /** Runs right before any level is created. */
    public static void activate(MinecraftServer server) {
        clear();
        Registry<LevelStem> stems = server.registryAccess().registryOrThrow(Registries.LEVEL_STEM);
        if (!stems.containsKey(MARKER)) return;

        ChunkGenerator generator = stems.getOrThrow(LevelStem.OVERWORLD).generator();
        if (!(generator instanceof NoiseBasedChunkGenerator noise)) {
            // Failing loudly beats silently creating a normal world.
            throw new IllegalStateException("Dark Wastes needs a noise-based Overworld, but another mod or "
                    + "datapack replaced it with " + generator.getClass().getName());
        }

        long seed = server.getWorldData().worldGenOptions().seed();
        int[] center = loadOrFindCenter(server, noise, seed);
        Registry<Biome> biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
        active = new Active(new Layout(seed, center[0], center[1]),
                biomes.getHolderOrThrow(RIM), biomes.getHolderOrThrow(WASTES), biomes.getHolderOrThrow(MESA));
        wrapBiomes(generator, active);
        DarkWastes.LOGGER.info("Dark Wastes haven centered at x={}, z={}", center[0], center[1]);
    }

    private static int[] loadOrFindCenter(MinecraftServer server, NoiseBasedChunkGenerator noise, long seed) {
        Path file = server.getWorldPath(LevelResource.ROOT).resolve("darkwastes_haven.properties");
        try {
            if (Files.exists(file)) {
                Properties saved = new Properties();
                try (Reader reader = Files.newBufferedReader(file)) {
                    saved.load(reader);
                }
                return new int[] {Integer.parseInt(saved.getProperty("x")), Integer.parseInt(saved.getProperty("z"))};
            }
            RandomState probe = RandomState.create(noise.generatorSettings().value(),
                    server.registryAccess().lookupOrThrow(Registries.NOISE), seed);
            DensityFunction continents = probe.router().continents();
            int[] center = CenterFinder.find(
                    (x, z) -> continents.compute(new DensityFunction.SinglePointContext(x, 0, z)));
            Properties saved = new Properties();
            saved.setProperty("x", Integer.toString(center[0]));
            saved.setProperty("z", Integer.toString(center[1]));
            try (Writer writer = Files.newBufferedWriter(file)) {
                saved.store(writer, "Center of the Dark Wastes haven. Do not change after chunks have generated.");
            }
            return center;
        } catch (IOException | NumberFormatException e) {
            throw new IllegalStateException("Could not read or write " + file, e);
        }
    }

    /** Reshapes the freshly created Overworld. Runs at level load, before any chunk is generated. */
    public static void apply(ServerLevel level) {
        Active current = active;
        if (current == null || level.dimension() != Level.OVERWORLD) return;
        wrapTerrain(level.getChunkSource().randomState(), current.layout());
    }

    private static void wrapBiomes(ChunkGenerator generator, Active current) {
        BiomeSource source = new HavenBiomeSource(generator.getBiomeSource(), current);
        ChunkGeneratorAccessor accessor = (ChunkGeneratorAccessor) generator;
        accessor.darkwastes$setBiomeSource(source);
        // The feature order has to be rebuilt so it includes the wasteland biomes.
        accessor.darkwastes$setFeaturesPerStep(Lazy.of(() -> FeatureSorter.buildFeaturesPerStep(
                List.copyOf(source.possibleBiomes()),
                biome -> accessor.darkwastes$getGenerationSettingsGetter().apply(biome).features(),
                true)));
    }

    /** Swaps the Overworld's terrain functions for haven-aware ones. */
    private static void wrapTerrain(RandomState randomState, Layout layout) {
        NoiseRouter r = randomState.router();
        DensityFunction flooding =
                new HavenDensity(r.fluidLevelFloodednessNoise(), layout, HavenDensity.Kind.FLOODEDNESS);
        DensityFunction estimate =
                new HavenDensity(r.initialDensityWithoutJaggedness(), layout, HavenDensity.Kind.SURFACE_ESTIMATE);
        DensityFunction terrain = new HavenDensity(r.finalDensity(), layout, HavenDensity.Kind.TERRAIN);
        NoiseRouter next = new NoiseRouter(
                r.barrierNoise(),
                flooding,
                r.fluidLevelSpreadNoise(),
                r.lavaNoise(),
                r.temperature(),
                r.vegetation(),
                r.continents(),
                r.erosion(),
                r.depth(),
                r.ridges(),
                estimate,
                terrain,
                r.veinToggle(),
                r.veinRidged(),
                r.veinGap());
        // All fifteen arguments share one type, so make sure none landed in the wrong slot.
        if (next.barrierNoise() != r.barrierNoise() || next.fluidLevelFloodednessNoise() != flooding
                || next.fluidLevelSpreadNoise() != r.fluidLevelSpreadNoise() || next.lavaNoise() != r.lavaNoise()
                || next.temperature() != r.temperature() || next.vegetation() != r.vegetation()
                || next.continents() != r.continents() || next.erosion() != r.erosion()
                || next.depth() != r.depth() || next.ridges() != r.ridges()
                || next.initialDensityWithoutJaggedness() != estimate || next.finalDensity() != terrain
                || next.veinToggle() != r.veinToggle() || next.veinRidged() != r.veinRidged()
                || next.veinGap() != r.veinGap()) {
            throw new IllegalStateException("Dark Wastes built the noise router in the wrong order");
        }
        ((RandomStateAccessor) (Object) randomState).darkwastes$setRouter(next);
        DarkWastes.LOGGER.info("Dark Wastes terrain applied to the Overworld");
    }
}
