package com.darkwastes.world;

import com.darkwastes.terrain.Layout;
import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Wraps one of the Overworld's noise functions so it only applies inside the haven. */
public final class HavenDensity implements DensityFunction {
    public enum Kind {
        /** The terrain itself. */
        TERRAIN,
        /** Estimate of the surface used by aquifers and surface rules. */
        SURFACE_ESTIMATE,
        /** Aquifer flooding, switched off in the wastes so rivers and caves stay dry. */
        FLOODEDNESS
    }

    private final DensityFunction original;
    private final Layout layout;
    private final Kind kind;

    public HavenDensity(DensityFunction original, Layout layout, Kind kind) {
        this.original = original;
        this.layout = layout;
        this.kind = kind;
    }

    @Override
    public double compute(FunctionContext context) {
        Layout.Column column = layout.column(context.blockX(), context.blockZ());
        if (column.edge <= 0) return original.compute(context);
        int y = context.blockY();
        return switch (kind) {
            case TERRAIN -> Layout.combine(column, Layout.rockDensity(column, y), () -> original.compute(context));
            case SURFACE_ESTIMATE -> Layout.combine(column, y <= column.height - 8 ? 1.0 : -1.0,
                    () -> original.compute(context));
            case FLOODEDNESS -> column.edge >= Layout.BLEND_START ? -1.0 : original.compute(context);
        };
    }

    @Override
    public void fillArray(double[] values, ContextProvider provider) {
        provider.fillAllDirectly(values, this);
    }

    @Override
    public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new HavenDensity(original.mapAll(visitor), layout, kind));
    }

    @Override
    public double minValue() {
        return Math.min(-1.0, original.minValue());
    }

    @Override
    public double maxValue() {
        return Math.max(1.0, original.maxValue());
    }

    @Override
    public KeyDispatchDataCodec<? extends DensityFunction> codec() {
        // Only ever created at runtime and never saved.
        return KeyDispatchDataCodec.of(MapCodec.unit(this));
    }
}
