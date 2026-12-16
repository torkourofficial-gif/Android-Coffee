# Gingerbread (Android 2.3.x)

This folder contains the PNG resources and original `nexuswallpaper.gif` used by the Gingerbread interface. Keep all assets specific to this Android generation here. Shared Java ME source belongs in the repository's top-level `src/` folder, not inside this resource folder.

The MIDlet decodes `nexuswallpaper.gif` at runtime using `androidcoffee.GifPlayer`; no pre-rendered wallpaper frames are required. The PNGs are app icons, dock elements, and status indicators.

## NetBeans resource packaging

The original PNG collection remains in this folder. Matching copies are also kept in `src/gingerbread/` because a standard NetBeans Java ME project packages resources from its source tree. The MIDlet loads them from `/gingerbread/` in the JAR. If an image is replaced, update both copies.
