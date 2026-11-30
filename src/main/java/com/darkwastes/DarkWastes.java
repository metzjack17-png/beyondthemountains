package com.darkwastes;

import com.darkwastes.world.CavernFeature;
import com.darkwastes.world.HavenBiomeSource;
import com.darkwastes.world.HavenEvents;
import com.darkwastes.world.WastelandFeature;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(DarkWastes.MODID)
public final class DarkWastes {
    public static final String MODID = "darkwastes";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, MODID);

    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOME_SOURCES =
            DeferredRegister.create(Registries.BIOME_SOURCE, MODID);

    static {
        BIOME_SOURCES.register("haven", () -> HavenBiomeSource.CODEC);
        FEATURES.register("wasteland", () -> new WastelandFeature(NoneFeatureConfiguration.CODEC));
        FEATURES.register("cavern_furnishing", () -> new CavernFeature(NoneFeatureConfiguration.CODEC));
    }

    public DarkWastes(IEventBus modBus) {
        FEATURES.register(modBus);
        BIOME_SOURCES.register(modBus);
        NeoForge.EVENT_BUS.addListener(HavenEvents::onServerStopped);
        // Highest priority: terrain must be reshaped before anything asks for a chunk.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, HavenEvents::onLevelLoad);
        NeoForge.EVENT_BUS.addListener(HavenEvents::onCreateSpawn);
        NeoForge.EVENT_BUS.addListener(HavenEvents::onTravel);
        NeoForge.EVENT_BUS.addListener(HavenEvents::onPortalSpawn);
        NeoForge.EVENT_BUS.addListener(HavenEvents::onRightClickBlock);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
