package com.conquestlayermatch;

import org.pepsoft.minecraft.Material;
import org.pepsoft.worldpainter.Dimension;
import org.pepsoft.worldpainter.Platform;
import org.pepsoft.worldpainter.exporting.Fixup;
import org.pepsoft.worldpainter.exporting.MinecraftWorld;
import org.pepsoft.worldpainter.exporting.SecondPassLayerExporter;
import org.pepsoft.worldpainter.layers.exporters.ExporterSettings;

import java.awt.Rectangle;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static org.pepsoft.worldpainter.exporting.SecondPassLayerExporter.Stage.ADD_FEATURES;

/**
 * Runs in the second pass, after WorldPainter has already placed the ground cover
 * (the 2-thick plant/rock layer, with the slab layer replacing its bottom block).
 * For every column where the layer is painted it walks up a few blocks around the
 * surface and, for each block with a "layers" property that sits on a layer block
 * or slab, sets its layer value to the height of the block underneath.
 */
public class ConquestLayerMatchExporter implements SecondPassLayerExporter {

    /** How far below the terrain height to start looking (for negative-thickness cover). */
    private static final int SCAN_BELOW = 3;
    /** How far above the terrain height to keep looking (covers thick/stacked cover). */
    private static final int SCAN_ABOVE = 8;

    private final Dimension dimension;

    public ConquestLayerMatchExporter(Dimension dimension, Platform platform, ExporterSettings settings) {
        this.dimension = dimension;
    }

    @Override
    public ConquestLayerMatch getLayer() {
        return ConquestLayerMatch.INSTANCE;
    }

    private Dimension getDimension() {
        return dimension;
    }

    @Override
    public Set<Stage> getStages() {
        return EnumSet.of(ADD_FEATURES);
    }

    @Override
    public List<Fixup> addFeatures(Rectangle area, Rectangle exportedArea, MinecraftWorld world) {
        final Dimension dim = getDimension();
        final ConquestLayerMatch layer = getLayer();
        final int worldMin = world.getMinHeight();
        final int worldMax = world.getMaxHeight();

        for (int x = area.x; x < area.x + area.width; x++) {
            for (int y = area.y; y < area.y + area.height; y++) {
                if (!dim.getBitLayerValueAt(layer, x, y)) {
                    continue;
                }
                final int terrainHeight = dim.getIntHeightAt(x, y);
                final int zStart = Math.max(worldMin + 1, terrainHeight - SCAN_BELOW);
                final int zEnd = Math.min(worldMax - 1, terrainHeight + SCAN_ABOVE);

                // Bottom-up, so a fix to one block is seen by the block above it
                // (e.g. the top half of a double-tall plant follows the bottom half).
                Material below = world.getMaterialAt(x, y, zStart - 1);
                for (int z = zStart; z <= zEnd; z++) {
                    Material current = world.getMaterialAt(x, y, z);
                    Material fixed = match(current, below);
                    if (fixed != current) {
                        world.setMaterialAt(x, y, z, fixed);
                        current = fixed;
                    }
                    below = current;
                }
            }
        }
        return null;
    }

    /**
     * @return a copy of {@code block} with its layer value set to match {@code below},
     * or {@code block} itself if nothing needs to change.
     */
    static Material match(Material block, Material below) {
        if ((block == null) || (below == null) || block.empty) {
            return block;
        }
        String layerProp = LayerHeights.layerProperty(block.getProperties());
        if (layerProp == null) {
            return block; // not a plant/rock layer block
        }
        int supportHeight = LayerHeights.supportHeight(below.simpleName, below.getProperties());
        if (supportHeight == LayerHeights.NOT_PARTIAL) {
            return block; // standing on a full block: leave WorldPainter's value alone
        }
        String wanted = Integer.toString(supportHeight);
        if (wanted.equals(block.getProperty(layerProp))) {
            return block;
        }
        return block.withProperty(layerProp, wanted);
    }
}
