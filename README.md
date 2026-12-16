# Android Coffee

Android Coffee is a Java ME launcher prototype designed around classic Android interfaces. Each Android generation has its own resource folder; Java source stays in the NetBeans source tree.

## Layout

- `src/androidcoffee/AndroidCoffeeGingerbread.java` — MIDlet source, outside the version asset folder so NetBeans can compile it normally.
- `gingerbread/` — PNG resources for the Android 2.3 Gingerbread interface.
- `ice_cream_sandwich/`, `jelly_bean/`, `kitkat/` — reserved resource folders for future interface modules.

The current UI is a Gingerbread prototype. Future versions should be implemented as separate UI modules rather than replacing Gingerbread assets or code.