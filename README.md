# Android Coffee

Android Coffee is a Java ME launcher prototype designed around classic Android interfaces. Each Android generation has its own resource folder; Java source stays in the NetBeans source tree.

## Layout

- `src/androidcoffee/AndroidCoffeeGingerbread.java` — Gingerbread MIDlet and launcher UI.\n- `src/androidcoffee/GifPlayer.java` — native MIDP GIF89a decoder/player (LZW, frame composition, disposal, timing, scaling and dark gradient).
- `gingerbread/` — PNG resources for the Android 2.3 Gingerbread interface.
- `ice_cream_sandwich/`, `jelly_bean/`, `kitkat/` — reserved resource folders for future interface modules.

The current UI is a Gingerbread prototype. The wallpaper GIF is decoded and animated inside the MIDlet; it is not pre-converted into PNG frames. Future versions should be implemented as separate UI modules rather than replacing Gingerbread assets or code.