package androidcoffee;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import javax.microedition.lcdui.Image;
import javax.microedition.lcdui.Graphics;

/**
 * Small GIF89a player for MIDP 2.0 / CLDC 1.1.
 * Decodes one composited frame at a time; no ImageIO or desktop APIs.
 */
final class GifPlayer {
    private final String resource;
    private final int targetWidth;
    private final int targetHeight;
    private final int topDarkening;
    private final int bottomDarkening;

    private DataInputStream in;
    private int screenWidth;
    private int screenHeight;
    private int[] globalPalette;
    private int backgroundColor;
    private int[] canvas;
    private int previousDisposal;
    private int previousLeft;
    private int previousTop;
    private int previousWidth;
    private int previousHeight;
    private int[] previousCanvas;
    private int gceDisposal;
    private int gceDelay;
    private int gceTransparent = -1;
    private int frameDelay = 100;
    private boolean finished;
    private final int[] outputPixels;
    private final Image outputImage;
    private final Graphics outputGraphics;

    GifPlayer(String resource, int width, int height,
              int topDarkening, int bottomDarkening) throws IOException {
        this.resource = resource;
        this.targetWidth = width;
        this.targetHeight = height;
        this.topDarkening = topDarkening;
        this.bottomDarkening = bottomDarkening;
        this.outputPixels = new int[width * height];
        this.outputImage = Image.createImage(width, height);
        this.outputGraphics = outputImage.getGraphics();
        open();
    }

    int getFrameDelay() {
        return frameDelay;
    }

    synchronized Image nextFrame() throws IOException {
        if (finished) return null;
        applyPreviousDisposal();

        while (true) {
            int marker = readByte();
            if (marker < 0) {
                finished = true;
                return null;
            }
            if (marker == 0x3B) {
                finished = true;
                return null;
            }
            if (marker == 0x21) {
                readExtension();
            } else if (marker == 0x2C) {
                return readImage();
            } else {
                throw new IOException("Invalid GIF block: " + marker);
            }
        }
    }

    synchronized void rewind() throws IOException {
        close();
        open();
    }

    synchronized void close() {
        if (in != null) {
            try { in.close(); } catch (IOException ignored) { }
            in = null;
        }
    }

    private void open() throws IOException {
        InputStream stream = getClass().getResourceAsStream(resource);
        if (stream == null) throw new IOException("Missing GIF resource: " + resource);
        in = new DataInputStream(stream);
        int a = readByte();
        int b = readByte();
        int c = readByte();
        int d = readByte();
        int e = readByte();
        int f = readByte();
        if (a != 'G' || b != 'I' || c != 'F'
                || d != '8' || (e != '7' && e != '9') || f != 'a') {
            throw new IOException("Not a GIF87a/GIF89a file");
        }

        screenWidth = readShort();
        screenHeight = readShort();
        int packed = readByte();
        int backgroundIndex = readByte();
        readByte(); // pixel aspect ratio
        globalPalette = null;
        if ((packed & 0x80) != 0) {
            globalPalette = readPalette(1 << ((packed & 7) + 1));
        }
        backgroundColor = 0xFF000000;
        if (globalPalette != null && backgroundIndex >= 0
                && backgroundIndex < globalPalette.length) {
            backgroundColor = globalPalette[backgroundIndex];
        }

        canvas = new int[screenWidth * screenHeight];
        fill(canvas, backgroundColor);
        previousDisposal = 0;
        previousCanvas = null;
        gceDisposal = 0;
        gceDelay = 10;
        gceTransparent = -1;
        finished = false;
    }

    private void readExtension() throws IOException {
        int label = readByte();
        if (label == 0xF9) {
            int size = readByte();
            if (size > 0) {
                int packed = readByte();
                gceDisposal = (packed >> 2) & 7;
                gceDelay = readShort();
                int transparent = readByte();
                gceTransparent = ((packed & 1) != 0) ? transparent : -1;
                int remaining = size - 4;
                while (remaining-- > 0) readByte();
            }
            skipSubBlocks();
        } else {
            // Comments, application extensions, and plain-text extensions.
            skipSubBlocks();
        }
    }

