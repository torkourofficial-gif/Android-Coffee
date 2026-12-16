# Android Coffee — Gingerbread UI

This folder contains the first Android Coffee interface module: a Java ME / MIDP 2.0 recreation inspired by Android 2.3 Gingerbread.

## Current prototype

- 5 horizontally swipeable home pages (left/right keys also work).
- Black Gingerbread-style status bar.
- Google search widget.
- Bottom dock with phone, app drawer and browser shortcuts.
- Animated neon-beam wallpaper drawn procedurally, so it does not need a large animated image.
- Simple app shortcut pages.
- UI prototype only: shortcuts and status indicators are visual placeholders; this does not launch Android APKs or read the host phone's real battery/network state.

## Source

- `src/AndroidCoffeeGingerbread.java`

## Build in NetBeans

Create a Java ME MIDP 2.0 project and add the source file to its source tree. Set the MIDlet class to:

`AndroidCoffeeGingerbread`

The target screen is portrait and designed around 240×320, while the canvas adapts to other dimensions. The code intentionally uses basic MIDP Canvas drawing and avoids Android APIs.

## Future version modules

Keep each Android generation isolated beside this folder, for example:

- `ice_cream_sandwich/`
- `jelly_bean/`
- `kitkat/`

A shared launcher/version selector can be added at the project root later.
