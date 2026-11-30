package com.darkwastes.mixin;

import com.darkwastes.world.HavenState;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.progress.ChunkProgressListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sets up the haven right before the levels are created: late enough that other worldgen mods have
 * finished changing the biome source, early enough that every level object sees the wrapped one.
 */
@Mixin(MinecraftServer.class)
public abstract class MinecraftServerMixin {
    @Inject(method = "createLevels", at = @At("HEAD"))
    private void darkwastes$prepareHaven(ChunkProgressListener listener, CallbackInfo callback) {
        HavenState.activate((MinecraftServer) (Object) this);
    }
}
