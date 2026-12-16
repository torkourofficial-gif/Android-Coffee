# Gingerbread (Android 2.3.x)

This folder contains the PNG resources used by the Gingerbread interface. Keep all assets specific to this Android generation here. Shared Java ME source belongs in the repository's top-level `src/` folder, not inside this resource folder.

The wallpaper animation is currently drawn procedurally by the MIDlet; the PNGs here are app icons, dock elements, and status indicators available for the UI.

## NetBeans resource packaging

The original PNG collection remains in this folder. Matching copies are also kept in `src/gingerbread/` because a standard NetBeans Java ME project packages resources from its source tree. The MIDlet loads them from `/gingerbread/` in the JAR. If an image is replaced, update both copies.