    private Image readImage() throws IOException {
        int left = readShort();
        int top = readShort();
        int width = readShort();
        int height = readShort();
        int packed = readByte();
        int[] palette = ((packed & 0x80) != 0)
                ? readPalette(1 << ((packed & 7) + 1)) : globalPalette;
        if (palette == null) throw new IOException("GIF image has no color table");

        boolean interlaced = (packed & 0x40) != 0;
        int minimumCodeSize = readByte();
        byte[] compressed = readSubBlocks();

        if (gceDisposal == 3) {
            previousCanvas = new int[canvas.length];
            System.arraycopy(canvas, 0, previousCanvas, 0, canvas.length);
        } else {
            previousCanvas = null;
        }

        byte[] indices = decodeLzw(compressed, minimumCodeSize, width * height);
        drawIndices(indices, palette, left, top, width, height,
                    interlaced, gceTransparent);

        previousLeft = left;
        previousTop = top;
        previousWidth = width;
        previousHeight = height;
        previousDisposal = gceDisposal;
        frameDelay = gceDelay <= 0 ? 100 : gceDelay * 10;

        // Graphic Control Extensions apply to exactly one image.
        gceDisposal = 0;
        gceDelay = 10;
        gceTransparent = -1;
        return makeImage();
    }

    private void drawIndices(byte[] indices, int[] palette, int left, int top,
                             int width, int height, boolean interlaced,
                             int transparent) {
        int sourceRow = 0;
        if (interlaced) {
            int[] starts = {0, 4, 2, 1};
            int[] steps = {8, 8, 4, 2};
            int pass;
            for (pass = 0; pass < 4; pass++) {
                int y;
                for (y = starts[pass]; y < height; y += steps[pass]) {
                    drawRow(indices, sourceRow++, palette, left, top + y,
                            width, transparent);
                }
            }
        } else {
            int y;
            for (y = 0; y < height; y++) {
                drawRow(indices, sourceRow++, palette, left, top + y,
                        width, transparent);
            }
        }
    }

    private void drawRow(byte[] indices, int sourceRow, int[] palette,
                         int left, int y, int width, int transparent) {
        if (y < 0 || y >= screenHeight) return;
        int x;
        for (x = 0; x < width; x++) {
            int dx = left + x;
            if (dx < 0 || dx >= screenWidth) continue;
            int index = indices[sourceRow * width + x] & 255;
            if (index != transparent && index < palette.length) {
                canvas[y * screenWidth + dx] = palette[index];
            }
        }
    }

    private void applyPreviousDisposal() {
        if (previousDisposal == 2) {
            int y;
            for (y = 0; y < previousHeight; y++) {
                int py = previousTop + y;
                if (py < 0 || py >= screenHeight) continue;
                int x;
                for (x = 0; x < previousWidth; x++) {
                    int px = previousLeft + x;
                    if (px >= 0 && px < screenWidth) {
                        canvas[py * screenWidth + px] = backgroundColor;
                    }
                }
            }
        } else if (previousDisposal == 3 && previousCanvas != null) {
            System.arraycopy(previousCanvas, 0, canvas, 0, canvas.length);
        }
        previousCanvas = null;
    }

    private Image makeImage() {
        // Scale-to-fill, cropping the excess around the center (no stretching).
        int scaledWidth;
        int scaledHeight;
        if (targetWidth * screenHeight >= targetHeight * screenWidth) {
            scaledWidth = targetWidth;
            scaledHeight = (screenHeight * targetWidth + screenWidth / 2) / screenWidth;
        } else {
            scaledHeight = targetHeight;
            scaledWidth = (screenWidth * targetHeight + screenHeight / 2) / screenHeight;
        }
        int cropX = (scaledWidth - targetWidth) / 2;
        int cropY = (scaledHeight - targetHeight) / 2;
        int[] output = outputPixels;
        int y;
        for (y = 0; y < targetHeight; y++) {
            int sy = (y + cropY) * screenHeight / scaledHeight;
            int factor = 255 - topDarkening
                    - (bottomDarkening * y / (targetHeight > 1 ? targetHeight - 1 : 1));
            int x;
            for (x = 0; x < targetWidth; x++) {
                int sx = (x + cropX) * screenWidth / scaledWidth;
                int color = canvas[sy * screenWidth + sx];
                int red = ((color >> 16) & 255) * factor / 255;
                int green = ((color >> 8) & 255) * factor / 255;
                int blue = (color & 255) * factor / 255;
                output[y * targetWidth + x] = 0xFF000000
                        | (red << 16) | (green << 8) | blue;
            }
        }
        outputGraphics.drawRGB(output, 0, targetWidth, 0, 0,
                               targetWidth, targetHeight, false);
        return outputImage;
    }

