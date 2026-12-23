//Ui.java

import com.qcomtoolbox.specsapi.Report;

import javax.swing.*;
import javax.swing.plaf.basic.BasicButtonUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.font.LineBreakMeasurer;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.text.AttributedString;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** The building blocks of the modern view. */
final class Ui {
    private Ui() {
    }

    // ------------------------------------------------------------------ type and colour

    private static final Set<String> INSTALLED =
            Set.of(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
    private static final String TEXT = installed("Segoe UI", "SF Pro Text", "Helvetica Neue", "Inter", "Cantarell",
            "Noto Sans", "Ubuntu", "DejaVu Sans");
    private static final String STRONG = installed("Segoe UI Semibold", TEXT);

    private static String installed(String... families) {
        for (String family : families) {
            if (INSTALLED.contains(family)) {
                return family;
            }
        }
        return Font.SANS_SERIF;
    }

    static Font text(float size) {
        return new Font(TEXT, Font.PLAIN, 1).deriveFont(size);
    }

    static Font strong(float size) {
        // Families without their own semibold use bold.
        return new Font(STRONG, STRONG.equals(TEXT) ? Font.BOLD : Font.PLAIN, 1).deriveFont(size);
    }

    static ThemeManager.Palette colors() {
        return ThemeManager.getPalette();
    }

    static Color fade(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        Object desktop = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (desktop instanceof Map<?, ?> hints) {
            g2.addRenderingHints(hints);
        } else {
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        }
        return g2;
    }

    static List<TextLayout> wrap(String s, Font font, Component on, int width) {
        AttributedString text = new AttributedString(s.isEmpty() ? " " : s);
        text.addAttribute(TextAttribute.FONT, font);
        LineBreakMeasurer measurer = new LineBreakMeasurer(text.getIterator(), on.getFontMetrics(font).getFontRenderContext());
        List<TextLayout> lines = new ArrayList<>();
        while (measurer.getPosition() < text.getIterator().getEndIndex()) {
            lines.add(measurer.nextLayout(Math.max(60, width)));
        }
        return lines;
    }

    /** Cuts text that is too long and marks the cut. */
    static String fit(String s, FontMetrics metrics, int width) {
        if (metrics.stringWidth(s) <= width) {
            return s;
        }
        int end = s.length();
        while (end > 0 && metrics.stringWidth(s.substring(0, end) + "\u2026") > width) {
            end--;
        }
        return s.substring(0, end).trim() + "\u2026";
    }

    /** Breaks facts between the dots, or between words, and cuts what does not fit in the given number of lines. */
    static List<String> lines(String s, FontMetrics metrics, int width, int most) {
        List<String> lines = new ArrayList<>();
        String rest = s;
        while (lines.size() < most - 1 && metrics.stringWidth(rest) > width) {
            int end = -1;
            for (String gap : new String[]{" \u00B7 ", " "}) {
                for (int i = rest.indexOf(gap); i > 0 && metrics.stringWidth(rest.substring(0, i)) <= width; i = rest.indexOf(gap, i + 1)) {
                    end = i;
                }
                if (end > 0) {
                    lines.add(rest.substring(0, end));
                    rest = rest.substring(end + gap.length());
                    break;
                }
            }
            if (end < 0) {
                break;
            }
        }
        lines.add(fit(rest, metrics, width));
        return lines;
    }

    static void right(Graphics2D g, String s, int rightEdge, int baseline) {
        g.drawString(s, rightEdge - g.getFontMetrics().stringWidth(s), baseline);
    }

    static void round(Graphics2D g, double x, double y, double w, double h, double radius, Color color) {
        g.setColor(color);
        g.fill(new RoundRectangle2D.Double(x, y, w, h, radius * 2, radius * 2));
    }

    static void bar(Graphics2D g, double x, double y, double w, double h, double percent) {
        round(g, x, y, w, h, h / 2, colors().surface2);
        double filled = w * Math.max(0, Math.min(100, percent)) / 100;
        if (filled > 0) {
            round(g, x, y, Math.max(h, filled), h, h / 2, percent >= 90 ? colors().warning : colors().accent);
        }
    }

    static String percent(Double value) {
        return value == null ? null : Math.round(value) + "%";
    }

    static String celsius(Double value) {
        return value == null ? null : Math.round(value) + " \u00B0C";
    }

    static String watts(Double value) {
        return value == null ? null : Report.number(value, value < 10 ? 1 : 0) + " W";
    }

    /** Joins the parts that exist: "16 cores · 32 threads". */
    static String dots(String... parts) {
        StringBuilder out = new StringBuilder();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                out.append(out.length() == 0 ? "" : " \u00B7 ").append(part);
            }
        }
        return out.toString();
    }

    static String count(int n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    // ------------------------------------------------------------------ icons

    private static final Map<String, Image> scaled = new HashMap<>();

    /** A brand logo when there is one, otherwise a line drawing. */
    record Art(ImageIcon logo, Glyph glyph) {
        private static final Map<Image, Boolean> SEE_THROUGH = new HashMap<>();

        /** Whether a good part of the picture is transparent. */
        private static boolean seeThrough(Image image) {
            return SEE_THROUGH.computeIfAbsent(image, k -> {
                int w = image.getWidth(null);
                int h = image.getHeight(null);
                java.awt.image.BufferedImage copy = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                Graphics g = copy.getGraphics();
                g.drawImage(image, 0, 0, null);
                g.dispose();
                int clear = 0;
                for (int argb : copy.getRGB(0, 0, w, h, null, 0, w)) {
                    clear += argb >>> 24 < 128 ? 1 : 0;
                }
                return clear > w * h / 5;
            });
        }

        static Art of(ImageIcon logo, Glyph glyph) {
            boolean known = logo != null && logo.getIconWidth() > 0 && !logo.toString().contains("Unknown");
            return new Art(known ? large(logo) : null, glyph);
        }

        /** The logo of the first maker that has one, otherwise the drawing. */
        static Art maker(Glyph glyph, String... names) {
            for (String name : names) {
                String icon = Logos.maker(name);
                if (icon == null) {
                    continue;
                }
                java.net.URL large = Ui.class.getResource("/icon/large/" + icon + ".png");
                java.net.URL url = large != null ? large : Ui.class.getResource("/icon/" + icon + " 128x128.png");
                if (url != null) {
                    return new Art(LARGE.computeIfAbsent(icon, k -> new ImageIcon(url)), glyph);
                }
            }
            return new Art(null, glyph);
        }

        private static final Map<String, ImageIcon> LARGE = new HashMap<>();

        /** The same logo with more pixels, where there is one. */
        private static ImageIcon large(ImageIcon logo) {
            return LARGE.computeIfAbsent(logo.toString(), path -> {
                String file = path.substring(path.lastIndexOf('/') + 1).replace("%20", " ").replace(" 128x128", "");
                java.net.URL url = Ui.class.getResource("/icon/large/" + file);
                return url == null ? logo : new ImageIcon(url);
            });
        }

        /** Logos with dark lettering have a lighter version. */
        private static ImageIcon forDark(ImageIcon logo) {
            ImageIcon known = LARGE.get("dark " + logo);
            if (known == null) {
                String path = logo.toString();
                String file = path.substring(path.lastIndexOf('/') + 1).replace("%20", " ").replace(" 128x128", "");
                java.net.URL url = Ui.class.getResource("/icon/dark/" + file);
                known = url == null ? logo : new ImageIcon(url);
                LARGE.put("dark " + logo, known);
            }
            return known;
        }

        void paint(Graphics2D g, int x, int y, int size) {
            if (logo == null) {
                round(g, x, y, size, size, size / 5.0, colors().surface3);
                glyph.paint(g, x + size * 0.18, y + size * 0.18, size * 0.64, colors().accent);
                return;
            }
            ImageIcon shown = colors().isDark() ? forDark(logo) : logo;
            // Scaled once to the pixels it will really cover, so it stays sharp on dense screens.
            int pixels = (int) Math.round(size * g.getTransform().getScaleX());
            Image image = scaled.computeIfAbsent(shown + "@" + pixels, k -> new ImageIcon(
                    shown.getImage().getScaledInstance(pixels, pixels, Image.SCALE_SMOOTH)).getImage());
            if (seeThrough(image)) {
                g.drawImage(image, x, y, size, size, null);
                return;
            }
            Shape clip = g.getClip();
            g.clip(new RoundRectangle2D.Double(x, y, size, size, size / 3.0, size / 3.0));
            g.drawImage(image, x, y, size, size, null);
            g.setClip(clip);
        }
    }

    // ------------------------------------------------------------------ layout

    /** A component whose height depends on the width it is given. */
    interface Flow {
        int heightFor(int width);
    }

    static int heightOf(Component c, int width) {
        return c instanceof Flow flow ? flow.heightFor(width) : c.getPreferredSize().height;
    }

    /** One column, scrolled vertically, as wide as the window. */
    static final class Page extends JPanel implements Scrollable, Flow {
        /** Run after every reading. */
        final List<Runnable> live = new ArrayList<>();

        Page() {
            super(null);
            setOpaque(false);
        }

        /** Adds a part that repaints itself with every reading. */
        void addLive(JComponent c) {
            add(c);
            live.add(c::repaint);
        }

        private int inner(int width) {
            return Math.max(200, width - margin(width) * 2);
        }

        private static int margin(int width) {
            return width < 700 ? 12 : 24;
        }

        @Override
        public int heightFor(int width) {
            int y = 16;
            for (Component c : getComponents()) {
                y += heightOf(c, inner(width)) + 16;
            }
            return y + 8;
        }

        @Override
        public Dimension getPreferredSize() {
            int width = getParent() == null ? getWidth() : getParent().getWidth();
            return new Dimension(width, heightFor(width));
        }

        @Override
        public void doLayout() {
            int width = inner(getWidth());
            int x = margin(getWidth());
            int y = 16;
            for (Component c : getComponents()) {
                int h = heightOf(c, width);
                c.setBounds(x, y, width, h);
                y += h + 16;
            }
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return new Dimension(900, 560);
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 24;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height - 48;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return getParent() != null && getParent().getHeight() > getPreferredSize().height;
        }
    }

    /** As many equal columns as fit; each new block goes to the shortest one. */
    static final class Columns extends JPanel implements Flow {
        private static final int GAP = 16;

        Columns() {
            super(null);
            setOpaque(false);
        }

        private int arrange(int width, boolean apply) {
            int columns = Math.max(1, Math.min(getComponentCount(), (width + GAP) / (400 + GAP)));
            int each = (width - GAP * (columns - 1)) / columns;
            int[] bottom = new int[columns];
            for (Component c : getComponents()) {
                int column = 0;
                for (int i = 1; i < columns; i++) {
                    if (bottom[i] < bottom[column]) {
                        column = i;
                    }
                }
                int h = heightOf(c, each);
                if (apply) {
                    c.setBounds(column * (each + GAP), bottom[column], each, h);
                }
                bottom[column] += h + GAP;
            }
            int height = 0;
            for (int b : bottom) {
                height = Math.max(height, b - GAP);
            }
            return Math.max(0, height);
        }

        @Override
        public int heightFor(int width) {
            return arrange(width, false);
        }

        @Override
        public void doLayout() {
            arrange(getWidth(), true);
        }
    }

    /** White surface with a hairline edge. */
    static class Card extends JPanel {
        Card() {
            super(null);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            round(g, 0, 0, getWidth(), getHeight(), 8, colors().border);
            round(g, 1, 1, getWidth() - 2, getHeight() - 2, 7, colors().panelBackground);
            paintCard(g);
            g.dispose();
        }

        void paintCard(Graphics2D g) {
        }
    }

    /** A real button, for keyboards and screen readers, that draws itself. */
    abstract static class Clickable extends JButton {
        /** The ring shows people who use Tab where they are; nobody else needs it. */
        boolean byKeyboard;

        Clickable(String accessibleName, Runnable action) {
            getAccessibleContext().setAccessibleName(accessibleName);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addActionListener(e -> action.run());
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    byKeyboard = e.getCause() == java.awt.event.FocusEvent.Cause.TRAVERSAL_FORWARD
                            || e.getCause() == java.awt.event.FocusEvent.Cause.TRAVERSAL_BACKWARD;
                    if (byKeyboard) {
                        if (getParent() instanceof JComponent parent) {
                            parent.scrollRectToVisible(getBounds());
                        }
                    }
                    repaint();
                }
            });
        }

        @Override
        public void updateUI() {
            setUI(new BasicButtonUI());
        }

        boolean hot() {
            return getModel().isRollover() || getModel().isPressed();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            draw(g);
            if (isFocusOwner() && byKeyboard) {
                g.setColor(colors().accent);
                g.setStroke(new BasicStroke(2));
                g.draw(new RoundRectangle2D.Double(1.5, 1.5, getWidth() - 3, getHeight() - 3, 10, 10));
            }
            g.dispose();
        }

        abstract void draw(Graphics2D g);
    }

    /** Plain words that act as a link or a tab. */
    static final class TextButton extends Clickable {
        private final String label;
        private final Supplier<Boolean> selected;

        TextButton(String label, Supplier<Boolean> selected, Runnable action) {
            super(label, action);
            this.label = label;
            this.selected = selected;
            setPreferredSize(new Dimension(getFontMetrics(strong(13)).stringWidth(label) + 28, 32));
        }

        @Override
        void draw(Graphics2D g) {
            boolean on = selected.get();
            if (on || hot()) {
                round(g, 0, 0, getWidth(), getHeight(), 6, on ? colors().surface3 : colors().surface2);
            }
            g.setFont(strong(13));
            g.setColor(on ? colors().accent : colors().textPrimary);
            FontMetrics m = g.getFontMetrics();
            g.drawString(label, (getWidth() - m.stringWidth(label)) / 2, (getHeight() + m.getAscent() - m.getDescent()) / 2);
        }
    }

    // ------------------------------------------------------------------ facts

    /** A titled list of facts. Clicking a value copies it. */
    static final class Facts extends Card implements Flow {
        private static final int PAD = 18;
        private static final int TITLE = 46;
        private final String title;

        Facts(String title, List<Report.Row> rows, Runnable onTitle) {
            this.title = title;
            if (onTitle != null) {
                TextButton open = new TextButton("Open", () -> false, onTitle);
                open.getAccessibleContext().setAccessibleName("Open " + title);
                add(open);
            }
            // Values line up: one label width for the whole list, long enough for its longest label.
            FontMetrics metrics = getFontMetrics(text(13));
            int widest = rows.stream().mapToInt(r -> metrics.stringWidth(r.label)).max().orElse(0) + 24;
            for (Report.Row row : rows) {
                add(new Fact(row, widest));
            }
        }

        @Override
        public int heightFor(int width) {
            int y = TITLE;
            for (Component c : getComponents()) {
                if (c instanceof Fact fact) {
                    y += fact.heightFor(width - 2 * (PAD - 8));
                }
            }
            return y + 12;
        }

        @Override
        public void doLayout() {
            int y = TITLE;
            for (Component c : getComponents()) {
                if (c instanceof Fact fact) {
                    int h = fact.heightFor(getWidth() - 2 * (PAD - 8));
                    fact.setBounds(PAD - 8, y, getWidth() - 2 * (PAD - 8), h);
                    y += h;
                } else {
                    Dimension size = c.getPreferredSize();
                    c.setBounds(getWidth() - size.width - 8, 8, size.width, size.height);
                }
            }
        }

        @Override
        void paintCard(Graphics2D g) {
            g.setFont(strong(14));
            g.setColor(colors().textPrimary);
            int room = getWidth() - PAD * 2 - (getComponentCount() > 0 && getComponent(0) instanceof TextButton ? 70 : 0);
            g.drawString(fit(title, g.getFontMetrics(), room), PAD, 29);
        }
    }

    private static final class Fact extends Clickable implements Flow {
        private static final int LINE = 18;
        private final Report.Row row;
        private final int wanted;
        private boolean revealed;
        private boolean copied;

        Fact(Report.Row row, int wanted) {
            super(row.sensitive ? row.label + ", hidden" : row.label + ": " + row.value, () -> {
            });
            this.row = row;
            this.wanted = wanted;
            revealed = !row.sensitive;
            setToolTipText(revealed ? "Click to copy" : "Hidden for screenshots. Click to show");
            addActionListener(e -> click());
        }

        private void click() {
            if (!revealed) {
                revealed = true;
                setToolTipText("Click to copy");
                getAccessibleContext().setAccessibleName(row.label + ": " + row.value);
                revalidate();
                repaint();
                return;
            }
            Export.copyText(row.value);
            copied = true;
            repaint();
            Timer timer = new Timer(1200, e -> {
                copied = false;
                repaint();
            });
            timer.setRepeats(false);
            timer.start();
        }

        private int labelWidth(int width) {
            return Math.max(Math.min(150, width * 2 / 5), Math.min(wanted, width * 3 / 5));
        }

        private List<TextLayout> lines(int width) {
            String value = copied ? "Copied" : revealed ? row.value : "Show";
            return wrap(value, text(13), this, width - 16 - labelWidth(width));
        }

        @Override
        public int heightFor(int width) {
            boolean was = copied;
            copied = false; // the message must not move the rows below
            int lines = lines(width).size();
            copied = was;
            return lines * LINE + 9;
        }

        @Override
        void draw(Graphics2D g) {
            if (hot()) {
                round(g, 0, 0, getWidth(), getHeight(), 5, colors().surface1);
            }
            g.setFont(text(13));
            g.setColor(colors().textSecondary);
            int labelWidth = labelWidth(getWidth());
            g.drawString(fit(row.label, g.getFontMetrics(), labelWidth - 12), 8, 18);
            g.setColor(copied || !revealed ? colors().accent : colors().textPrimary);
            int y = 18;
            for (TextLayout line : lines(getWidth())) {
                line.draw(g, 8 + labelWidth, y);
                y += LINE;
            }
        }
    }

    // ------------------------------------------------------------------ live parts

    /** One number with a name. Hidden while the value is null. */
    record Stat(String label, Supplier<String> value) {
    }

    static final class Stats extends JPanel implements Flow {
        private final List<Stat> stats;

        Stats(List<Stat> stats) {
            this.stats = stats;
            setOpaque(false);
        }

        private long shown() {
            return stats.stream().filter(s -> s.value.get() != null).count();
        }

        private int perRow(int width) {
            return (int) Math.max(1, Math.min(shown(), width / 132));
        }

        @Override
        public int heightFor(int width) {
            long shown = shown();
            return (int) ((shown + perRow(width) - 1) / perRow(width)) * 52;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            int i = 0;
            int perRow = perRow(getWidth());
            int cell = Math.min(240, getWidth() / perRow);
            for (Stat stat : stats) {
                String value = stat.value.get();
                if (value == null) {
                    continue;
                }
                int x = i % perRow * cell;
                int y = i / perRow * 52;
                g.setFont(text(12));
                g.setColor(colors().textSecondary);
                g.drawString(stat.label, x, y + 14);
                g.setFont(strong(17));
                g.setColor(colors().textPrimary);
                g.drawString(fit(value, g.getFontMetrics(), cell - 10), x, y + 37);
                i++;
            }
            g.dispose();
        }
    }

    /** Draws a series so that its newest point touches the right edge. */
    static void curve(Graphics2D g, double[] series, int span, double top, double x, double y, double w, double h,
                      Color color, boolean fill) {
        if (series.length > span) {
            series = java.util.Arrays.copyOfRange(series, series.length - span, series.length);
        }
        if (series.length < 2) {
            return;
        }
        Path2D line = new Path2D.Double();
        double step = w / (span - 1);
        double start = x + w - step * (series.length - 1);
        for (int i = 0; i < series.length; i++) {
            double px = start + i * step;
            double py = y + h - h * Math.max(0, Math.min(1, series[i] / top));
            if (i == 0) {
                line.moveTo(px, py);
            } else {
                line.lineTo(px, py);
            }
        }
        if (fill) {
            Path2D area = new Path2D.Double(line);
            area.lineTo(x + w, y + h);
            area.lineTo(start, y + h);
            area.closePath();
            g.setColor(fade(color, 34));
            g.fill(area);
        }
        g.setColor(color);
        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(line);
    }

    /** Percentages always fill to 100; transfer rates to the highest point shown, but at least 1 MB/s. */
    static double top(boolean rate, double[]... all) {
        if (!rate) {
            return 100;
        }
        double top = 1 << 20;
        for (double[] series : all) {
            for (double v : series) {
                top = Math.max(top, v);
            }
        }
        return top;
    }

    /** One line on a graph. */
    record Line(String name, String key) {
    }

    static final class Graph extends Card implements Flow {
        private final String title;
        private final boolean rate;
        private final List<Line> lines;

        Graph(String title, boolean rate, Line... lines) {
            this.title = title;
            this.rate = rate;
            this.lines = List.of(lines);
            getAccessibleContext().setAccessibleName(title + " graph");
        }

        @Override
        public int heightFor(int width) {
            return Math.max(180, Math.min(280, width / 5));
        }

        @Override
        void paintCard(Graphics2D g) {
            int x = 18;
            int y = 46;
            int w = getWidth() - 36;
            int h = getHeight() - y - 18;
            double[][] series = lines.stream().map(l -> History.series(l.key)).toArray(double[][]::new);
            double top = top(rate, series);

            g.setColor(colors().surface2);
            for (int i = 0; i <= 4; i++) {
                g.fill(new java.awt.geom.Rectangle2D.Double(x, y + h * i / 4.0, w, 1));
            }
            g.setFont(strong(14));
            g.setColor(colors().textPrimary);
            g.drawString(title, x, 29);

            int right = x + w;
            for (int i = lines.size() - 1; i >= 0; i--) {
                Color color = i == 0 ? colors().accent : colors().accent2;
                History.Track track = History.track(lines.get(i).key);
                String now = track == null ? "Waiting" : rate ? Report.rate(track.last) : percent(track.last);
                String label = lines.size() == 1 ? now : lines.get(i).name + " " + now;
                g.setFont(strong(13));
                g.setColor(colors().textPrimary);
                right(g, label, right, 29);
                right -= g.getFontMetrics().stringWidth(label) + 8;
                if (lines.size() > 1) {
                    round(g, right - 10, 20, 10, 10, 3, color);
                    right -= 28;
                }
            }
            for (int i = lines.size() - 1; i >= 0; i--) {
                curve(g, series[i], History.LENGTH, top, x, y, w, h, i == 0 ? colors().accent : colors().accent2, i == 0);
            }
        }
    }

    /** One column per hardware thread. */
    static final class Threads extends Card implements Flow {
        private static final int CELL = 26;

        private static double[] loads() {
            return Specs.live().threadLoads;
        }

        private static int perRow(int width) {
            int fit = Math.max(1, (width - 36) / CELL);
            int n = Math.max(1, loads().length);
            return n <= fit ? n : Math.max(1, fit / 8 * 8 == 0 ? fit : fit / 8 * 8);
        }

        @Override
        public int heightFor(int width) {
            int rows = (loads().length + perRow(width) - 1) / perRow(width);
            return 52 + rows * 58;
        }

        @Override
        void paintCard(Graphics2D g) {
            g.setFont(strong(14));
            g.setColor(colors().textPrimary);
            g.drawString("Load of each thread", 18, 29);
            double[] loads = loads();
            int perRow = perRow(getWidth());
            double cell = Math.min(120, (getWidth() - 36.0) / perRow);
            g.setFont(text(10));
            for (int i = 0; i < loads.length; i++) {
                double x = 18 + i % perRow * cell;
                int y = 46 + i / perRow * 58;
                double w = cell - 5;
                round(g, x, y, w, 36, 3, colors().surface2);
                double h = Math.max(2, 36 * Math.min(100, loads[i]) / 100);
                round(g, x, y + 36 - h, w, h, Math.min(3, h / 2), colors().accent);
                g.setColor(colors().textSecondary);
                String n = String.valueOf(i + 1);
                g.drawString(n, (float) (x + (w - g.getFontMetrics().stringWidth(n)) / 2), y + 49);
            }
        }
    }

    /** Named bars: volumes, video memory, battery. */
    record Bar(String name, Supplier<String> detail, Supplier<Double> percent) {
    }

    static final class Bars extends Card implements Flow {
        private final String title;
        private final List<Bar> bars;

        Bars(String title, List<Bar> bars) {
            this.title = title;
            this.bars = bars;
        }

        @Override
        public int heightFor(int width) {
            return 46 + bars.size() * 44 + 6;
        }

        @Override
        void paintCard(Graphics2D g) {
            g.setFont(strong(14));
            g.setColor(colors().textPrimary);
            g.drawString(title, 18, 29);
            int y = 46;
            for (Bar bar : bars) {
                Double percent = bar.percent.get();
                String detail = bar.detail.get();
                g.setFont(text(13));
                g.setColor(colors().textSecondary);
                right(g, detail, getWidth() - 18, y + 14);
                int room = getWidth() - 48 - g.getFontMetrics().stringWidth(detail);
                g.setColor(colors().textPrimary);
                g.drawString(fit(bar.name, g.getFontMetrics(), room), 18, y + 14);
                bar(g, 18, y + 23, getWidth() - 36, 8, percent == null ? 0 : percent);
                y += 44;
            }
        }
    }

    // ------------------------------------------------------------------ input and scrolling

    static final class SearchField extends JTextField {
        SearchField(Consumer<String> onChange) {
            setFont(text(13));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(6, 32, 6, 10));
            setPreferredSize(new Dimension(220, 32));
            setForeground(colors().textPrimary);
            setCaretColor(colors().textPrimary);
            setSelectionColor(colors().surface3);
            setSelectedTextColor(colors().textPrimary);
            getAccessibleContext().setAccessibleName("Search specs");
            getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(javax.swing.event.DocumentEvent e) {
                    onChange.accept(getText());
                }

                @Override
                public void removeUpdate(javax.swing.event.DocumentEvent e) {
                    onChange.accept(getText());
                }

                @Override
                public void changedUpdate(javax.swing.event.DocumentEvent e) {
                }
            });
            addFocusListener(new java.awt.event.FocusAdapter() {
                @Override
                public void focusGained(java.awt.event.FocusEvent e) {
                    repaint();
                }

                @Override
                public void focusLost(java.awt.event.FocusEvent e) {
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = smooth(graphics);
            round(g, 0, 0, getWidth(), getHeight(), 6, isFocusOwner() ? colors().accent : colors().border);
            round(g, 1, 1, getWidth() - 2, getHeight() - 2, 5, colors().panelBackground);
            g.setColor(colors().textSecondary);
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new java.awt.geom.Ellipse2D.Double(11, 10, 9, 9));
            g.draw(new java.awt.geom.Line2D.Double(19, 18, 22.5, 21.5));
            if (getText().isEmpty()) {
                g.setFont(getFont());
                g.drawString("Search", 32, (getHeight() + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2);
            }
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    static JScrollBar thinScrollBar() {
        return new JScrollBar(JScrollBar.VERTICAL) {
            @Override
            public void updateUI() {
                setUI(new ThinScrollBar());
                setOpaque(false);
                setPreferredSize(new Dimension(12, 0));
            }

            @Override
            public int getUnitIncrement(int direction) {
                return 24;
            }
        };
    }

    static JScrollPane scroll() {
        JScrollPane pane = new JScrollPane(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        pane.setBorder(null);
        pane.setOpaque(false);
        pane.getViewport().setOpaque(false);
        pane.setVerticalScrollBar(thinScrollBar());
        pane.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                pane.getViewport().getView().revalidate(); // heights depend on the width
            }
        });
        return pane;
    }

    private static final class ThinScrollBar extends BasicScrollBarUI {
        private static JButton none() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setFocusable(false);
            return b;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return none();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return none();
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
        }

        @Override
        protected void paintThumb(Graphics graphics, JComponent c, Rectangle r) {
            Graphics2D g = smooth(graphics);
            round(g, r.x + 3, r.y + 2, r.width - 6, r.height - 4, 3, fade(colors().textSecondary, isDragging || isThumbRollover() ? 170 : 90));
            g.dispose();
        }
    }
}
