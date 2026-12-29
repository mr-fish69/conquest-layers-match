package com.conquestlayermatch;

import java.util.Map;

/**
 * Pure logic (no WorldPainter classes) for working out how tall a supporting
 * block is, in eighths of a block, and which "layers"-style property a block uses.
 * Kept separate so it can be unit tested without WorldPainter on the classpath.
 */
public final class LayerHeights {

    /** Property names that hold a 1-8 layer value (Conquest uses "layers", like vanilla snow). */
    public static final String[] LAYER_PROPERTIES = {"layers", "layer"};

    /** Value meaning "not a partial support block". */
    public static final int NOT_PARTIAL = -1;

    private LayerHeights() {
    }

    /**
     * @return the name of the layer-count property this block has, or {@code null} if it has none.
     */
    public static String layerProperty(Map<String, String> properties) {
        if (properties == null) {
            return null;
        }
        for (String name : LAYER_PROPERTIES) {
            if (properties.containsKey(name)) {
                return name;
            }
        }
        return null;
    }

    /**
     * Height of the top surface of a supporting block, in eighths of a block (1-8).
     * <ul>
     *     <li>A layer block (e.g. {@code conquest:..._layer[layers=5]}) returns its layer value.</li>
     *     <li>A bottom slab returns 4; a top or double slab returns 8.</li>
     *     <li>Anything else returns {@link #NOT_PARTIAL}.</li>
     * </ul>
     *
     * @param simpleName block name without namespace, e.g. {@code "limestone_slab"}
     * @param properties the block's properties (may be null)
     */
    public static int supportHeight(String simpleName, Map<String, String> properties) {
        if (properties == null) {
            return NOT_PARTIAL;
        }
        String layerProp = layerProperty(properties);
        if (layerProp != null) {
            try {
                int value = Integer.parseInt(properties.get(layerProp).trim());
                return clamp(value);
            } catch (NumberFormatException | NullPointerException e) {
                return NOT_PARTIAL;
            }
        }
        String type = properties.get("type");
        if ((type != null) && (simpleName != null) && simpleName.contains("slab")) {
            switch (type) {
                case "bottom":
                    return 4;
                case "top":
                case "double":
                    return 8;
                default:
                    return NOT_PARTIAL;
            }
        }
        return NOT_PARTIAL;
    }

    private static int clamp(int value) {
        return Math.max(1, Math.min(8, value));
    }
}
