package com.darkwastes.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Wraps whatever biome source the Overworld ended up with (vanilla, Terralith, Lithostitched,
 * TerraBlender and so on). Inside the haven it asks that source; outside it returns wasteland biomes.
 */
public final class HavenBiomeSource extends BiomeSource {
    /** Saving stores only the wrapped source. Loading returns it unwrapped and it is wrapped again. */
    public static final MapCodec<BiomeSource> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("delegate").forGetter(HavenBiomeSource::delegateOf)
    ).apply(instance, Function.identity()));

    private final BiomeSource delegate;
    private final HavenState.Active haven;

    public HavenBiomeSource(BiomeSource delegate, HavenState.Active haven) {
        this.delegate = delegate;
        this.haven = haven;
    }

    private static BiomeSource delegateOf(BiomeSource source) {
        return source instanceof HavenBiomeSource wrapper ? wrapper.delegate : source;
    }

    @Override
    public MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(delegate.possibleBiomes().stream(),
                Stream.of(haven.rim(), haven.wastes(), haven.mesa()));
    }

    @Override
    public Holder<Biome> getNoiseBiome(int quartX, int quartY, int quartZ, Climate.Sampler sampler) {
        Holder<Biome> waste = haven.biomeAt((quartX << 2) + 2, (quartZ << 2) + 2);
        return waste != null ? waste : delegate.getNoiseBiome(quartX, quartY, quartZ, sampler);
    }

    @Override
    public void addDebugInfo(List<String> lines, BlockPos pos, Climate.Sampler sampler) {
        delegate.addDebugInfo(lines, pos, sampler);
    }
}
