package androidcoffee;

import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import javax.microedition.lcdui.Font;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import java.io.IOException;

/**
 * Android Coffee - Gingerbread launcher UI prototype.
 * MIDP 2.0 / CLDC 1.1. UI-only: no real Android apps are launched.
 */
public final class AndroidCoffeeGingerbread extends MIDlet {
    private GingerbreadCanvas canvas;

    public void startApp() {
        if (canvas == null) {
            canvas = new GingerbreadCanvas();
        }
        Display.getDisplay(this).setCurrent(canvas);
        canvas.resume();
    }

    public void pauseApp() {
        if (canvas != null) {
            canvas.pause();
        }
    }

    public void destroyApp(boolean unconditional) {
        if (canvas != null) {
            canvas.pause();
        }
    }

    private static final class GingerbreadCanvas extends Canvas implements Runnable {
        private static final int PAGE_COUNT = 5;
        private int page = 2;
        private int animation = 0;
        private int slide = 0;
        private int targetSlide = 0;
        private int touchX = -1;
        private int touchY = -1;
        private boolean running;
        private Thread animator;
        private final Font small = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_SMALL);
        private final Font normal = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_MEDIUM);
        private final Font bold = Font.getFont(Font.FACE_SYSTEM, Font.STYLE_BOLD, Font.SIZE_MEDIUM);
        private final Image[] appIcons = new Image[8];
        private Image phoneDock;
        private Image appDrawerDock;
        private Image browserDock;
        private Image dockBackground;
        private Image batteryIcon;
        private Image signalIcon;
        private boolean wifiAvailable;

        GingerbreadCanvas() {
            setFullScreenMode(true);
            appIcons[0] = loadAsset("sms.png", 48, 48);
            appIcons[1] = loadAsset("browser.png", 48, 48);
            appIcons[2] = loadAsset("music.png", 48, 48);
            appIcons[3] = loadAsset("gallery.png", 48, 48);
            appIcons[4] = loadAsset("contacts.png", 48, 48);
            appIcons[5] = loadAsset("calendar.png", 48, 48);
            appIcons[6] = loadAsset("settings.png", 48, 48);
            appIcons[7] = loadAsset("video_recorder.png", 48, 48);
            phoneDock = loadAsset("phone_dock.png", 48, 48);
            appDrawerDock = loadAsset("launcher_dock.png", 48, 48);
            browserDock = loadAsset("browser.png", 48, 48);
            dockBackground = loadAssetOriginal("dock.png");
            batteryIcon = loadAsset("stat_sys_battery_unknown (1).png", 12, 16);
            signalIcon = loadAsset("stat_sys_r_signal_0_cdma.png", 16, 16);
            wifiAvailable = detectWifiSupport();
        }

        private Image loadAssetOriginal(String name) {
            try {
                return Image.createImage("/gingerbread/" + name);
            } catch (IOException e) {
                return null;
            }
        }

        private Image loadAsset(String name, int width, int height) {
            Image original = loadAssetOriginal(name);
            return original == null ? null : scaleImage(original, width, height);
        }

        /* MIDP has no drawImage scaling operation: use nearest-neighbour RGB scaling. */
        private Image scaleImage(Image source, int width, int height) {
            int sw = source.getWidth();
            int sh = source.getHeight();
            int[] sourcePixels = new int[sw * sh];
            int[] scaledPixels = new int[width * height];
            source.getRGB(sourcePixels, 0, sw, 0, 0, sw, sh);
            int x;
            int y;
            for (y = 0; y < height; y++) {
                int sy = y * sh / height;
                for (x = 0; x < width; x++) {
                    int sx = x * sw / width;
                    scaledPixels[y * width + x] = sourcePixels[sy * sw + sx];
                }
            }
            return Image.createRGBImage(scaledPixels, width, height, true);
        }

        private void drawAsset(Graphics g, Image img, int centerX, int centerY) {
            if (img != null) {
                g.drawImage(img, centerX, centerY, Graphics.HCENTER | Graphics.VCENTER);
            }
        }

        /* MIDP has no standard Wi-Fi hardware query. Allow a JBed property override;
           the HTC S730 is known to include Wi-Fi. */
        private boolean detectWifiSupport() {
            String setting = System.getProperty("androidcoffee.wifi");
            if (setting != null) {
                return "true".equalsIgnoreCase(setting) || "1".equals(setting);
            }
            String platform = System.getProperty("microedition.platform");
            return platform != null && platform.toUpperCase().indexOf("S730") >= 0;
        }

        void resume() {
            if (!running) {
                running = true;
                animator = new Thread(this);
                animator.start();
            }
        }

        void pause() {
            running = false;
            animator = null;
        }

        public void run() {
            Thread self = Thread.currentThread();
            long previous = System.currentTimeMillis();
            while (running && animator == self) {
                long now = System.currentTimeMillis();
                long elapsed = now - previous;
                previous = now;
                if (elapsed > 60) elapsed = 60;
                animation = (animation + (int)(elapsed / 24)) % 360;

                // Ease toward the selected page instead of moving in coarse 12px jumps.
                int distance = targetSlide - slide;
                if (distance != 0) {
                    int step = distance / 4;
                    if (step == 0) step = distance > 0 ? 1 : -1;
                    slide += step;
                    if (Math.abs(targetSlide - slide) <= 1) slide = targetSlide;
                }
                repaint();
                try {
                    Thread.sleep(25); // ~40 updates/sec; capped to keep older phones responsive.
                } catch (InterruptedException e) {
                    // The MIDlet is pausing.
                }
            }
        }

        protected void paint(Graphics g) {
            int w = getWidth();
            int h = getHeight();
            drawWallpaper(g, w, h);
            g.translate(-slide, 0);
            for (int p = 0; p < PAGE_COUNT; p++) {
                int x = p * w;
                drawPage(g, x, w, h, p);
            }
            g.translate(slide, 0);
            drawStatusBar(g, w);
            drawPageDots(g, w, h);
            drawDock(g, w, h);
        }

        /*
         * Gingerbread's Nexus live wallpaper: a smoky charcoal backdrop with
         * small luminous square particles and long, fading horizontal/vertical
         * trails. The particle positions are calculated, not stored as frames.
         */
        private void drawWallpaper(Graphics g, int w, int h) {
            int i;
            for (i = 0; i < h; i += 4) {
                int shade = 5 + (i * 13 / h);
                g.setColor(shade, shade, shade + 3);
                g.fillRect(0, i, w, 4);
            }

            // Soft grey-violet atmospheric bands near the lower horizon.
            int horizon = h * 3 / 5;
            for (i = 0; i < 18; i++) {
                int y = horizon + i * 3;
                int shade = 34 + (17 - i) * 2;
                g.setColor(shade, shade - 2, shade + 13);
                g.drawLine(0, y + (i / 3), w, y - 4 + (i / 3));
            }
            g.setColor(24, 25, 31);
            g.fillRect(0, h * 3 / 4, w, h / 4);

            int phase = animation;
            int x1 = (phase * 3 + w / 5) % (w + 36) - 18;
            int y1 = h / 5 + (phase / 3) % (h / 3);
            drawNexusParticle(g, x1, y1, true, 1, 62, 220, 62, 42);

            int x2 = (w - (phase * 2 + w / 3) % (w + 40));
            int y2 = h / 3 + (phase / 4) % (h / 3);
            drawNexusParticle(g, x2, y2, false, -1, 40, 125, 245, 48);

            int x3 = (phase * 2 + w / 7) % (w + 30) - 15;
            int y3 = h * 2 / 3 + (phase / 5) % (h / 4);
            drawNexusParticle(g, x3, y3, true, -1, 245, 220, 70, 34);

            int x4 = (w - (phase * 3 + w / 2) % (w + 30));
            int y4 = h / 2 + (phase / 6) % (h / 3);
            drawNexusParticle(g, x4, y4, false, 1, 230, 55, 55, 38);

            // A few smaller, slower particles add depth without heavy buffers.
            int x5 = (phase + w / 2) % (w + 20) - 10;
            int y5 = h / 4 + (phase / 7) % (h / 2);
            drawNexusParticle(g, x5, y5, true, 1, 60, 205, 85, 22);
            int x6 = (w - (phase + w / 4) % (w + 20));
            int y6 = h * 3 / 4 - (phase / 8) % (h / 4);
            drawNexusParticle(g, x6, y6, false, -1, 45, 135, 235, 24);
        }

        private void drawNexusParticle(Graphics g, int x, int y, boolean vertical,
                                       int direction, int red, int green, int blue, int tail) {
            int i;
            // Broad, dim outer trail.
            for (i = tail; i > 0; i -= 4) {
                int px = vertical ? x : x - direction * i;
                int py = vertical ? y - direction * i : y;
                int intensity = Math.max(1, 22 - (i * 18 / tail));
                g.setColor(red * intensity / 255, green * intensity / 255,
                           blue * intensity / 255);
                if (vertical) g.fillRect(px - 2, py, 5, 4);
                else g.fillRect(px, py - 2, 4, 5);
            }

            // Compact luminous square with a soft halo.
            g.setColor(red / 7, green / 7, blue / 7);
            g.fillRect(x - 7, y - 7, 14, 14);
            g.setColor(red / 3, green / 3, blue / 3);
            g.fillRect(x - 4, y - 4, 8, 8);
            g.setColor(red, green, blue);
            g.fillRect(x - 2, y - 2, 5, 5);
            g.setColor(255, 255, 235);
            g.fillRect(x - 1, y - 1, 2, 2);
        }

        private void drawPage(Graphics g, int x, int w, int h, int p) {
            if (p == 2) {
                drawSearchWidget(g, x + 7, 42, w - 14, 42);
            } else {
                drawShortcuts(g, x, w, h, p);
            }
        }

        private void drawStatusBar(Graphics g, int w) {
            g.setColor(0x000000);
            g.fillRect(0, 0, w, 21);
            g.setColor(0xD8D8D8);
            // Mail notification.
            g.drawRect(8, 5, 12, 9);
            g.drawLine(8, 5, 14, 10);
            g.drawLine(20, 5, 14, 10);
            // USB notification.
            g.drawLine(34, 5, 34, 16);
            g.drawLine(34, 5, 31, 8);
            g.drawLine(34, 5, 37, 8);
            g.drawLine(34, 11, 39, 11);
            g.drawLine(39, 11, 39, 14);
            // Android notification glyph.
            g.setColor(0x9EAAA0);
            g.fillArc(61, 7, 13, 10, 0, 180);
            g.drawLine(63, 6, 60, 3);
            g.drawLine(72, 6, 75, 3);
            g.setColor(0xFFFFFF);
            g.fillRect(63, 11, 2, 2);
            g.fillRect(70, 11, 2, 2);
            // Use the supplied signal/battery PNGs; show Wi-Fi only on supported devices.
            int right = w - 7;
            g.setColor(0xFFFFFF);
            g.setFont(bold);
            g.drawString("6:00", right, 2, Graphics.TOP | Graphics.RIGHT);
            right -= g.getFont().stringWidth("6:00") + 8;
            g.setColor(0xBFC3C5);
            g.drawArc(right - 13, 5, 13, 13, 0, 300);
            g.drawLine(right - 6, 2, right - 6, 7);
            right -= 22;
            drawAsset(g, batteryIcon, right - 6, 11);
            right -= 22;
            drawAsset(g, signalIcon, right - 8, 11);
            right -= 22;
            if (wifiAvailable) {
                drawWifi(g, right - 10, 5);
            }
        }

        private void drawWifi(Graphics g, int x, int y) {
            g.setColor(0x75C92A);
            g.drawArc(x, y, 20, 16, 35, 110);
            g.drawArc(x + 4, y + 4, 12, 10, 35, 110);
            g.fillArc(x + 8, y + 11, 5, 5, 0, 360);
        }

        private void drawSignal(Graphics g, int x, int y) {
            g.setColor(0x79C82C);
            g.fillRect(x, y + 10, 4, 7);
            g.fillRect(x + 5, y + 7, 4, 10);
            g.fillRect(x + 10, y + 3, 4, 14);
            g.fillRect(x + 15, y, 4, 17);
        }

        private void drawBattery(Graphics g, int x, int y) {
            g.setColor(0xFFFFFF);
            g.drawRect(x, y + 2, 12, 14);
            g.fillRect(x + 4, y, 4, 2);
            g.setColor(0x83D22D);
            g.fillRect(x + 2, y + 5, 8, 9);
            g.setColor(0xFFFFFF);
            g.drawLine(x + 7, y + 5, x + 5, y + 10);
            g.drawLine(x + 5, y + 10, x + 8, y + 10);
        }

        private void drawSearchWidget(Graphics g, int x, int y, int w, int h) {
            g.setColor(0x171717);
            g.fillRoundRect(x - 2, y + 2, w + 4, h, 7, 7);
            g.setColor(0xE7E7E7);
            g.fillRoundRect(x, y, w, h - 2, 6, 6);
            g.setColor(0xA7A7A7);
            g.drawRoundRect(x + 35, y + 5, w - 75, h - 12, 5, 5);
            g.setColor(0x315BA6);
            g.fillRoundRect(x + 6, y + 6, 24, 25, 3, 3);
            g.setColor(0xFFFFFF);
            g.setFont(Font.getFont(Font.FACE_SYSTEM, Font.STYLE_PLAIN, Font.SIZE_LARGE));
            g.drawString("g", x + 10, y + 5, Graphics.TOP | Graphics.LEFT);
            g.setColor(0x999999);
            g.setFont(normal);
            g.drawString("Google", x + 43, y + 12, Graphics.TOP | Graphics.LEFT);
            g.setColor(0x777777);
            g.drawRoundRect(x + w - 34, y + 5, 28, h - 12, 4, 4);
            g.drawLine(x + w - 20, y + 11, x + w - 20, y + 25);
            g.drawArc(x + w - 24, y + 8, 8, 11, 0, 360);
            g.drawLine(x + w - 20, y + 25, x + w - 24, y + 29);
            g.drawLine(x + w - 20, y + 25, x + w - 16, y + 29);
        }

        private void drawShortcuts(Graphics g, int x, int w, int h, int p) {
            String[] labels = {"Messaging", "Browser", "Music", "Gallery",
                               "Contacts", "Calendar", "Settings", "Camera"};
            int start = (p == 1) ? 0 : 4;
            int col;
            for (col = 0; col < 4; col++) {
                int xx = x + 22 + (col % 2) * (w / 2);
                int yy = 65 + (col / 2) * 76;
                drawAsset(g, appIcons[start + col], xx + 24, yy + 24);
                g.setColor(0xFFFFFF);
                g.setFont(small);
                g.drawString(labels[start + col], xx + 24, yy + 53,
                             Graphics.HCENTER | Graphics.TOP);
            }
        }

        private void drawPageDots(Graphics g, int w, int h) {
            int i;
            int y = h - 17;
            for (i = 0; i < PAGE_COUNT; i++) {
                g.setColor(i == page ? 0xFFFFFF : 0x777777);
                g.fillArc(w / 2 - 22 + i * 11, y, 6, 6, 0, 360);
            }
        }

        private void drawDock(Graphics g, int w, int h) {
            int y = h - 39;
            if (dockBackground != null) {
                g.drawImage(dockBackground, w / 2, h, Graphics.HCENTER | Graphics.BOTTOM);
            } else {
                g.setColor(0x88000000);
                g.fillRect(0, h - 55, w, 55);
            }
            drawAsset(g, phoneDock, w / 2 - 58, y);
            drawAsset(g, appDrawerDock, w / 2, y);
            drawAsset(g, browserDock, w / 2 + 58, y);
        }

        private void drawDockPhone(Graphics g, int x, int y) {
            g.setColor(0x8ACB38);
            g.drawLine(x + 5, y + 7, x + 19, y + 21);
            g.drawLine(x + 5, y + 7, x + 10, y + 3);
            g.drawLine(x + 19, y + 21, x + 23, y + 16);
            g.drawLine(x + 4, y + 6, x + 2, y + 10);
            g.drawLine(x + 20, y + 20, x + 16, y + 23);
        }

        private void drawAppDrawer(Graphics g, int x, int y) {
            int row;
            int col;
            g.setColor(0xDADADA);
            for (row = 0; row < 3; row++) {
                for (col = 0; col < 3; col++) {
                    g.fillRect(x + col * 7, y + row * 7, 4, 4);
                }
            }
        }

        private void drawBrowser(Graphics g, int x, int y) {
            g.setColor(0x78B8D4);
            g.fillArc(x, y, 26, 26, 0, 360);
            g.setColor(0xD5E4A0);
            g.drawArc(x + 4, y + 3, 18, 20, 0, 360);
            g.drawLine(x + 2, y + 13, x + 24, y + 13);
            g.drawLine(x + 13, y + 1, x + 13, y + 25);
        }

        protected void pointerPressed(int x, int y) {
            touchX = x;
            touchY = y;
        }

        protected void pointerReleased(int x, int y) {
            if (touchX >= 0) {
                int dx = x - touchX;
                if (Math.abs(dx) > 25) {
                    changePage(dx < 0 ? 1 : -1);
                } else if (touchY > getHeight() - 55 && x > getWidth() / 2 - 30
                           && x < getWidth() / 2 + 30) {
                    // App drawer shortcut: move to the first app page.
                    page = (page == 1 || page == 3) ? 2 : 1;
                    targetSlide = page * getWidth();
                }
            }
            touchX = -1;
            touchY = -1;
        }

        protected void keyPressed(int keyCode) {
            int action = getGameAction(keyCode);
            if (action == LEFT) changePage(-1);
            else if (action == RIGHT) changePage(1);
        }

        private void changePage(int direction) {
            int next = page + direction;
            if (next < 0) next = 0;
            if (next >= PAGE_COUNT) next = PAGE_COUNT - 1;
            page = next;
            targetSlide = page * getWidth();
        }
    }
}
