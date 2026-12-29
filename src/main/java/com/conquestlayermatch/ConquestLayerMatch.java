package com.conquestlayermatch;

import org.pepsoft.worldpainter.Dimension;
import org.pepsoft.worldpainter.Platform;
import org.pepsoft.worldpainter.exporting.LayerExporter;
import org.pepsoft.worldpainter.layers.Layer;
import org.pepsoft.worldpainter.layers.exporters.ExporterSettings;
import org.pepsoft.worldpainter.layers.renderers.LayerRenderer;
import org.pepsoft.worldpainter.layers.renderers.TransparentColourRenderer;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/**
 * A paintable on/off layer. Wherever it is painted, plant and rock blocks that
 * have a "layers" property are adjusted on export so their layer value matches
 * the layer block or slab directly underneath them, instead of the value
 * WorldPainter worked out from the height map.
 */
public class ConquestLayerMatch extends Layer {

    public static final ConquestLayerMatch INSTANCE = new ConquestLayerMatch();

    private static final long serialVersionUID = 1L;

    private ConquestLayerMatch() {
        // id, name, description, data size, discrete, priority.
        // High priority so it is exported after the other second-pass layers.
        super("com.conquestlayermatch.ConquestLayerMatch",
                "Conquest Layer Match",
                "Makes plant/rock layers match the layer value of the slab or layer block beneath them",
                DataSize.BIT, false, 95);
    }

    @Override
    public Class<? extends LayerExporter> getExporterType() {
        return ConquestLayerMatchExporter.class;
    }

    @Override
    public ConquestLayerMatchExporter getExporter(Dimension dimension, Platform platform, ExporterSettings settings) {
        return new ConquestLayerMatchExporter(dimension, platform, settings);
    }

    /**
     * WorldPainter shows this in the layer palette and in menus such as "except on".
     * Drawn in code so no image file is needed: a stone-coloured layer block with
     * a green plant sitting on top of it.
     */
    @Override
    public BufferedImage getIcon() {
        return ICON;
    }

    private static BufferedImage createIcon() {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
            // Layer block (bottom half)
            g.setColor(new Color(0x8C8C84));
            g.fillRect(1, 9, 14, 6);
            g.setColor(new Color(0x5E5E58));
            g.drawRect(1, 9, 13, 5);
            // Plant on top
            g.setColor(new Color(0x3F9E3A));
            g.fillRect(7, 3, 2, 6);
            g.fillRect(4, 5, 3, 2);
            g.fillRect(9, 4, 3, 2);
            g.setColor(new Color(0x2B6E28));
            g.drawLine(7, 2, 8, 2);
        } finally {
            g.dispose();
        }
        return image;
    }

    private static final BufferedImage ICON = createIcon();

    /**
     * Tells WorldPainter how to draw this layer on the map: a see-through
     * turquoise tint wherever it is painted. Without this the map view can't
     * draw tiles that contain the layer.
     */
    @Override
    public LayerRenderer getRenderer() {
        return RendererHolder.RENDERER;
    }

    /** Created on first use, and kept out of the saved world (not a serialised field). */
    private static final class RendererHolder {
        static final LayerRenderer RENDERER = new TransparentColourRenderer(0x00C8B4);
    }

    /** Keep the layer a singleton when worlds are loaded from disk. */
    private Object readResolve() {
        return INSTANCE;
    }
}
