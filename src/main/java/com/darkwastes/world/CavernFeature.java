package com.darkwastes.world;

import com.darkwastes.DarkWastes;
import com.darkwastes.terrain.Layout;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/** Runs last, so nothing overwrites it: puts chests, a fire and the cyclops into caverns. */
public final class CavernFeature extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<LootTable> CAVERN_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, DarkWastes.id("chests/cyclops_cavern"));
    private static final ResourceLocation CYCLOPS =
            ResourceLocation.fromNamespaceAndPath("iceandfire", "cyclops");

    public CavernFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        HavenState.Active haven = HavenState.active();
        WorldGenLevel level = context.level();
        if (haven == null || level.getLevel().dimension() != Level.OVERWORLD) return false;
        ChunkPos chunk = new ChunkPos(context.origin());
        Layout layout = haven.layout();
        Layout.Cavern cavern = layout.cavernInCell((chunk.x << 4) + 8, (chunk.z << 4) + 8);
        if (cavern == null) return false;

        for (int[] spot : cavern.chests()) {
            BlockPos pos = floorAt(level, layout, chunk, spot);
            if (pos == null) continue;
            level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
            RandomizableContainer.setBlockEntityLootTable(level, context.random(), pos, CAVERN_LOOT);
        }

        BlockPos fire = floorAt(level, layout, chunk, cavern.campfire());
        if (fire != null) level.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState(), Block.UPDATE_CLIENTS);

        for (int[] spot : cavern.cyclops()) {
            BlockPos pos = floorAt(level, layout, chunk, spot);
            if (pos != null) spawnCyclops(context, pos);
        }
        return true;
    }

    /** The first free block above the cavern floor, if the spot belongs to this chunk. */
    private BlockPos floorAt(WorldGenLevel level, Layout layout, ChunkPos chunk, int[] spot) {
        if (spot[0] >> 4 != chunk.x || spot[1] >> 4 != chunk.z) return null;
        Layout.Column column = layout.column(spot[0], spot[1]);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(spot[0], column.domeLo + 3, spot[1]);
        // Ordinary caves can cut into the floor, so search downwards for solid ground.
        for (int i = 0; i < 48 && pos.getY() > level.getMinBuildHeight() + 1; i++) {
            BlockState below = level.getBlockState(pos.below());
            if (level.getBlockState(pos).isAir() && !below.isAir() && below.getFluidState().isEmpty()) {
                return pos.immutable();
            }
            pos.move(0, -1, 0);
        }
        DarkWastes.LOGGER.warn("No floor found for cavern contents at x={}, z={}", spot[0], spot[1]);
        return null;
    }

    private void spawnCyclops(FeaturePlaceContext<NoneFeatureConfiguration> context, BlockPos pos) {
        WorldGenLevel level = context.level();
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(CYCLOPS)) {
            DarkWastes.LOGGER.warn("Entity {} is missing, so a cavern at {} is empty", CYCLOPS, pos);
            return;
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(CYCLOPS);
        Entity entity = type.create(level.getLevel());
        if (entity == null) return;
        entity.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, context.random().nextFloat() * 360.0F, 0.0F);
        if (entity instanceof Mob mob) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
            mob.setPersistenceRequired();
        }
        level.addFreshEntityWithPassengers(entity);
    }
}
