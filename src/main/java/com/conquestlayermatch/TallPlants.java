package com.conquestlayermatch;

import org.pepsoft.minecraft.Material;

/**
 * Helpers for two-block plants that use {@code half=lower} (the bottom, the plant's
 * base model) and {@code half=upper} (the top piece), as Conquest Reforged and vanilla do.
 */
final class TallPlants {

    static final String HALF = "half";
    static final String LOWER = "lower";
    static final String UPPER = "upper";

    private TallPlants() {
    }

    static boolean isLower(Material m) {
        return hasHalf(m, LOWER);
    }

    static boolean isUpper(Material m) {
        return hasHalf(m, UPPER);
    }

    /** @return true if {@code below} is the bottom half of the same plant as {@code top}. */
    static boolean isLowerOf(Material below, Material top) {
        return isLower(below) && (top != null) && below.name.equals(top.name);
    }

    static Material withHalf(Material m, String half) {
        return half.equals(prop(m, HALF)) ? m : m.withProperty(HALF, half);
    }

    /**
     * The block that should sit above bottom half {@code lower}: its own top half,
     * with the same layer value. Placed into air, or over a stray half of any tall plant;
     * anything else above is left alone (there is no room for the top).
     *
     * @return the block to put above, or {@code above} itself if nothing should change
     */
    static Material topFor(Material lower, Material above) {
        if ((above != null) && !above.empty && (prop(above, HALF) == null)) {
            return above; // a solid or unrelated block: don't overwrite it
        }
        Material top = withHalf(lower, UPPER);
        String layerProp = LayerHeights.layerProperty(lower.getProperties());
        if ((layerProp != null) && (prop(lower, layerProp) != null)) {
            top = top.withProperty(layerProp, prop(lower, layerProp));
        }
        return top.equals(above) ? above : top;
    }

    /**
     * Reads a property from the block's property map. WorldPainter's own
     * {@code Material.getProperty(String)} returned nothing for Conquest blocks in
     * testing, while the map has every property, so the map is used everywhere.
     */
    static String prop(Material m, String name) {
        if (m == null) {
            return null;
        }
        java.util.Map<String, String> props = m.getProperties();
        return (props != null) ? props.get(name) : null;
    }

    static boolean hasHalfProperty(Material m) {
        return prop(m, HALF) != null;
    }

    private static boolean hasHalf(Material m, String half) {
        return (m != null) && !m.empty && half.equals(prop(m, HALF));
    }
}