    private int[] readPalette(int count) throws IOException {
        int[] palette = new int[count];
        int i;
        for (i = 0; i < count; i++) {
            int red = readByte();
            int green = readByte();
            int blue = readByte();
            palette[i] = 0xFF000000 | (red << 16) | (green << 8) | blue;
        }
        return palette;
    }

    private byte[] readSubBlocks() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        while (true) {
            int size = readByte();
            if (size <= 0) break;
            int i;
            for (i = 0; i < size; i++) out.write(readByte());
        }
        return out.toByteArray();
    }

    private void skipSubBlocks() throws IOException {
        while (true) {
            int size = readByte();
            if (size <= 0) return;
            int remaining = size;
            while (remaining-- > 0) readByte();
        }
    }

    private int readByte() throws IOException {
        return in.read();
    }

    private int readShort() throws IOException {
        int low = readByte();
        int high = readByte();
        if (low < 0 || high < 0) throw new IOException("Unexpected end of GIF");
        return low | (high << 8);
    }

    private static void fill(int[] pixels, int color) {
        int i;
        for (i = 0; i < pixels.length; i++) pixels[i] = color;
    }

    private static byte[] decodeLzw(byte[] data, int minimumCodeSize, int expected)
            throws IOException {
        if (minimumCodeSize < 2 || minimumCodeSize > 8) {
            throw new IOException("Unsupported GIF LZW code size");
        }
        int clearCode = 1 << minimumCodeSize;
        int endCode = clearCode + 1;
        int[] prefix = new int[4096];
        byte[] suffix = new byte[4096];
        int base;
        for (base = 0; base < clearCode; base++) suffix[base] = (byte) base;
        byte[] stack = new byte[4097];
        byte[] output = new byte[expected];
        int codeSize = minimumCodeSize + 1;
        int nextCode = endCode + 1;
        int oldCode = -1;
        int first = 0;
        int bitPosition = 0;
        int outPosition = 0;

        while (outPosition < expected) {
            int code = readCode(data, bitPosition, codeSize);
            if (code < 0) break;
            bitPosition += codeSize;

            if (code == clearCode) {
                codeSize = minimumCodeSize + 1;
                nextCode = endCode + 1;
                oldCode = -1;
                continue;
            }
            if (code == endCode) break;

            int incoming = code;
            int stackSize = 0;
            if (code >= nextCode) {
                if (oldCode < 0 || code != nextCode) {
                    throw new IOException("Invalid GIF LZW stream");
                }
                stack[stackSize++] = (byte) first;
                code = oldCode;
            }

            while (code >= clearCode) {
                if (code >= nextCode || stackSize >= 4096) {
                    throw new IOException("Corrupt GIF LZW dictionary");
                }
                stack[stackSize++] = suffix[code];
                code = prefix[code];
            }
            first = suffix[code] & 255;
            stack[stackSize++] = (byte) first;

            while (stackSize > 0 && outPosition < expected) {
                output[outPosition++] = stack[--stackSize];
            }

            if (oldCode >= 0 && nextCode < 4096) {
                prefix[nextCode] = oldCode;
                suffix[nextCode] = (byte) first;
                nextCode++;
                if (nextCode == (1 << codeSize) && codeSize < 12) codeSize++;
            }
            oldCode = incoming;
        }

        if (outPosition != expected) {
            throw new IOException("Incomplete GIF image data");
        }
        return output;
    }

    private static int readCode(byte[] data, int bitPosition, int size) {
        if (bitPosition < 0 || bitPosition + size > data.length * 8) return -1;
        int value = 0;
        int bit;
        for (bit = 0; bit < size; bit++) {
            int position = bitPosition + bit;
            if ((data[position >> 3] & (1 << (position & 7))) != 0) {
                value |= 1 << bit;
            }
        }
        return value;
    }
}
