package com.conquestlayermatch;

import java.util.HashMap;
import java.util.Map;

/** Plain-Java checks (no JUnit needed): run main(), it throws if anything is wrong. */
public class LayerHeightsTest {

    public static void main(String[] args) {
        check(LayerHeights.supportHeight("limestone_layer", props("layers", "5")), 5, "layer block");
        check(LayerHeights.supportHeight("limestone_layer", props("layers", "8")), 8, "full layer block");
        check(LayerHeights.supportHeight("limestone_slab", props("type", "bottom")), 4, "bottom slab");
        check(LayerHeights.supportHeight("limestone_slab", props("type", "top")), 8, "top slab");
        check(LayerHeights.supportHeight("limestone_slab", props("type", "double")), 8, "double slab");
        check(LayerHeights.supportHeight("grass_block", props("snowy", "false")), LayerHeights.NOT_PARTIAL, "full block");
        check(LayerHeights.supportHeight("oak_trapdoor", props("type", "bottom")), LayerHeights.NOT_PARTIAL, "non-slab with type");
        check(LayerHeights.supportHeight("stone", null), LayerHeights.NOT_PARTIAL, "no properties");
        if (!"layers".equals(LayerHeights.layerProperty(props("layers", "3")))) throw new AssertionError("layerProperty");
        if (LayerHeights.layerProperty(props("type", "bottom")) != null) throw new AssertionError("layerProperty null");
        System.out.println("All LayerHeights checks passed");
    }

    private static Map<String, String> props(String k, String v) {
        Map<String, String> m = new HashMap<>();
        m.put(k, v);
        return m;
    }

    private static void check(int actual, int expected, String what) {
        if (actual != expected) {
            throw new AssertionError(what + ": expected " + expected + " but got " + actual);
        }
    }
}
