import java.awt.*;
import java.awt.event.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.io.*;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import javax.swing.*;

public class ClockScreensaver {

    private final ClockPanel panel = new ClockPanel();
    private Point lastMouse = MouseInfo.getPointerInfo().getLocation();

    public ClockScreensaver(GraphicsDevice gd) {
        JFrame frame = new JFrame(gd.getDefaultConfiguration());
        frame.setTitle("Minimal Flip Clock Screensaver");
        frame.setUndecorated(true);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setBackground(Color.BLACK);
        frame.setAlwaysOnTop(true);

        if (gd.isFullScreenSupported()) {
            gd.setFullScreenWindow(frame);
        } else {
            frame.setBounds(gd.getDefaultConfiguration().getBounds());
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        }

        frame.setContentPane(panel);

        Toolkit toolkit = Toolkit.getDefaultToolkit();
        Image image = toolkit.createImage(new byte[0]);
        Cursor invisible = toolkit.createCustomCursor(image, new Point(0, 0), "invisible");
        frame.setCursor(invisible);

        frame.addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                System.exit(0);
            }
        });
        frame.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                System.exit(0);
            }
        });
        frame.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                Point p = e.getLocationOnScreen();
                if (lastMouse == null || p.distance(lastMouse) > 2) {
                    System.exit(0);
                }
            }
        });

        new javax.swing.Timer(1000, e -> panel.updateTime()).start();

        ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
        scheduler.scheduleAtFixedRate(panel::refreshBattery, 0, 5, TimeUnit.SECONDS);
        
        scheduler.scheduleAtFixedRate(panel::refreshDockData, 0, 5, TimeUnit.MINUTES);

        frame.setVisible(true);
    }

    public static void main(String[] args) {
        for (String a : args) {
            if ("/c".equalsIgnoreCase(a)) {
                System.exit(0);
            }
        }

        SwingUtilities.invokeLater(() -> {
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            GraphicsDevice[] gds = ge.getScreenDevices();
            for (GraphicsDevice gd : gds) {
                new ClockScreensaver(gd);
            }
        });
    }

    static class ClockPanel extends JPanel {
        private String timeText = "00 00 00";
        private String dateText = formatDate(new Date());
        private String batteryText = "n/a";
        private Integer batteryPercent = null;
        private boolean isCharging = false;

        ClockPanel() {
            setBackground(Color.BLACK);
            setForeground(Color.WHITE);
            setDoubleBuffered(true);
            updateTime();
        }

        void updateTime() {
            LocalDateTime now = LocalDateTime.now();
            String newTimeText = now.format(DateTimeFormatter.ofPattern("HH mm ss"));
            timeText = newTimeText;
            repaint();
        }
        
        void refreshDockData() {
        }

        void refreshBattery() {
            BatteryInfo info = BatteryInfo.fetch();
            if (info == null) {
                batteryPercent = -1;
                batteryText = "n/a";
                isCharging = false;
            } else {
                batteryPercent = info.percent;
                isCharging = info.isCharging;
                batteryText = info.percent == null ? "n/a" : (info.percent + "%");
                if (isCharging) {
                    batteryText += " -charging";
                } else {
                    batteryText += " -not charging";
                }
            }
            SwingUtilities.invokeLater(() -> repaint());
        }

        @Override
        public void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();

                int padding = Math.max(10, Math.min(w, h) / 40);

                Font dateFont = getFont("Segoe UI", "SansSerif", Font.PLAIN, (int) (h * 0.05));
                g2.setFont(dateFont);
                drawCenteredString(g2, dateText, new Rectangle(padding, padding, w - 2 * padding, (int) (h * 0.10)));

                Font timeFont = getFont("Segoe UI", "Monospaced", Font.PLAIN, (int) (h * 0.3 * 0.9));
                g2.setFont(timeFont);
                FontRenderContext frc = g2.getFontRenderContext();
                
                Rectangle2D timeBounds = timeFont.getStringBounds(timeText, frc);
                int timeWidth = (int) Math.round(timeBounds.getWidth());
                int timeTextHeight = (int) Math.round(timeBounds.getHeight());
                int verticalPadding = (int) (timeTextHeight * 0.1);
                
                int timeBgWidth = timeWidth + (int)(timeTextHeight * 0.5);
                int timeBgHeight = timeTextHeight + 2 * verticalPadding;
                int timeBgX = (w - timeBgWidth) / 2;
                int timeBgY = (h - timeBgHeight) / 2;
                
                int panelArc = Math.max(8, timeBgHeight / 10);

                g2.setColor(new Color(0x22, 0x22, 0x22));
                g2.fill(new RoundRectangle2D.Double(timeBgX, timeBgY, timeBgWidth, timeBgHeight, panelArc, panelArc));
                
                g2.setColor(Color.WHITE);
                drawCenteredString(g2, timeText, new Rectangle(timeBgX, timeBgY, timeBgWidth, timeBgHeight));

                Font bottomFont = getFont("Segoe UI", "SansSerif", Font.PLAIN, (int) (h * 0.02));
                g2.setFont(bottomFont);
                
                int bottomYBaseline = h - padding;

                String name = "Mohau Sebiloane, Interjection";
                Rectangle2D nameBounds = g2.getFont().getStringBounds(name, frc);
                int nameX = w - padding - (int)nameBounds.getWidth();
                g2.drawString(name, nameX, bottomYBaseline);

                int batteryIconSize = (int)(bottomFont.getSize() * 1.5);
                int iconTextSpacing = 10;
                Rectangle2D batteryTextBounds = g2.getFont().getStringBounds(batteryText, frc);

                int batteryInfoWidth = (int)batteryTextBounds.getWidth() + batteryIconSize + iconTextSpacing;

                int batteryInfoX = (w - batteryInfoWidth) / 2;
                
                int batteryIconX = batteryInfoX;
                int batteryIconY = bottomYBaseline - batteryIconSize;
                drawIcon(g2, "battery", batteryIconX, batteryIconY, batteryIconSize);

                int batteryTextX = batteryIconX + batteryIconSize + iconTextSpacing;
                g2.drawString(batteryText, batteryTextX, bottomYBaseline);
                
            } finally {
                g2.dispose();
            }
        }

        private void drawIcon(Graphics2D g2, String iconType, int x, int y, int size) {
            g2.setColor(Color.WHITE);
            
            switch (iconType) {
                case "battery":
                    int batteryHeight = (int) (size * 1.2);
                    int batteryWidth = (int) (size * 0.6);
                    int terminalWidth = (int) (batteryWidth * 0.4);
                    int terminalHeight = (int) (batteryHeight * 0.1);

                    g2.draw(new RoundRectangle2D.Double(x, y, batteryWidth, batteryHeight, batteryWidth * 0.1, batteryWidth * 0.1));
                    
                    g2.fill(new Rectangle2D.Double(x + batteryWidth / 2 - terminalWidth / 2, y - terminalHeight, terminalWidth, terminalHeight));

                    if (batteryPercent != null && batteryPercent >= 0) {
                        float chargeHeight = (float) (batteryHeight * 0.9 * (batteryPercent / 100.0));
                        g2.setColor(Color.WHITE);
                        
                        g2.fill(new RoundRectangle2D.Double(x + batteryWidth * 0.05, y + batteryHeight * 0.95 - chargeHeight, batteryWidth * 0.9, chargeHeight, batteryWidth * 0.05, batteryWidth * 0.05));
                    }
                    break;
            }
        }
        
        private Color getBatteryColor(int percent) {
            
            return Color.WHITE;
        }

        private int getIconSize(Font font) {
            return font.getSize() * 3 / 2;
        }

        private static String formatDate(Date d) {
            return new SimpleDateFormat("dd MMMM, yyyy", Locale.ENGLISH).format(d);
        }

        private static void drawCenteredString(Graphics2D g2, String text, Rectangle rect) {
            FontRenderContext frc = g2.getFontRenderContext();
            Rectangle2D bounds = g2.getFont().getStringBounds(text, frc);
            int x = rect.x + (int) ((rect.width - bounds.getWidth()) / 2);
            int y = rect.y + (int) ((rect.height - bounds.getHeight()) / 2 - bounds.getY());
            g2.drawString(text, x, y);
        }

        private static Font getFont(String preferredFont, String fallbackFont, int style, int size) {
            GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
            for (String fontName : ge.getAvailableFontFamilyNames()) {
                if (fontName.equals(preferredFont)) {
                    return new Font(preferredFont, style, size);
                }
            }
            return new Font(fallbackFont, style, size);
        }
    }

    static class BatteryInfo {
        final Integer percent;
        final boolean isCharging;

        BatteryInfo(Integer p, boolean charging) { 
            this.percent = p;
            this.isCharging = charging;
        }

        static BatteryInfo fetch() {
            if (!isWindows()) return null;
            try {
                Process p = new ProcessBuilder("powershell", "-NoProfile", "-ExecutionPolicy", "Bypass",
                        "$b = Get-CimInstance -ClassName Win32_Battery -ErrorAction SilentlyContinue; if ($b) { $b.EstimatedChargeRemaining; $b.BatteryStatus }")
                        .redirectErrorStream(true)
                        .start();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                    String line1 = br.readLine();
                    String line2 = br.readLine();
                    p.waitFor();

                    if (line1 == null || line1.equalsIgnoreCase("n/a")) {
                        return new BatteryInfo(null, false);
                    }
                    try {
                        int val = Integer.parseInt(line1.trim().replaceAll("[^0-9]", ""));
                        boolean charging = line2 != null && line2.trim().equals("2");
                        return new BatteryInfo(Math.max(0, Math.min(100, val)), charging);
                    } catch (NumberFormatException e) {
                        return new BatteryInfo(null, false);
                    }
                }
            } catch (Exception e) {
                return new BatteryInfo(null, false);
            }
        }

        private static boolean isWindows() {
            String os = System.getProperty("os.name");
            return os != null && os.toLowerCase(Locale.ENGLISH).contains("win");
        }
    }
}