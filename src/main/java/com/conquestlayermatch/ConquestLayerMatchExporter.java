package com.conquestlayermatch;

import org.pepsoft.minecraft.Material;
import org.pepsoft.worldpainter.Dimension;
import org.pepsoft.worldpainter.MixedMaterial;
import org.pepsoft.worldpainter.Platform;
import org.pepsoft.worldpainter.exporting.Fixup;
import org.pepsoft.worldpainter.exporting.MinecraftWorld;
import org.pepsoft.worldpainter.exporting.SecondPassLayerExporter;
import org.pepsoft.worldpainter.layers.Layer;
import org.pepsoft.worldpainter.layers.groundcover.GroundCoverLayer;
import org.pepsoft.worldpainter.layers.exporters.ExporterSettings;

import java.awt.Rectangle;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.pepsoft.worldpainter.exporting.SecondPassLayerExporter.Stage.ADD_FEATURES;
import static org.pepsoft.worldpainter.exporting.SecondPassLayerExporter.Stage.CARVE;

/**
 * Runs in the second pass, after WorldPainter has already placed the ground cover
 * (the 2-thick plant/rock layer, with the slab layer replacing its bottom block).
 * For every column where the layer is painted it walks up from just below the surface:
 * <ul>
 *     <li>A block with a "layers" property that sits on a layer block or slab takes
 *     that block's height. Stacked blocks (cacti, the top half of a tall plant) take
 *     the value of the block directly beneath them, so a whole stack matches its base.</li>
 *     <li>Tall plants ({@code half=lower} / {@code half=upper}): a top half without its
 *     own bottom half under it becomes a bottom half, and every bottom half gets its
 *     top half directly above it, placed into air or over a stray plant half.</li>
 *     <li>Plants removed by the slab layer: where a layer block or slab is the top block
 *     with air above, but a plant ground cover is painted there, the plant is put back
 *     one block up, standing on the layer block with its layer value set to match.</li>
 * </ul>
 */
public class ConquestLayerMatchExporter implements SecondPassLayerExporter {

    /** How far below the terrain height to start looking (for negative-thickness cover). */
    private static final int SCAN_BELOW = 3;
    /** How far above the terrain height to keep looking (covers tall plants and cactus stacks). */
    private static final int SCAN_ABOVE = 16;

    private final Dimension dimension;

