//ModernView.java

import com.qcomtoolbox.specsapi.Report;
import com.qcomtoolbox.specsapi.Sensor;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The modern view: every part of the PC on one sheet, one line each. A line opens the full details of that part.
 */
public class ModernView extends JPanel {
    private static final String OVERVIEW = "overview";
    private static final String SENSORS = "sensors";
    private static final String SEARCH = "search";

    private String place = OVERVIEW;
    private String query = "";
    private List<Part> parts = List.of();
    private Ui.Page page;
    private JScrollPane scroller;
    private Ui.SearchField search;
    /** Sensor groups the user opened. They survive theme changes and refreshes. */
    private final Set<String> opened = new HashSet<>();
    private int sensorCount;

    public ModernView() {
        super(new BorderLayout());
        if (Specs.isReady()) {
            parts = Part.all();
        }
        build();
        key(KeyStroke.getKeyStroke(KeyEvent.VK_F, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()), () -> {
            search.requestFocusInWindow();
            search.selectAll();
        });
        key(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), this::back);
        key(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, KeyEvent.ALT_DOWN_MASK), this::back);
    }

    private void key(KeyStroke stroke, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(stroke, stroke);
        getActionMap().put(stroke, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        });
    }

    private void back() {
        if (!query.isEmpty()) {
            search.setText(""); // also returns to the overview
        } else {
            go(OVERVIEW);
        }
    }

    /** Called when the theme changes: colours are read again while rebuilding. */
    void applyTheme(boolean dark) {
        int at = scroller.getVerticalScrollBar().getValue();
        build();
        SwingUtilities.invokeLater(() -> scroller.getVerticalScrollBar().setValue(at));
    }

    void showReadings(boolean rescanned) {
        if (parts.isEmpty() || rescanned) {
            parts = Part.all();
            int at = scroller.getVerticalScrollBar().getValue();
            build();
            SwingUtilities.invokeLater(() -> scroller.getVerticalScrollBar().setValue(at));
        } else if (place.equals(SENSORS) && sensorCount != Specs.live().sensors.size()) {
            showPage(); // a sensor appeared or went away
        } else {
            page.live.forEach(Runnable::run);
        }
    }

    private void go(String where) {
        place = where;
        if (!where.equals(SEARCH) && !query.isEmpty()) {
            query = "";
            search.setText("");
        }
        showPage();
        repaint();
    }

    private void build() {
        boolean typing = search != null && search.isFocusOwner();
        removeAll();
        setBackground(Ui.colors().windowBackground);
        setOpaque(true);
        add(header(), BorderLayout.NORTH);
        showPage();
        if (typing) {
            search.requestFocusInWindow();
        }
    }

    private JComponent header() {
        JPanel header = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                g.setColor(Ui.colors().panelBackground);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Ui.colors().border);
                g.fillRect(0, getHeight() - 1, getWidth(), 1);
            }
        };
        header.setBorder(BorderFactory.createEmptyBorder(12, 24, 12, 24));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(0, 0, 0, 6);
        header.add(new Ui.TextButton("Overview", () -> !place.equals(SENSORS) && !place.equals(SEARCH), () -> go(OVERVIEW)), c);
        header.add(new Ui.TextButton("Sensors", () -> place.equals(SENSORS), () -> go(SENSORS)), c);
        c.weightx = 1;
        header.add(Box.createGlue(), c);
        c.weightx = 0;
        c.insets = new Insets(0, 0, 0, 0);
        search = new Ui.SearchField(text -> {
            String wanted = text.trim();
            if (wanted.equals(query)) {
                return;
            }
            query = wanted;
            place = query.isEmpty() ? OVERVIEW : SEARCH;
            showPage();
            repaint();
        });
        if (!query.isEmpty()) {
            search.setText(query); // the same text again does not start a new search
        }
        search.setMinimumSize(search.getPreferredSize());
        header.add(search, c);
        return header;
    }

    private void showPage() {
        page = new Ui.Page();
        if (parts.isEmpty()) {
            page.add(message("Reading your hardware", "This takes a moment the first time."));
        } else if (place.equals(SENSORS)) {
            sensors();
        } else if (place.equals(SEARCH)) {
            results();
        } else {
            Part open = parts.stream().filter(p -> p.id.equals(place)).findFirst().orElse(null);
            if (open == null) {
                place = OVERVIEW;
                overview();
            } else {
                details(open);
            }
        }
        if (scroller != null) {
            remove(scroller);
        }
        scroller = Ui.scroll(page);
        add(scroller, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    private static JComponent message(String title, String text) {
        JPanel box = new JPanel() {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = Ui.smooth(graphics);
                g.setFont(Ui.strong(18));
                g.setColor(Ui.colors().textPrimary);
                g.drawString(title, 0, 40);
                g.setFont(Ui.text(13));
                g.setColor(Ui.colors().textSecondary);
                g.drawString(text, 0, 64);
                g.dispose();
            }
        };
        box.setOpaque(false);
        box.setPreferredSize(new Dimension(300, 80));
        return box;
    }

    // ------------------------------------------------------------------ overview

    private void overview() {
        page.addLive(new Sheet(parts));
        for (String note : Specs.hardware().notes) {
            if (!note.contains("HWiNFO")) { // that one belongs with the sensors
                page.add(new Note(note));
            }
        }
    }

    /** All rows on one surface. */
    private final class Sheet extends Ui.Card implements Ui.Flow {
        private static final int ROW = 74;

        Sheet(List<Part> parts) {
            for (Part part : parts) {
                add(new Row(part));
            }
        }

        @Override
        public int heightFor(int width) {
            return getComponentCount() * ROW + 2;
        }

        @Override
        public void doLayout() {
            for (int i = 0; i < getComponentCount(); i++) {
                getComponent(i).setBounds(1, 1 + i * ROW, getWidth() - 2, ROW);
            }
        }
    }

    private final class Row extends Ui.Clickable {
        private static final int NUMBERS = 170;
        private static final int GRAPH = 150;
        private final Part part;

        Row(Part part) {
            super(part.kind + ", " + part.name + ", " + part.facts, () -> go(part.id));
            this.part = part;
        }

        @Override
        void draw(Graphics2D g) {
            ThemeManager.Palette colors = Ui.colors();
            int w = getWidth();
            int h = getHeight();
            if (hot()) {
                Ui.round(g, 4, 4, w - 8, h - 8, 6, colors.surface1);
            }
            if (getY() > 1) {
                g.setColor(colors.border);
                g.fillRect(84, 0, w - 84, 1);
            }
            part.art.paint(g, 20, (h - 44) / 2, 44);

            int right = w - 22;
            String value = part.value.get();
            if (value != null) {
                g.setFont(Ui.strong(18));
                g.setColor(colors.textPrimary);
                Ui.right(g, value, right, 35);
                String detail = part.detail.get();
                if (detail != null) {
                    g.setFont(Ui.text(12));
                    g.setColor(colors.textSecondary);
                    Ui.right(g, detail, right, 54);
                }
                right -= NUMBERS;
                if (part.graph != null && w > 780) {
                    double[] series = History.series(part.graph);
                    g.setColor(colors.surface2);
                    g.fillRect(right - GRAPH, h - 20, GRAPH, 1);
                    Ui.curve(g, series, 60, Ui.top(part.rate, series), right - GRAPH, 20, GRAPH, h - 40, colors.accent, true);
                    right -= GRAPH + 24;
                }
            }

            int room = right - 84;
            g.setFont(Ui.text(12));
            g.setColor(colors.textSecondary);
            g.drawString(part.kind, 84, 21);
            g.setFont(Ui.strong(16));
            g.setColor(colors.textPrimary);
            g.drawString(Ui.fit(part.name, g.getFontMetrics(), room), 84, 41);
            g.setFont(Ui.text(13));
            g.setColor(colors.textSecondary);
            g.drawString(Ui.fit(part.facts, g.getFontMetrics(), room), 84, 60);
        }
    }

    /** Explains why something is missing. */
    private static final class Note extends JPanel implements Ui.Flow {
        private final String text;

        Note(String text) {
            this.text = text;
            setOpaque(false);
            getAccessibleContext().setAccessibleName(text);
        }

        @Override
        public int heightFor(int width) {
            return Ui.wrap(text, Ui.text(12), this, Math.min(width, 720)).size() * 18 + 4;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = Ui.smooth(graphics);
            g.setColor(Ui.colors().textSecondary);
            int y = 14;
            for (java.awt.font.TextLayout line : Ui.wrap(text, Ui.text(12), this, Math.min(getWidth(), 720))) {
                line.draw(g, 0, y);
                y += 18;
            }
            g.dispose();
        }
    }

    // ------------------------------------------------------------------ one part

    private void details(Part part) {
        page.add(new Title(part));
        for (JComponent block : part.blocks.get()) {
            page.addLive(block);
        }
        Ui.Columns columns = new Ui.Columns();
        for (Report.Section section : part.sections) {
            columns.add(new Ui.Facts(section.title, section.rows, null));
        }
        page.add(columns);
    }

    private final class Title extends JPanel {
        private final Part part;

        Title(Part part) {
            super(null);
            this.part = part;
            setOpaque(false);
            setPreferredSize(new Dimension(300, 92));
            add(new Ui.TextButton("\u2039  Overview", () -> false, () -> go(OVERVIEW)));
        }

        @Override
        public void doLayout() {
            Dimension size = getComponent(0).getPreferredSize();
            getComponent(0).setBounds(-14, 0, size.width, size.height);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = Ui.smooth(graphics);
            part.art.paint(g, 0, 42, 48);
            g.setFont(Ui.strong(22));
            g.setColor(Ui.colors().textPrimary);
            g.drawString(Ui.fit(part.name, g.getFontMetrics(), getWidth() - 66), 64, 64);
            g.setFont(Ui.text(13));
            g.setColor(Ui.colors().textSecondary);
            g.drawString(Ui.fit(Ui.dots(part.kind, part.facts), g.getFontMetrics(), getWidth() - 66), 64, 85);
            g.dispose();
        }
    }

    // ------------------------------------------------------------------ search

    private void results() {
        String wanted = query.toLowerCase(Locale.ENGLISH);
        Ui.Columns columns = new Ui.Columns();
        for (Part part : parts) {
            for (Report.Section section : part.sections) {
                boolean whole = (section.title + " " + part.kind).toLowerCase(Locale.ENGLISH).contains(wanted);
                List<Report.Row> rows = section.rows.stream().filter(r -> whole
                        || (r.label + " " + (r.sensitive ? "" : r.value)).toLowerCase(Locale.ENGLISH).contains(wanted)).toList();
                if (!rows.isEmpty()) {
                    columns.add(new Ui.Facts(section.title, rows, () -> go(part.id)));
                }
            }
        }
        page.add(columns.getComponentCount() > 0 ? columns
                : message("Nothing matches \u201C" + query + "\u201D", "Try a part or a property, such as \u201Cserial\u201D or \u201Ccache\u201D."));
    }

    // ------------------------------------------------------------------ sensors

    private void sensors() {
        List<Sensor> all = Specs.live().sensors;
        sensorCount = all.size();
        Map<String, List<Sensor>> groups = new LinkedHashMap<>();
        for (Sensor sensor : all) {
            // Thirty-two threads would bury everything else, so they get a group of their own.
            String group = sensor.device + (sensor.name.matches("(Thread|Core) \\d+\\b.*") ? ", each core and thread" : "");
            groups.computeIfAbsent(group, k -> new ArrayList<>()).add(sensor);
        }
        if (groups.isEmpty()) {
            page.add(message("No sensors found", "This system does not report any readings."));
            return;
        }
        List<Map.Entry<String, List<Sensor>>> ordered = new ArrayList<>(groups.entrySet());
        ordered.sort(java.util.Comparator.comparing(e -> e.getKey().endsWith(", each core and thread")));
        for (Map.Entry<String, List<Sensor>> group : ordered) {
            page.addLive(new SensorGroup(group.getKey(), group.getValue()));
        }
        for (String note : Specs.hardware().notes) {
            if (note.contains("HWiNFO") && all.stream().noneMatch(s -> s.kind == Sensor.Kind.VOLTAGE)) {
                page.add(new Note(note));
            }
        }
    }

    private final class SensorGroup extends Ui.Card implements Ui.Flow {
        private static final int LINE = 26;
        private final String title;
        private final List<Sensor> sensors;
        private final boolean folds;

        SensorGroup(String title, List<Sensor> sensors) {
            this.title = title;
            this.sensors = sensors;
            folds = title.endsWith(", each core and thread");
            if (folds) {
                add(new Ui.TextButton(isOpen() ? "Hide" : "Show " + sensors.size(), () -> false, () -> {
                    if (!opened.remove(title)) {
                        opened.add(title);
                    }
                    int at = scroller.getVerticalScrollBar().getValue();
                    showPage();
                    SwingUtilities.invokeLater(() -> scroller.getVerticalScrollBar().setValue(at));
                }));
            }
            getAccessibleContext().setAccessibleName(title);
        }

        private boolean isOpen() {
            return !folds || opened.contains(title);
        }

        @Override
        public void doLayout() {
            if (folds) {
                Dimension size = getComponent(0).getPreferredSize();
                getComponent(0).setBounds(getWidth() - size.width - 8, 8, size.width, size.height);
            }
        }

        @Override
        public int heightFor(int width) {
            return isOpen() ? 70 + sensors.size() * LINE + 8 : 48;
        }

        @Override
        void paintCard(Graphics2D g) {
            ThemeManager.Palette colors = Ui.colors();
            g.setFont(Ui.strong(14));
            g.setColor(colors.textPrimary);
            g.drawString(Ui.fit(title, g.getFontMetrics(), getWidth() - 130), 18, 29);
            if (!isOpen()) {
                return;
            }
            int column = Math.min(120, (getWidth() - 36) / 6);
            int right = getWidth() - 18;
            String[] heads = {"Average", "Highest", "Lowest", "Now"};
            g.setFont(Ui.text(12));
            g.setColor(colors.textSecondary);
            for (int i = 0; i < heads.length; i++) {
                Ui.right(g, heads[i], right - i * column, 60);
            }
            int y = 70;
            Rectangle clip = g.getClipBounds();
            for (Sensor sensor : sensors) {
                if (clip == null || y + LINE >= clip.y && y <= clip.y + clip.height) {
                    g.setColor(colors.surface2);
                    g.fillRect(18, y, getWidth() - 36, 1);
                    g.setFont(Ui.text(13));
                    g.setColor(colors.textPrimary);
                    g.drawString(Ui.fit(sensor.name, g.getFontMetrics(), right - 4 * column - 18), 18, y + 18);
                    History.Track track = History.track(sensor.key());
                    if (track != null) {
                        double[] values = {track.average(), track.max, track.min, track.last};
                        for (int i = 0; i < values.length; i++) {
                            g.setFont(i == 3 ? Ui.strong(13) : Ui.text(13));
                            g.setColor(i == 3 ? colors.textPrimary : colors.textSecondary);
                            Ui.right(g, reading(sensor, values[i]), right - i * column, y + 18);
                        }
                    }
                }
                y += LINE;
            }
        }
    }

    private static String reading(Sensor sensor, double value) {
        int decimals = switch (sensor.kind) {
            case VOLTAGE, CURRENT -> 3;
            case TEMPERATURE, POWER, LOAD -> 1;
            default -> 0;
        };
        return String.format(Locale.ENGLISH, "%." + decimals + "f %s", value, sensor.unit).trim();
    }
}
