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
    /** New hardware is waiting to be shown. */
    private boolean stale;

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
    void applyTheme() {
        keepingPlace(this::build);
    }

    /** Rebuilds without moving the page or dropping the keyboard's place. */
    private void keepingPlace(Runnable rebuild) {
        int at = scroller.getVerticalScrollBar().getValue();
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        String focused = owner instanceof Ui.Clickable c && c.byKeyboard && isAncestorOf(owner) ? owner.getAccessibleContext().getAccessibleName() : null;
        rebuild.run();
        validate();
        scroller.getVerticalScrollBar().setValue(at);
        if (focused != null) {
            focus(this, focused);
        }
    }

    private static boolean focus(Container in, String name) {
        for (Component c : in.getComponents()) {
            if (c instanceof Ui.Clickable && name.equals(c.getAccessibleContext().getAccessibleName())) {
                return c.requestFocusInWindow(java.awt.event.FocusEvent.Cause.TRAVERSAL_FORWARD);
            }
            if (c instanceof Container inner && focus(inner, name)) {
                return true;
            }
        }
        return false;
    }

    /** Replacing the page under a pressed button would lose the click, so that waits for the next reading. */
    private static boolean mouseDown;

    static {
        Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
            if (e.getID() == java.awt.event.MouseEvent.MOUSE_PRESSED || e.getID() == java.awt.event.MouseEvent.MOUSE_RELEASED) {
                mouseDown = e.getID() == java.awt.event.MouseEvent.MOUSE_PRESSED;
            }
        }, AWTEvent.MOUSE_EVENT_MASK);
    }

    void showReadings(boolean rescanned) {
        stale |= parts.isEmpty() || rescanned;
        if (mouseDown) {
            page.live.forEach(Runnable::run);
        } else if (stale) {
            stale = false;
            parts = Part.all();
            keepingPlace(this::showPage);
        } else if (place.equals(SENSORS) && sensorCount != Specs.live().sensors.size()) {
            keepingPlace(this::showPage); // a sensor appeared or went away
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
        scroller = Ui.scroll();
        add(scroller, BorderLayout.CENTER);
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
        scroller.setViewportView(page);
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
        page.addLive(new Tiles(parts));
        for (String note : Specs.hardware().notes) {
            if (!note.contains("HWiNFO")) { // that one belongs with the sensors
                page.add(new Note(note));
            }
        }
    }

    /** One tile for each part: as many columns as fit, stretched to fill the window. */
    private final class Tiles extends JPanel implements Ui.Flow {
        private static final int GAP = 14;
        private static final int LOW = 132;
        private static final int HIGH = 320;

        Tiles(List<Part> parts) {
            super(null);
            setOpaque(false);
            for (Part part : parts) {
                add(new Tile(part));
            }
        }

        private int columns(int width) {
            return Math.min(getComponentCount(), width >= 1200 ? 3 : width >= 700 ? 2 : 1);
        }

        private int rows(int width) {
            return (getComponentCount() + columns(width) - 1) / columns(width);
        }

        @Override
        public int heightFor(int width) {
            int room = scroller.getViewport().getHeight() - 40;
            for (Component c : page.getComponents()) {
                room -= c == this ? 0 : Ui.heightOf(c, width) + 16;
            }
            int rows = rows(width);
            return Math.max(rows * LOW, Math.min(rows * HIGH, room - (rows - 1) * GAP)) + (rows - 1) * GAP;
        }

        @Override
        public void doLayout() {
            int columns = columns(getWidth());
            int rows = rows(getWidth());
            int count = getComponentCount();
            for (int i = 0; i < count; i++) {
                int row = i / columns;
                int inRow = Math.min(columns, count - row * columns); // a short last row still fills the width
                int left = i % columns * (getWidth() + GAP) / inRow;
                int right = (i % columns + 1) * (getWidth() + GAP) / inRow - GAP;
                int top = row * (getHeight() + GAP) / rows;
                int bottom = (row + 1) * (getHeight() + GAP) / rows - GAP;
                getComponent(i).setBounds(left, top, right - left, bottom - top);
            }
        }
    }

    private final class Tile extends Ui.Clickable {
        private static final int PAD = 18;
        private final Part part;

        Tile(Part part) {
            super(part.kind + ", " + part.name + ", " + part.facts, () -> go(part.id));
            this.part = part;
        }

        @Override
        void draw(Graphics2D g) {
            ThemeManager.Palette colors = Ui.colors();
            int w = getWidth();
            int h = getHeight();
            Ui.round(g, 0, 0, w, h, 8, hot() ? colors.accent : colors.border);
            Ui.round(g, 1, 1, w - 2, h - 2, 7, hot() ? colors.surface1 : colors.panelBackground);

            // A big window gets bigger words and pictures, not just emptier tiles.
            double zoom = Math.max(1, Math.min(1.7, Math.min(h / 150.0, w / 470.0)));
            g.scale(zoom, zoom);
            w = (int) (w / zoom);
            h = (int) (h / zoom);

            int icon = Math.min(Math.max(64, Math.min(96, h - 2 * PAD - 36)), w / 5);
            part.art.paint(g, PAD, PAD, icon);

            int right = w - PAD;
            String value = part.value.get();
            if (value != null) {
                g.setFont(Ui.strong(20));
                g.setColor(colors.textPrimary);
                Ui.right(g, value, right, PAD + 18);
                int taken = g.getFontMetrics().stringWidth(value);
                String detail = part.detail.get();
                if (detail != null) {
                    g.setFont(Ui.text(12));
                    g.setColor(colors.textSecondary);
                    Ui.right(g, detail, right, PAD + 37);
                    taken = Math.max(taken, g.getFontMetrics().stringWidth(detail));
                }
                right -= Math.max(taken, 84) + 14; // room for a longer number, so the words beside it stay put
            }

            int left = PAD + icon + 16;
            g.setFont(Ui.text(12));
            g.setColor(colors.textSecondary);
            g.drawString(part.kind, left, PAD + 11);
            g.setFont(Ui.strong(16));
            g.setColor(colors.textPrimary);
            g.drawString(Ui.fit(part.name, g.getFontMetrics(), right - left), left, PAD + 32);
            g.setFont(Ui.text(13));
            g.setColor(colors.textSecondary);
            int y = PAD + 52;
            for (String line : Ui.lines(part.facts, g.getFontMetrics(), right - left, 2)) {
                g.drawString(line, left, y);
                y += 17;
            }

            if (part.graph != null) {
                int top = PAD + Math.max(icon, 72) + 8;
                double[] series = History.series(part.graph);
                g.setColor(colors.surface2);
                g.fillRect(PAD, h - 13, w - 2 * PAD, 1);
                Ui.curve(g, series, 60, Ui.top(part.rate, series), PAD, top, w - 2 * PAD, h - 13 - top, colors.accent, true);
            }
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
            setPreferredSize(new Dimension(300, 132));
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
            part.art.paint(g, 0, 42, 84);
            g.setFont(Ui.strong(22));
            g.setColor(Ui.colors().textPrimary);
            g.drawString(Ui.fit(part.name, g.getFontMetrics(), getWidth() - 104), 104, 80);
            g.setFont(Ui.text(13));
            g.setColor(Ui.colors().textSecondary);
            g.drawString(Ui.fit(Ui.dots(part.kind, part.facts), g.getFontMetrics(), getWidth() - 104), 104, 103);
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
                    keepingPlace(ModernView.this::showPage);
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