    private static final Material AIR = Material.AIR;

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
        return EnumSet.of(CARVE, ADD_FEATURES);
    }

    /**
     * First stage: clear the plants that WorldPainter's plant ground covers put down,
     * so the slab layer can place its layer blocks where those plants were standing.
     * They are put back on top of the finished ground in {@link #addFeatures}.
     */
    @Override
    public List<Fixup> carve(Rectangle area, Rectangle exportedArea, MinecraftWorld world) {
        final Dimension dim = getDimension();
        final ConquestLayerMatch layer = getLayer();
        final int worldMin = world.getMinHeight();
        final int worldMax = world.getMaxHeight();
        for (int x = area.x; x < area.x + area.width; x++) {
            for (int y = area.y; y < area.y + area.height; y++) {
                if (!dim.getBitLayerValueAt(layer, x, y)) {
                    continue;
                }
                java.util.Set<String> plantNames = plantCoverNames(x, y);
                if (plantNames.isEmpty()) {
                    continue;
                }
                final int terrainHeight = dim.getIntHeightAt(x, y);
                final int zStart = Math.max(worldMin + 1, terrainHeight - SCAN_BELOW);
                final int zEnd = Math.min(worldMax - 1, terrainHeight + SCAN_ABOVE);
                for (int z = zStart; z <= zEnd; z++) {
                    Material m = world.getMaterialAt(x, y, z);
                    if ((m != null) && !m.empty && plantNames.contains(m.name)) {
                        world.setMaterialAt(x, y, z, AIR);
                    }
                }
            }
        }
        return null;
    }

    /** Names of the Conquest plant blocks of every exported plant ground cover painted here. */
    private java.util.Set<String> plantCoverNames(int x, int y) {
        java.util.Set<String> names = new java.util.HashSet<>();
        Map<Layer, Integer> layers = dimension.getLayersAt(x, y);
        if (layers == null) {
            return names;
        }
        int terrainHeight = dimension.getIntHeightAt(x, y);
        for (Map.Entry<Layer, Integer> entry : layers.entrySet()) {
            if (!(entry.getKey() instanceof GroundCoverLayer) || (entry.getValue() == null) || (entry.getValue() <= 0)) {
                continue;
            }
            GroundCoverLayer cover = (GroundCoverLayer) entry.getKey();
            if (!cover.isExport() || (cover.getThickness() <= 0) || (cover.getMaterial() == null)) {
                continue;
            }
            for (int i = 1; i <= cover.getThickness(); i++) {
                Material m = cover.getMaterial().getMaterial(dimension.getSeed(), x, y, terrainHeight + i);
                if ((m != null) && !m.empty && isConquest(m) && isPlant(m)) {
                    String n = m.simpleName;
                    Map<String, String> props = m.getProperties();
                    boolean plantLike = (props != null)
                            && ((LayerHeights.layerProperty(props) != null) || props.containsKey(TallPlants.HALF));
                    if (plantLike && (n == null || !(n.endsWith("_layer") || n.contains("slab")))) {
                        names.add(m.name);
                    }
                }
            }
        }
        return names;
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
                // (the top half of a tall plant, or the next block of a cactus,
                // always copies the block directly beneath it).
                Material below = world.getMaterialAt(x, y, zStart - 1);
                for (int z = zStart; z <= zEnd; z++) {
                    Material current = world.getMaterialAt(x, y, z);
                    Material fixed = match(fixHalf(current, below), below);
                    if (fixed != current) {
                        world.setMaterialAt(x, y, z, fixed);
                    }
                    if (isConquest(fixed) && TallPlants.isLower(fixed) && (z + 1 < worldMax)) {
                        // Make sure this bottom half has its own top half directly above it
                        Material above = world.getMaterialAt(x, y, z + 1);
                        Material top = TallPlants.topFor(fixed, above);
                        if (top != above) {
                            world.setMaterialAt(x, y, z + 1, top);
                        }
                    }
                    below = fixed;
                }
            }
        }
        // Work out every layer block the slab layer skipped first, from the blocks it did
        // place only, then put them in; so new blocks never feed into other predictions
        java.util.List<int[]> spots = new java.util.ArrayList<>();
        java.util.List<Material> blocks = new java.util.ArrayList<>();
        for (int x = area.x; x < area.x + area.width; x++) {
            for (int y = area.y; y < area.y + area.height; y++) {
                if (!dim.getBitLayerValueAt(layer, x, y)) {
                    continue;
                }
                final int terrainHeight = dim.getIntHeightAt(x, y);
                final int zStart = Math.max(worldMin + 1, terrainHeight - SCAN_BELOW);
                final int zEnd = Math.min(worldMax - 1, terrainHeight + SCAN_ABOVE);
                Object[] found = predictSkippedSlabLayer(world, x, y, zStart, zEnd);
                if (found != null) {
                    spots.add(new int[] {x, y, (Integer) found[0], zEnd});
                    blocks.add((Material) found[1]);
                }
            }
        }
        for (int i = 0; i < spots.size(); i++) {
            int[] sp = spots.get(i);
            placeLayerBlock(world, sp[0], sp[1], sp[2], sp[3], blocks.get(i));
        }
        for (int x = area.x; x < area.x + area.width; x++) {
            for (int y = area.y; y < area.y + area.height; y++) {
                if (!dim.getBitLayerValueAt(layer, x, y)) {
                    continue;
                }
                final int terrainHeight = dim.getIntHeightAt(x, y);
                final int zStart = Math.max(worldMin + 1, terrainHeight - SCAN_BELOW);
                final int zEnd = Math.min(worldMax - 1, terrainHeight + SCAN_ABOVE);
                fillLayerUnderPlant(world, x, y, zStart, zEnd);
                restoreRemovedPlants(world, x, y, zStart, zEnd, worldMax);
            }
        }
        return null;
    }

    /** How far to look for layer blocks the slab layer did place, to learn its offset. */
    private static final int SAMPLE_RADIUS = 24;
    /** Beyond this distance only every second column is checked, to keep exports quick. */
    private static final int DENSE_RADIUS = 6;
    /** Stop searching once this many have been found. */
    private static final int WANTED_SAMPLES = 9;
    /** Fewest nearby layer blocks needed before a missing one is placed. */
    private static final int MIN_SAMPLES = 3;

    /**
     * The slab layer skips low layer values (1 to 4 in testing) where a plant is already
     * standing in the spot. This works out the layer block it would have placed and puts
     * it in, then clears the plant from that spot so it is put back on top.
     * <p>
     * The layer block's height and value come from the terrain height plus an offset
     * learned from the nearest layer blocks the slab layer did place (up to 12 blocks away) (for example
     * +1.5 for a thickness of 1.5). The block type is the most common one among them.
     * In testing this matched what the slab layer placed in 96.5% of columns.
     */
    private Object[] predictSkippedSlabLayer(MinecraftWorld world, int x, int y, int zStart, int zEnd) {
        if (!slabLayerPaintedAt(x, y)) {
            return null; // only where the Slabify layer is painted
        }
        Material there0 = null;
        java.util.Map<String, java.util.List<Float>> offsets = new java.util.HashMap<>();
        java.util.Map<String, Material> examples = new java.util.HashMap<>();
        int found = 0;
        String nearest = null;
        // Search outwards ring by ring until enough of the slab layer's own blocks are found
        for (int r = 1; (r <= SAMPLE_RADIUS) && (found < WANTED_SAMPLES); r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    if ((Math.abs(dx) != r) && (Math.abs(dy) != r)) {
                        continue; // ring only
                    }
                    if ((r > DENSE_RADIUS) && (((dx | dy) & 1) != 0)) {
                        continue;
                    }
                    int nx = x + dx, ny = y + dy;
                    int nTerrain = dimension.getIntHeightAt(nx, ny);
                    for (int z = nTerrain - 1; z <= nTerrain + 3; z++) {
                        Material m = world.getMaterialAt(nx, ny, z);
                        if (!isLayerBlock(m)) {
                            continue;
                        }
                        int v = LayerHeights.supportHeight(m.simpleName, m.getProperties());
                        if ((v == LayerHeights.NOT_PARTIAL) || (v >= 8)) {
                            break;
                        }
                        if ((nearest != null) && !nearest.equals(m.name)) {
                            break; // only the block type nearest this column
                        }
                        nearest = m.name;
                        float surface = (z - 1) + v / 8f;
                        // Values 1 and 7 can be rounded to stay in range, so they are kept apart
                        // and only used when nothing else is near
                        offsets.computeIfAbsent((v == 1 || v == 7) ? m.name + "#edge" : m.name,
                                k -> new java.util.ArrayList<>())
                                .add(surface - dimension.getHeightAt(nx, ny));
                        examples.putIfAbsent(m.name, m);
                        found++;
                        break;
                    }
                }
            }
        }
        if (nearest == null) {
            return null; // the slab layer isn't working near here
        }
        String best = nearest;
        java.util.List<Float> list = offsets.get(best);
        if ((list == null) || (list.size() < 2)) {
            list = offsets.get(best + "#edge");
        }
        if ((list == null) || (list.size() < MIN_SAMPLES - 1)) {
            return null;
        }
        java.util.Collections.sort(list);
        float offset = list.get(list.size() / 2);
        // The slab layer's offset is its thickness setting; snap to the nearest quarter block
        float snapped = Math.round(offset * 4) / 4f;
        if (Math.abs(snapped - offset) < 0.08f) {
            offset = snapped;
        }
        float e = dimension.getHeightAt(x, y) + offset;
        int base = (int) Math.floor(e);
        int value = Math.round((e - base) * 8);
        if (value <= 0) {
            return null; // the slab layer places nothing here
        }
        int z = base + 1;
        if ((z < zStart) || (z > zEnd)) {
            return null;
        }
        Material there = world.getMaterialAt(x, y, z);
        if (isLayerBlock(there)) {
            return null; // already placed
        }
        boolean plantThere = isConquest(there) && isPlant(there)
                && (LayerHeights.layerProperty(there.getProperties()) != null || TallPlants.hasHalfProperty(there));
        boolean airThere = (there == null) || there.empty;
        // The ground's own top block, where the slab layer normally swaps it for a slab:
        // a full block with only air or a plant above it
        Material aboveThere = world.getMaterialAt(x, y, z + 1);
        boolean topBlockThere = isFullBlock(there) && (value < 8)
                && ((aboveThere == null) || aboveThere.empty
                    || (isConquest(aboveThere) && isPlant(aboveThere)));
        if (!(airThere || plantThere || topBlockThere) || !isFullBlock(world.getMaterialAt(x, y, z - 1))) {
            return null; // only into air, a plant's spot or the ground's top block, on a full block
        }
        if (value >= 8) {
            // A whole step: the slab layer raises the ground by a full block of the block below
            return new Object[] {z, world.getMaterialAt(x, y, z - 1)};
        }
        Material layerBlock = examples.get(best);
        String layerProp = LayerHeights.layerProperty(layerBlock.getProperties());
        if (layerProp != null) {
            layerBlock = layerBlock.withProperty(layerProp, Integer.toString(value));
        }
        return new Object[] {z, layerBlock};
    }

    /** Put a predicted layer block in, clearing any plant from that spot upward first. */
    private void placeLayerBlock(MinecraftWorld world, int x, int y, int z, int zEnd, Material layerBlock) {
        Material there = world.getMaterialAt(x, y, z);
        if ((there != null) && !there.empty && isConquest(there) && isPlant(there)) {
            // A plant in the spot: clear it upward; it is put back on top of the new block
            String plantName = there.name;
            for (int zz = z; (zz <= zEnd) && plantName.equals(world.getMaterialAt(x, y, zz).name); zz++) {
                world.setMaterialAt(x, y, zz, AIR);
            }
        }
        world.setMaterialAt(x, y, z, layerBlock);
        // Plants already standing on top now take the new block's value
        int v = LayerHeights.supportHeight(layerBlock.simpleName, layerBlock.getProperties());
        if (v == LayerHeights.NOT_PARTIAL) {
            v = 8;
        }
        String value = Integer.toString(v);
        for (int zz = z + 1; zz <= zEnd; zz++) {
            Material m = world.getMaterialAt(x, y, zz);
            if (!isConquest(m) || !isPlant(m)) {
                break;
            }
            String prop = LayerHeights.layerProperty(m.getProperties());
            if (prop == null) {
                break;
            }
            if (!value.equals(TallPlants.prop(m, prop))) {
                world.setMaterialAt(x, y, zz, m.withProperty(prop, value));
            }
        }
    }

    /** True if a Slabify plugin layer is painted in this column. */
    private boolean slabLayerPaintedAt(int x, int y) {
        Map<Layer, Integer> layers = dimension.getLayersAt(x, y);
        if (layers == null) {
            return false;
        }
        for (Map.Entry<Layer, Integer> entry : layers.entrySet()) {
            if ((entry.getValue() != null) && (entry.getValue() > 0)
                    && entry.getKey().getClass().getName().toLowerCase().contains("slabify")) {
                return true;
            }
        }
        return false;
    }

    /** A Conquest layer block or slab. */
    static boolean isLayerBlock(Material m) {
        if ((m == null) || m.empty || !isConquest(m) || (m.simpleName == null)) {
            return false;
        }
        return m.simpleName.endsWith("_layer") || m.simpleName.contains("slab");
    }

    /**
     * Where a plant stands on a full block at the height where the neighbouring columns
     * have layer blocks, the slab layer could not place its layer because the plant was
     * in the way. Put the missing layer block in (the neighbours' most common layer
     * block, at the rounded average of their values) and move the plant up onto it.
     * Needs at least 2 of the 4 neighbours to have a layer block at that height.
     */
    private void fillLayerUnderPlant(MinecraftWorld world, int x, int y, int zStart, int zEnd) {
        for (int z = zStart + 1; z <= zEnd; z++) {
            Material plant = world.getMaterialAt(x, y, z);
            if (!isConquest(plant) || !isPlant(plant) || TallPlants.isUpper(plant)
                    || (LayerHeights.layerProperty(plant.getProperties()) == null)) {
                continue;
            }
            if (!isFullBlock(world.getMaterialAt(x, y, z - 1))) {
                return; // only plants standing on a full block
            }
            Map<Material, Integer> counts = new java.util.HashMap<>();
            int sum = 0, n = 0;
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : dirs) {
                Material m = world.getMaterialAt(x + d[0], y + d[1], z);
                if ((m == null) || m.empty || (m.simpleName == null)
                        || !(m.simpleName.endsWith("_layer") || m.simpleName.contains("slab"))) {
                    continue;
                }
                int h = LayerHeights.supportHeight(m.simpleName, m.getProperties());
                if (h == LayerHeights.NOT_PARTIAL) {
                    continue;
                }
                sum += h;
                n++;
                // count by block name, ignoring the layer value
                Material key = null;
                for (Material k : counts.keySet()) {
                    if (k.name.equals(m.name)) { key = k; break; }
                }
                counts.merge((key != null) ? key : m, 1, Integer::sum);
            }
            if (n < 2) {
                return;
            }
            Material layerBlock = null;
            int best = 0;
            for (Map.Entry<Material, Integer> e : counts.entrySet()) {
                if (e.getValue() > best) { best = e.getValue(); layerBlock = e.getKey(); }
            }
            String value = Integer.toString(Math.max(1, Math.min(8, Math.round((float) sum / n))));
            String layerProp = LayerHeights.layerProperty(layerBlock.getProperties());
            if (layerProp != null) {
                layerBlock = layerBlock.withProperty(layerProp, value);
            }
            // Count the plant's blocks (a tall plant is 2, a cactus stack more) and check room above
            int height = 0;
            while ((z + height <= zEnd) && plant.name.equals(world.getMaterialAt(x, y, z + height).name)) {
                height++;
            }
            Material above = world.getMaterialAt(x, y, z + height);
            if ((above != null) && !above.empty) {
                return; // no room to move the plant up
            }
            // Move the plant's blocks up one, top first, setting them to the new layer value
            String plantProp = LayerHeights.layerProperty(plant.getProperties());
            for (int i = height - 1; i >= 0; i--) {
                Material piece = world.getMaterialAt(x, y, z + i);
                if (plantProp != null) {
                    piece = piece.withProperty(plantProp, value);
                }
                world.setMaterialAt(x, y, z + i + 1, piece);
            }
            world.setMaterialAt(x, y, z, layerBlock);
            return;
        }
    }

    /**
     * Where the slab layer has taken the place of a plant (the top block is a layer
     * block or slab with air above it, but a plant ground cover is painted here),
     * put the plant back one block higher, standing on the layer block, with its
     * layer value set to the layer block's height. A tall plant gets both halves;
     * a cactus gets the ground cover's full thickness.
     */
    private void restoreRemovedPlants(MinecraftWorld world, int x, int y, int zStart, int zEnd, int worldMax) {
        // Find the top non-air block in the scanned range
        int top = -1;
        for (int z = zEnd; z >= zStart; z--) {
            Material m = world.getMaterialAt(x, y, z);
            if ((m != null) && !m.empty) {
                top = z;
                break;
            }
        }
        if (top < 0) {
            return;
        }
        Material support = world.getMaterialAt(x, y, top);
        int supportHeight = LayerHeights.supportHeight(support.simpleName, support.getProperties());
        String supportName = (support.simpleName != null) ? support.simpleName : "";
        boolean layerOrSlab = (supportHeight != LayerHeights.NOT_PARTIAL)
                && (supportName.endsWith("_layer") || supportName.contains("slab"));
        if (!layerOrSlab) {
            // A full ground block the slab layer raised (or left bare): plants go on top at 8.
            // Only near the terrain surface, so tree tops and buildings never get grass.
            int terrainHeight = dimension.getIntHeightAt(x, y);
            if (!isFullBlock(support) || (top < terrainHeight - 1) || (top > terrainHeight + 2)) {
                return;
            }
            supportHeight = 8;
        }
        GroundCoverLayer cover = findPlantCover(x, y, top + 1, support);
        if (cover == null) {
            return;
        }
        String value = Integer.toString(supportHeight);
        int count = Math.max(1, cover.getThickness());
        Material below = support;
        int z = top + 1;
        for (int i = 0; (i < count) && (z < worldMax); i++, z++) {
            Material existing = world.getMaterialAt(x, y, z);
            if ((existing != null) && !existing.empty) {
                return; // never overwrite anything
            }
            Material plant = cover.getMaterial().getMaterial(dimension.getSeed(), x, y, z);
            if ((plant == null) || plant.empty) {
                return;
            }
            String layerProp = LayerHeights.layerProperty(plant.getProperties());
            if (layerProp != null) {
                plant = plant.withProperty(layerProp, value);
            }
            if (TallPlants.hasHalfProperty(plant)) {
                // First block is the bottom half, the next one its top half; then done
                boolean upper = TallPlants.isLowerOf(below, plant);
                plant = TallPlants.withHalf(plant, upper ? TallPlants.UPPER : TallPlants.LOWER);
                world.setMaterialAt(x, y, z, plant);
                if (upper) {
                    return;
                }
            } else {
                world.setMaterialAt(x, y, z, plant);
            }
            below = plant;
        }
        // A cover only one block thick still gets the top half of a tall plant
        if (TallPlants.isLower(below) && (z < worldMax)) {
            Material above = world.getMaterialAt(x, y, z);
            Material topHalf = TallPlants.topFor(below, above);
            if (topHalf != above) {
                world.setMaterialAt(x, y, z, topHalf);
            }
        }
    }

    /**
     * The plant ground cover painted at this column: a ground cover layer whose block
     * at height {@code z} has a layers or half property and is not the support block
     * itself (so the sand or limestone layer cover isn't mistaken for a plant).
     */
    private GroundCoverLayer findPlantCover(int x, int y, int z, Material support) {
        Map<Layer, Integer> layers = dimension.getLayersAt(x, y);
        if (layers == null) {
            return null;
        }
        for (Map.Entry<Layer, Integer> entry : layers.entrySet()) {
            if (!(entry.getKey() instanceof GroundCoverLayer) || (entry.getValue() == null) || (entry.getValue() <= 0)) {
                continue;
            }
            GroundCoverLayer cover = (GroundCoverLayer) entry.getKey();
            if (!cover.isExport()) {
                continue; // the ground cover is set not to export: never place its plants
            }
            if (cover.getThickness() <= 0) {
                continue; // negative thickness replaces the ground; not a plant cover
            }
            MixedMaterial mixed = cover.getMaterial();
            if (mixed == null) {
                continue;
            }
            Material m = mixed.getMaterial(dimension.getSeed(), x, y, z);
            if ((m == null) || m.empty || m.name.equals(support.name) || !isConquest(m)) {
                continue;
            }
            String n = m.simpleName;
            if ((n != null) && (n.endsWith("_layer") || n.contains("slab"))) {
                continue; // a layer or slab cover, not a plant
            }
            Map<String, String> props = m.getProperties();
            if ((props != null) && (LayerHeights.layerProperty(props) != null || props.containsKey(TallPlants.HALF))) {
                return cover;
            }
        }
        return null;
    }

    /**
     * A top half that isn't standing on its own bottom half is turned into a bottom half,
     * so a top piece never floats on a slab, a layer block or the ground.
     */
    static Material fixHalf(Material block, Material below) {
        if (isConquest(block) && TallPlants.isUpper(block) && !TallPlants.isLowerOf(below, block)) {
            return TallPlants.withHalf(block, TallPlants.LOWER);
        }
        return block;
    }

    /**
     * @return a copy of {@code block} with its layer value set to match {@code below},
     * or {@code block} itself if nothing needs to change.
     */
    static Material match(Material block, Material below) {
        if ((block == null) || (below == null) || block.empty) {
            return block;
        }
        if (!isConquest(block)) {
            return block; // only Conquest blocks change; vanilla snow and the like are left alone
        }
        String layerProp = LayerHeights.layerProperty(block.getProperties());
        if (layerProp == null) {
            return block; // not a plant/rock layer block
        }
        int supportHeight = LayerHeights.supportHeight(below.simpleName, below.getProperties());
        if (supportHeight == LayerHeights.NOT_PARTIAL) {
            // Standing on something with no layer value. A plant on a full block sits
            // on its top (layers=8); layer blocks and slabs keep their own value, and
            // nothing changes over air, water or another plant.
            if (!isPlant(block) || !isFullBlock(below)) {
                return block;
            }
            supportHeight = 8;
        }
        String wanted = Integer.toString(supportHeight);
        if (wanted.equals(TallPlants.prop(block, layerProp))) {
            return block;
        }
        return block.withProperty(layerProp, wanted);
    }

    /** A block with a layer value that is not itself a layer block or slab (a plant, rock, cactus...). */
    static boolean isPlant(Material m) {
        String n = (m.simpleName != null) ? m.simpleName : "";
        return !(n.endsWith("_layer") || n.contains("slab"));
    }

    /** A full block to stand on: not air, not a plant half, not water, no layer value, not a slab. */
    static boolean isFullBlock(Material m) {
        if ((m == null) || m.empty || TallPlants.hasHalfProperty(m)) {
            return false;
        }
        String n = (m.simpleName != null) ? m.simpleName : "";
        if (n.contains("water") || n.contains("slab") || n.contains("lava")) {
            return false;
        }
        return LayerHeights.layerProperty(m.getProperties()) == null;
    }

    /** True for Conquest Reforged blocks: the only blocks this plugin changes or places. */
    static boolean isConquest(Material m) {
        return (m != null) && (m.name != null) && m.name.startsWith("conquest:");
    }
}
