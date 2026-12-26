## Vehicle mesh

**[Citroen C1](https://sketchfab.com/3d-models/citroen-c1-334053c217c749c2ab12f664050c9435)** by [3DDomino](https://sketchfab.com/3DDomino), licensed under [Creative Commons Attribution 4.0 International](https://creativecommons.org/licenses/by/4.0/).

The source three-door GLB was obtained through [Objaverse](https://huggingface.co/datasets/allenai/objaverse/resolve/main/glbs/000-035/334053c217c749c2ab12f664050c9435.glb). The derived mesh in `native/tools/car.json` uses quantization, simplified geometry, new materials, separated wheels, side trim, optional rear doors and model-specific grilles and badges. The adaptations are shared under the same CC BY 4.0 license. No endorsement is implied. To regenerate from the GLB with Python and NumPy, run `python3 native/tools/convert.py /path/to/334053c217c749c2ab12f664050c9435.glb` from the repository root.

## Vehicle identification

The Citroën, Peugeot and Toyota marks in the native launcher are historic emblems from Carlogos.org, shown without the accompanying wordmarks. See [Citroën 2009](https://www.carlogos.org/car-logos/citroen-logo-2009.png), [Peugeot 2010](https://www.carlogos.org/car-logos/peugeot-logo-2010.png) and [Toyota 2005](https://www.carlogos.org/car-logos/toyota-logo-2005.png). The marks belong to their respective owners. They identify the selected vehicle profile. This independent project is unaffiliated with the manufacturers.

The Kotlin renderer reads compact mesh files from native/app/src/main/assets. To regenerate them from the attributed JSON above, run `python3 native/tools/pack.py`. The two sibling vehicles are adaptations of the C1 model.

## 2.1 studio rendering and controls

Version 2.1.2 uses AI-generated studio illustrations for the three-door and five-door C1, Aygo and 107. These are approximations, and trim details may differ from a particular vehicle. Paint and contact shadows are applied on the device. The interactive views continue to use the credited 3DDomino mesh. The Blender script in native/tools produced the older 2.1.0 artwork.

The Android Auto glyph is from [Simple Icons 11.15.0](https://github.com/simple-icons/simple-icons/blob/11.15.0/icons/androidauto.svg). Android Auto and CarPlay are trademarks of Google and Apple respectively. The launcher provides shortcuts to third-party apps and is independent of those brands.

## Archived 2.2 showroom

Since 2.2.5 the launcher uses the credited mesh in all layouts. The legacy PNG and WebP files remain in the source archive and are excluded from the APK.

The six body renders and corresponding floor views in `native/app/src/main/assets/showroom` adapt the same 3DDomino C1 credited above. They retain the CC BY 4.0 licence. The renders use the geometry before mobile vertex reduction, with custom studio lighting, paint, glazing, trim and alternate badges. The GIFs show the model in the launcher with simulated data.

To rebuild from the credited GLB, run these commands from the repository root with Blender 4.3 and ImageMagick installed. Use an empty output directory.

```sh
mkdir -p /tmp/c1-studio
blender -b -t 4 -P native/tools/showroom.py -- /path/to/source.glb /tmp/c1-studio
sh native/tools/encode-showroom.sh /tmp/c1-studio
```
