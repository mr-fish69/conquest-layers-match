# Conquest Layer Match 1.1.0 – WorldPainter plugin

28 Dec 2026

## Overview

Conquest Layer Match makes Conquest Reforged plant and rock blocks take the exact layer value of the slab or layer block directly beneath them when a WorldPainter world is exported.

The usual setup is a 2-block-thick custom ground cover for the plants or rocks, plus a slab layer that replaces the bottom block of that cover. Without this plugin, the plant on top gets its `layers` value from the world’s height map, so it can float above or sink into the block under it. With the plugin, a plant on a `layers=5` block gets `layers=5`, and a plant on a bottom slab gets `layers=4`.

The plugin adds one paintable layer, **Conquest Layer Match**. It only affects areas where that layer is painted.

## Requirements

The plugin has been tested with WorldPainter 2.27.1 on Java 25, exporting to Minecraft 1.19–1.20.4.

| Requirement | Details |
| --- | --- |
| WorldPainter | 2.27.1 tested; needs the second-pass layer export API |
| Java | 17 or newer |
| Plugin loader | Required: WorldPainter rejects unsigned plugins, so the plugin must be loaded through a plugin loader |
| Slabify plugin | Supplies the slab layer that goes under the plants or rocks |
| Conquest Reforged | The exported world must be played with the mod installed |

## Installation

You must use Dude’s plugin loader to install Conquest Layer Match, because WorldPainter will not load unsigned plugins on its own.

Set up your plant or rock layer and slab layer as normal, then paint Conquest Layer Match over the same area before exporting.

1. **Create the plant or rock layer.** Add a custom ground cover layer, 2 blocks thick, using a Conquest plant or rock material with a `layers` property, for example `conquest:red_tulip`.
2. **Create the slab layer.** Add a Slabify slab layer for the block that goes under the plants.
3. **Paint both layers** where you want the plants or rocks.
4. **Paint Conquest Layer Match** over the same area. Painted areas show a see-through turquoise tint on the map. To cover the whole map, use **Edit > Global operations** and fill with the layer.
5. **Export** as normal. Plants and rocks on a layer block or slab now match the height of the block beneath them.

In a custom material, type the namespace once. `conquest:red_tulip` is correct; `conquest:conquest:red_tulip` is not a real block. If the material editor has a separate namespace box set to `conquest`, the name box should hold only `red_tulip`.

## How matching works

Any block with a `layers` (or `layer`) property takes its value from the block directly beneath it, as shown below.

| Block beneath | Value given to the plant or rock |
| --- | --- |
| Layer block, e.g. `conquest:grass_block_layer[layers=5]` | Same value: `layers=5` |
| Bottom slab (`type=bottom`) | `layers=4` |
| Top or double slab (`type=top` or `type=double`) | `layers=8` |
| Full block, e.g. sand, dirt or grass block | layers=8, so it sits on top of the block (layer blocks and slabs keep their own value) |
| Air, water or anything else | Unchanged; keeps WorldPainter’s height-map value |

The export runs in this order:

1. WorldPainter’s first pass places the ground cover layers.
2. The second pass runs layer exporters in order of layer priority. Slabify’s layer has priority 30; Conquest Layer Match has priority 95, so it should run after Slabify.
3. In every painted column, Conquest Layer Match checks from 3 blocks below the terrain height to 16 blocks above it, working upwards. Because it works upwards, each block copies the corrected block beneath it.

Whether WorldPainter really orders second-pass layers by priority has not been confirmed. If Slabify runs last, it may overwrite the matched values.

The plugin also takes part in WorldPainter’s earlier **carve** stage. There it clears the plants that exported Conquest plant ground covers placed in painted columns, so Slabify can put its layer blocks where those plants stood. In the later add-features stage the plants are put back on top of the finished ground, with the layer value of the block beneath. WorldPainter finishes the carve stage for every layer before any layer adds features.

### Tall plants and cacti

Every block of a multi-block plant ends up with the same layer value as its bottom block, and every bottom half gets its own top half directly above it.

- **Set `half: lower` on tall plant materials.** In the ground cover’s custom material, add the property `half` with the value `lower`, next to `layers`. Without it, WorldPainter exports the block with no `half` at all, the plugin can’t tell it’s a two-block plant, and Minecraft turns every piece into a bottom half.
- **Two-block plants** use `half=lower` for the bottom piece and `half=upper` for the top.
  - A top half that isn’t standing on the bottom half of the same plant is turned into a bottom half. This happens when the slab layer replaces the plant’s bottom block.
  - Every bottom half gets its top half placed directly above it, with the same layer value. The top goes into air, or replaces a stray half of any tall plant. A solid or unrelated block above is left alone, so that plant gets no top.
- **Cacti and other stacks** copy the value of the block beneath, so a whole stack matches its base. For example, 3 cactus blocks on a `layers=3` block all get `layers=3`. This only applies to blocks that have a `layers` property.

