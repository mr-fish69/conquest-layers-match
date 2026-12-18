# Conquest Layer Match – WorldPainter plugin

Normally, when you export a Conquest Reforged plant or rock layer (a 2-thick custom
ground cover with a slab/layer block in the bottom), WorldPainter sets the plant's
`layers` value from the height map. This plugin changes that: the plant or rock
copies the exact layer value of the block directly underneath it.

| Block underneath                         | Plant/rock gets |
|------------------------------------------|-----------------|
| layer block, e.g. `..._layer[layers=5]`   | `layers=5`      |
| bottom slab                              | `layers=4`      |
| top or double slab                       | `layers=8`      |
| anything else (full block, air…)         | left as WorldPainter set it |

## How to use

1. Build the jar (`mvn package`) and put it in WorldPainter's `plugins` folder.
2. Restart WorldPainter. A new layer called **Conquest Layer Match** appears in the layer palette.
3. Paint it wherever you want plants and rocks to match the block underneath. To cover the
   whole map, use **Edit > Global operations** and fill with the layer.
4. Set up your plant/rock ground cover and slab layer as you normally would, then export.

## How it works

The layer exports in WorldPainter's second pass (the ADD_FEATURES stage), after all the
ground cover has been placed. For each painted column it checks from 3 blocks below
the terrain height to 8 blocks above, working upwards. Any block with a `layers` (or
`layer`) property that sits on a layer block or a slab gets its value set to match.
Because it works upwards, the top half of a tall plant follows the bottom half.

## Files

- `ConquestLayerMatchPlugin` – plugin entry point; registers the layer
- `ConquestLayerMatch` – the paintable on/off layer
- `ConquestLayerMatchExporter` – does the matching during export
- `LayerHeights` – works out how tall the block underneath is (no WorldPainter dependency)
- `src/main/resources/org.pepsoft.worldpainter.plugins` – tells WorldPainter which class to load
