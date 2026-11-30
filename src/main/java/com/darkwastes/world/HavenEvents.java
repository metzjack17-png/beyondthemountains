package com.darkwastes.world;

import com.darkwastes.terrain.Layout;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class HavenEvents {
    private HavenEvents() {}

    public static void onServerStopped(ServerStoppedEvent event) {
        HavenState.clear();
    }

    /** Fires for the Overworld before its spawn area is generated. */
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            HavenState.apply(level);
        }
    }

    /** New worlds start on dry ground in the middle of the haven. */
    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        HavenState.Active haven = HavenState.active();
        if (haven == null || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        Layout layout = haven.layout();
        BlockPos spawn = null;
        // Walk outwards from the center until a column is not water or lava.
        for (int ring = 0; ring <= 20 && spawn == null; ring++) {
            for (int step = 0; step < Math.max(1, ring * 6) && spawn == null; step++) {
                double angle = Math.PI * 2 * step / Math.max(1, ring * 6);
                int x = layout.centerX() + (int) Math.round(Math.cos(angle) * ring * 12);
                int z = layout.centerZ() + (int) Math.round(Math.sin(angle) * ring * 12);
                level.getChunk(x >> 4, z >> 4);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                BlockPos below = new BlockPos(x, y - 1, z);
                if (level.getFluidState(below).isEmpty()) spawn = new BlockPos(x, y, z);
            }
        }
        if (spawn == null) {
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, layout.centerX(), layout.centerZ());
            spawn = new BlockPos(layout.centerX(), y, layout.centerZ());
        }
        event.getSettings().setSpawn(spawn, 0.0F);
        event.setCanceled(true);
    }

    public static void onTravel(EntityTravelToDimensionEvent event) {
        if (HavenState.isActive() && (event.getDimension() == Level.NETHER || event.getDimension() == Level.END)) {
            event.setCanceled(true);
            if (event.getEntity() instanceof Player player) {
                player.displayClientMessage(Component.translatable("message.darkwastes.no_travel"), true);
            }
        }
    }

    public static void onPortalSpawn(BlockEvent.PortalSpawnEvent event) {
        if (HavenState.isActive()) event.setCanceled(true);
    }

    /** Eyes of ender cannot be placed into End portal frames. */
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (HavenState.isActive()
                && event.getItemStack().is(Items.ENDER_EYE)
                && event.getLevel().getBlockState(event.getPos()).is(Blocks.END_PORTAL_FRAME)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            event.getEntity().displayClientMessage(Component.translatable("message.darkwastes.no_travel"), true);
        }
    }
}