### Plants removed by the slab layer

Where Slabify places a low layer block (`layers` 1–3 in testing), it takes the plant’s place and the plant is lost. The plugin puts the plant back one block higher, standing on the layer block, with its layer value set to the layer block’s height.

- This only happens where the top block is a layer block or slab (`_layer` or `slab` in its name) with air above, and a plant ground cover is painted in that column.
- A tall plant gets both halves. A cactus gets the ground cover’s full thickness, e.g. 9 blocks.
- Nothing that is already there is overwritten, and nothing is placed on top of a cactus.
- Plants are also put back on bare full ground blocks (`layers=8`), such as a full block Slabify adds above the terrain with thickness 1.5. This only applies within 2 blocks of the terrain height, so tree tops and buildings never get grass.
- Where a plant stands at the height where at least 2 of its 4 neighbours have a layer block, Slabify couldn’t place the layer because the plant was in the way. The plugin adds the missing layer block (the neighbours’ most common layer block, at the average of their values) and moves the plant up onto it.
- Ground covers set not to export are ignored: their plants are never placed.
- Only Conquest Reforged blocks are changed or placed; vanilla snow and other blocks are left alone.

### Layer blocks Slabify skipped

When Slabify’s value is low (4 or less in testing) and a plant is already standing in the spot, Slabify leaves the plant there and places no layer block. The ground then rises in full-block steps with grass on the lower block. The plugin places those missing layer blocks itself, then puts the plants back on top:

1. It finds the layer blocks Slabify did place nearest the column (up to 24 blocks away), using only the nearest block type, such as `sand_layer` or `limestone_slab`.
2. From their heights it learns Slabify’s offset above the terrain, which comes from its thickness setting: 0 for the limestone slabs and +1.5 for the sand layers in testing. The offset snaps to the nearest quarter block.
3. It adds the offset to the column’s terrain height. The whole part gives the layer block’s height, and the fraction × 8 gives its value. A value that rounds to 8 is a whole step, so it places a full block of the block below instead.
4. It places into air, a plant’s spot, or the ground’s own top block (where Slabify normally swaps the top block for a slab), always on top of a full block and only where the Slabify layer is painted. Plants already standing there take the new block’s value.

Tested on Slabify’s own layer blocks, this matched what Slabify placed in 96.5% of columns, and every miss was out by one step.

## Troubleshooting

Most problems come from an old jar, a wrong block name or the export order. Find the symptom below.

| Problem | Likely cause | Fix |
| --- | --- | --- |
| Conquest Layer Match missing from the layer palette | The plugin didn’t load | Check the plugin loader’s messages |
| Plants still follow the height map after export | The layer isn’t painted there, the blocks use a property name other than layers, or Slabify runs after this plugin and overwrites them | Check the area is painted; check the block’s properties with F3 in Minecraft and add any other name to LAYER\_PROPERTIES in LayerHeights.java; if it still fails, the export order needs changing |
| Plants missing in Minecraft | Block name has the namespace twice, e.g. `conquest:conquest:red_tulip` | Use `conquest:red_tulip` |
| Loader error: `parsing descriptor JSON` | Old jar with a wrong plugin descriptor | Rebuild with the current descriptor (see Building from source) |
| Crash opening “except on”, or map goes blank when painting | Old jar with no layer icon or map renderer | Rebuild from the current source |

## Building from source

The project is a Maven build: run `mvn clean package` and the plugin is written to `target/ConquestLayerMatch-1.1.0.jar`.

It depends on WorldPainter’s **WPCore** module with `provided` scope, so WorldPainter supplies those classes at runtime. Do not depend on WPGUI: it pulls in the JIDE libraries, which are not in any public Maven repository. The `pom.xml` also excludes `com.jidesoft:*` as a safeguard. Set `worldpainter.version` in `pom.xml` to your installed WorldPainter version.

| File | Purpose |
| --- | --- |
| `ConquestLayerMatchPlugin.java` | Plugin entry point; registers the layer |
| `ConquestLayerMatch.java` | The paintable on/off layer, its icon and its map tint |
| `ConquestLayerMatchExporter.java` | Second-pass exporter that does the matching |
| `LayerHeights.java` | Works out the height of the block beneath; no WorldPainter dependency |
| `TallPlants.java` | Keeps the top and bottom halves of two-block plants paired |
| `LayerHeightsTest.java` | Plain-Java checks for `LayerHeights`; run its `main` method |
| `org.pepsoft.worldpainter.plugins` | Plugin descriptor read by WorldPainter and the plugin loader |

The plugin descriptor must be a single JSON object, not a list or plain text:

```json
{
  "name": "Conquest Layer Match",
  "version": "1.1.0",
  "classes": [
    "com.conquestlayermatch.ConquestLayerMatchPlugin"
  ]
}
```

Keep its `version` the same as `VERSION` in `ConquestLayerMatchPlugin.java` and `<version>` in `pom.xml`.
