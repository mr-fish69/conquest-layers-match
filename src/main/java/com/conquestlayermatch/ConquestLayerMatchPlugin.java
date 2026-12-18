package com.conquestlayermatch;

import org.pepsoft.worldpainter.layers.Layer;
import org.pepsoft.worldpainter.plugins.AbstractPlugin;
import org.pepsoft.worldpainter.plugins.LayerProvider;

import java.util.Collections;
import java.util.List;

/**
 * Plugin entry point. Registers the Conquest Layer Match layer with WorldPainter.
 */
public class ConquestLayerMatchPlugin extends AbstractPlugin implements LayerProvider {

    public static final String NAME = "Conquest Layer Match";
    public static final String VERSION = "1.0.0";

    public ConquestLayerMatchPlugin() {
        super(NAME, VERSION);
    }

    @Override
    public List<Layer> getLayers() {
        return Collections.singletonList(ConquestLayerMatch.INSTANCE);
    }
}
