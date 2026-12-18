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
        // Focus IDs: 0-7 app shortcuts, 8-10 dock, 11 home search widget.
        private int focusedItem = 11;
        private boolean drawerOpen;
        private int drawerProgress;
        private int drawerTarget;
        private int drawerFocus;
        private final String[] drawerLabels = {
            "Ajustes", "Búsqueda de Google", "Búsqueda por voz", "Calculadora",
            "Calendario", "Cámara", "Car Home", "Contactos",
            "Correo", "Descargas", "Earth", "Etiquetas",
            "Galería", "Gmail", "Google Libros", "Google Talk",
            "Mapas", "Navigation", "Teléfono", "YouTube"
        };
        private final Image[] drawerIcons = new Image[20];
        private int[] drawerOverlayPixels;
        private Image drawerOverlay;
        private Graphics drawerOverlayGraphics;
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
        private GifPlayer wallpaperPlayer;
        private Image wallpaperFrame;
        private long wallpaperElapsed = 0;
        private int wallpaperDelay = 100;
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
            loadDrawerIcons();
            phoneDock = loadAsset("phone_dock.png", 48, 48);
            appDrawerDock = loadAsset("launcher_dock.png", 48, 48);
            browserDock = loadAsset("browser.png", 48, 48);
            dockBackground = loadAssetOriginal("dock.png");
            try {
                wallpaperPlayer = new GifPlayer("/gingerbread/nexuswallpaper.gif",
                        getWidth(), getHeight(), 18, 24);
                wallpaperFrame = wallpaperPlayer.nextFrame();
                wallpaperDelay = wallpaperPlayer.getFrameDelay();
            } catch (IOException e) {
                wallpaperPlayer = null;
                wallpaperFrame = null;
            }
            batteryIcon = loadAsset("stat_sys_battery_unknown (1).png", 12, 16);
            signalIcon = loadAsset("stat_sys_r_signal_0_cdma.png", 16, 16);
            wifiAvailable = detectWifiSupport();
            drawerOverlayPixels = new int[getWidth() * getHeight()];
            drawerOverlay = Image.createImage(getWidth(), getHeight());
            drawerOverlayGraphics = drawerOverlay.getGraphics();
        }

        private void loadDrawerIcons() {
            String[] files = {
                "settings.png", "browser.png", "audio_recorder.png", "calculator.png",
                "calendar.png", "video_recorder.png", "contacts.png", "contacts.png",
                "sms.png", "downloads.png", "browser.png", "contacts.png",
                "gallery.png", "sms.png", "books.png", "sms.png",
                "earth.png", "navigation.png", "phone_dock.png", "video_recorder.png"
            };
            int i;
            for (i = 0; i < drawerIcons.length; i++) {
                drawerIcons[i] = loadAsset(files[i], 34, 34);
            }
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
                wallpaperElapsed += elapsed;
                if (wallpaperPlayer != null && wallpaperElapsed >= wallpaperDelay) {
                    wallpaperElapsed = 0;
                    try {
                        Image next = wallpaperPlayer.nextFrame();
                        if (next == null) {
                            wallpaperPlayer.rewind();
                            next = wallpaperPlayer.nextFrame();
                        }
                        if (next != null) {
                            wallpaperFrame = next;
                            wallpaperDelay = wallpaperPlayer.getFrameDelay();
                        }
                    } catch (IOException e) {
                        wallpaperPlayer.close();
                        wallpaperPlayer = null;
                        wallpaperFrame = null;
                    }
                }

                if (drawerProgress != drawerTarget) {
                    int d = drawerTarget - drawerProgress;
                    int step = d / 4;
                    if (step == 0) step = d > 0 ? 1 : -1;
                    drawerProgress += step;
                    if (Math.abs(drawerTarget - drawerProgress) <= 1) drawerProgress = drawerTarget;
                }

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
            if (drawerProgress > 0) drawAppDrawer(g, w, h);
        }

        /* GIF is decoded inside the MIDlet; only the current frame is retained. */
        private void drawWallpaper(Graphics g, int w, int h) {
            if (wallpaperPlayer != null) {
                synchronized (wallpaperPlayer) {
                    if (wallpaperFrame != null) {
                        g.drawImage(wallpaperFrame, 0, 0, Graphics.TOP | Graphics.LEFT);
                    } else {
                        g.setColor(8, 8, 12);
                        g.fillRect(0, 0, w, h);
                    }
                }
            } else {
                g.setColor(8, 8, 12);
                g.fillRect(0, 0, w, h);
            }
        }

        private void drawPage(Graphics g, int x, int w, int h, int p) {
            if (p == 2) {
                drawSearchWidget(g, x + 7, 42, w - 14, 42);
                if (focusedItem == 11) {
                    drawFocus(g, x + 3, 38, w - 6, 50);
                }
            } else if (p == 1 || p == 3) {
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
                if (focusedItem == start + col) {
                    drawFocus(g, xx - 8, yy - 7, 64, 70);
                }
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
            if (focusedItem == 8) drawFocus(g, w / 2 - 82, y - 25, 48, 50);
            if (focusedItem == 9) drawFocus(g, w / 2 - 24, y - 25, 48, 50);
            if (focusedItem == 10) drawFocus(g, w / 2 + 34, y - 25, 48, 50);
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

        private void drawAppDrawer(Graphics g, int w, int h) {
            int alpha = drawerProgress * 255 / 100;
            int i;
            for (i = 0; i < drawerOverlayPixels.length; i++) {
                drawerOverlayPixels[i] = alpha << 24;
            }
            drawerOverlayGraphics.drawRGB(drawerOverlayPixels, 0, w, 0, 0, w, h, true);
            g.drawImage(drawerOverlay, 0, 0, Graphics.TOP | Graphics.LEFT);
            if (drawerProgress < 35) return;
            int cellW = w / 4;
            int top = 20;
            int rowH = (h - 55) / 5;
            int index;
            for (index = 0; index < drawerLabels.length; index++) {
                int col = index % 4;
                int row = index / 4;
                int cx = col * cellW + cellW / 2;
                int cy = top + row * rowH;
                if (index == drawerFocus) {
                    g.setColor(0x557FAE);
                    g.fillRoundRect(col * cellW + 2, cy - 2, cellW - 4, rowH - 2, 7, 7);
                    g.setColor(0xB9D8FF);
                    g.drawRoundRect(col * cellW + 2, cy - 2, cellW - 4, rowH - 2, 7, 7);
                }
                if (drawerIcons[index] != null) {
                    if (drawerProgress < 90) {
                        g.drawImage(drawerIcons[index], cx - 1, cy + 16, Graphics.HCENTER | Graphics.VCENTER);
                        g.drawImage(drawerIcons[index], cx + 1, cy + 18, Graphics.HCENTER | Graphics.VCENTER);
                    }
                    drawAsset(g, drawerIcons[index], cx, cy + 17);
                } else {
                    drawFallbackAppIcon(g, index, cx, cy + 17);
                }
                g.setColor(0xFFFFFF);
                g.setFont(small);
                drawDrawerLabel(g, drawerLabels[index], cx, cy + 37, cellW - 4);
            }
            int hx = w / 2;
            int hy = h - 17;
            if (drawerFocus == 20) {
                g.setColor(0x557FAE);
                g.fillRoundRect(hx - 18, hy - 17, 36, 30, 7, 7);
                g.setColor(0xB9D8FF);
                g.drawRoundRect(hx - 18, hy - 17, 36, 30, 7, 7);
            }
            g.setColor(0xCCCCCC);
            g.fillTriangle(hx - 9, hy - 2, hx, hy - 10, hx + 9, hy - 2);
            g.fillRect(hx - 6, hy - 2, 12, 10);
            g.setColor(0x333333);
            g.fillRect(hx - 1, hy + 2, 3, 6);
        }

        private void drawFallbackAppIcon(Graphics g, int index, int cx, int cy) {
            int[] colors = {0x526A87,0x3366AA,0x777777,0x666666,0x527AA0,
                0x333333,0x555555,0x668899,0xD8A52B,0x65B82E,
                0x2255A0,0x4C8A54,0x666666,0xC94B43,0x3C9B70,
                0x5B8AC5,0x3987C8,0x4E8CBB,0x65B83D,0xCC5544};
            g.setColor(colors[index]);
            g.fillRoundRect(cx - 16, cy - 16, 32, 32, 6, 6);
            g.setColor(0xFFFFFF);
            g.drawRoundRect(cx - 16, cy - 16, 32, 32, 6, 6);
            g.setFont(bold);
            String[] marks = {"S","g","♪","=","C","●","A","C","@","↓",
                "E","T","▣","M","B","T","M","N","☎","▶"};
            g.drawString(marks[index], cx, cy - 7, Graphics.HCENTER | Graphics.TOP);
        }

        private void drawDrawerLabel(Graphics g, String value, int cx, int y, int maxWidth) {
            String first = value;
            String second = null;
            int split = value.lastIndexOf(' ');
            if (g.getFont().stringWidth(value) > maxWidth && split > 0) {
                first = value.substring(0, split);
                second = value.substring(split + 1);
                if (g.getFont().stringWidth(first) > maxWidth) {
                    first = value.substring(0, Math.min(8, value.length()));
                    second = value.substring(Math.min(8, value.length()));
                }
            }
            if (g.getFont().stringWidth(first) > maxWidth) {
                while (first.length() > 2 && g.getFont().stringWidth(first + "...") > maxWidth) {
                    first = first.substring(0, first.length() - 1);
                }
                first = first + "...";
            }
            g.drawString(first, cx, y, Graphics.HCENTER | Graphics.TOP);
            if (second != null) {
                while (second.length() > 2 && g.getFont().stringWidth(second) > maxWidth) {
                    second = second.substring(0, second.length() - 1);
                }
                g.drawString(second, cx, y + 10, Graphics.HCENTER | Graphics.TOP);
            }
        }

        private void toggleDrawer() {
            drawerOpen = !drawerOpen;
            drawerTarget = drawerOpen ? 100 : 0;
            if (drawerOpen) drawerFocus = 0;
        }

        protected void pointerPressed(int x, int y) {
            touchX = x;
            touchY = y;
        }

        protected void pointerReleased(int x, int y) {
            if (touchX >= 0) {
                int dx = x - touchX;
                if (drawerOpen) {
                    if (Math.abs(dx) <= 25 && y > getHeight() - 42) {
                        toggleDrawer();
                    } else if (Math.abs(dx) <= 25) {
                        int col = x / (getWidth() / 4);
                        int row = (y - 20) / ((getHeight() - 55) / 5);
                        if (row >= 0 && row < 5 && col >= 0 && col < 4) drawerFocus = row * 4 + col;
                    }
                } else if (Math.abs(dx) > 25) {
                    changePage(dx < 0 ? 1 : -1);
                } else if (touchY > getHeight() - 55 && x > getWidth() / 2 - 30
                           && x < getWidth() / 2 + 30) {
                    toggleDrawer();
                }
            }
            touchX = -1;
            touchY = -1;
        }

        protected void keyPressed(int keyCode) {
            int action = getGameAction(keyCode);
            if (drawerOpen) {
                if (action == LEFT && drawerFocus % 4 > 0) drawerFocus--;
                else if (action == RIGHT && drawerFocus % 4 < 3) drawerFocus++;
                else if (action == UP && drawerFocus >= 4) drawerFocus -= 4;
                else if (action == DOWN && drawerFocus < 16) drawerFocus += 4;
                else if (action == DOWN && drawerFocus >= 16 && drawerFocus <= 19) drawerFocus = 20;
                else if (action == UP && drawerFocus == 20) drawerFocus = 18;
                else if (action == FIRE || keyCode == KEY_NUM5) {
                    if (drawerFocus == 20) toggleDrawer();
                }
                else if (keyCode == KEY_NUM0 || keyCode == KEY_SOFTKEY2) toggleDrawer();
                repaint();
                return;
            }
            if (action == LEFT) moveFocus(-1, 0);
            else if (action == RIGHT) moveFocus(1, 0);
            else if (action == UP) moveFocus(0, -1);
            else if (action == DOWN) moveFocus(0, 1);
            else if (action == FIRE || keyCode == KEY_NUM5) activateFocusedItem();
        }

        /*
         * D-pad navigation follows the launcher grid. At a horizontal edge,
         * focus crosses to the neighbouring home screen instead of getting stuck.
         */
        private void moveFocus(int dx, int dy) {
            if (focusedItem >= 0 && focusedItem <= 7) {
                int local = focusedItem % 4;
                int row = local / 2;
                int col = local % 2;
                if (dx != 0) {
                    if (dx < 0 && col == 0) {
                        moveToAdjacentPage(-1, row);
                        return;
                    }
                    if (dx > 0 && col == 1) {
                        moveToAdjacentPage(1, row);
                        return;
                    }
                    focusedItem += dx;
                } else if (dy < 0) {
                    if (row == 0) return;
                    focusedItem -= 2;
                } else if (dy > 0) {
                    if (row == 1) {
                        focusedItem = 8 + col;
                    } else {
                        focusedItem += 2;
                    }
                }
            } else if (focusedItem >= 8 && focusedItem <= 10) {
                if (dx < 0 && focusedItem > 8) focusedItem--;
                else if (dx > 0 && focusedItem < 10) focusedItem++;
                else if (dx < 0) moveToAdjacentPage(-1, 1);
                else if (dx > 0) moveToAdjacentPage(1, 1);
                else if (dy < 0) {
                    if (page == 1) focusedItem = 2;
                    else if (page == 3) focusedItem = 6;
                    else if (page == 2) focusedItem = 11;
                }
            } else if (focusedItem == 11) {
                if (dx < 0) moveToAdjacentPage(-1, 0);
                else if (dx > 0) moveToAdjacentPage(1, 0);
                else if (dy > 0) focusedItem = 9;
            }
            repaint();
        }

        private void moveToAdjacentPage(int direction, int row) {
            int next = page + direction;
            if (next < 0 || next >= PAGE_COUNT) return;
            page = next;
            targetSlide = page * getWidth();

            if (page == 1) {
                // Entering the left app page from the right selects its right column.
                focusedItem = direction < 0 ? 1 + row * 2 : row * 2;
            } else if (page == 3) {
                // Entering the right app page from the left selects its left column.
                focusedItem = direction > 0 ? 4 + row * 2 : 5 + row * 2;
            } else if (page == 2) {
                focusedItem = 11;
            } else {
                // The two outer screens are empty, but the dock remains navigable.
                focusedItem = 9;
            }
            repaint();
        }

        private void activateFocusedItem() {
            if (focusedItem == 9) {
                toggleDrawer();
                repaint();
            }
        }

        private void drawFocus(Graphics g, int x, int y, int width, int height) {
            // Android-style green focus ring with a subtle dark outer edge.
            g.setColor(0x202020);
            g.drawRoundRect(x - 2, y - 2, width + 4, height + 4, 10, 10);
            g.setColor(0xA4D64B);
            g.drawRoundRect(x, y, width, height, 9, 9);
            g.setColor(0xD8F5A2);
            g.drawRoundRect(x + 1, y + 1, width - 2, height - 2, 8, 8);
        }

        private void changePage(int direction) {
            moveToAdjacentPage(direction, 0);
        }
    }
}
