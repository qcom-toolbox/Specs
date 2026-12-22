import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ThemeManager {

    public enum ThemeMode {
        SYSTEM("System"),
        LIGHT("Light"),
        DARK("Dark");

        private final String label;

        ThemeMode(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        public static ThemeMode fromLabel(String label) {
            for (ThemeMode mode : values()) {
                if (mode.label.equalsIgnoreCase(label)) {
                    return mode;
                }
            }
            return SYSTEM;
        }
    }

    public enum ViewMode {
        MODERN("Modern"),
        CLASSIC("Classic");

        private final String label;

        ViewMode(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        public static ViewMode fromLabel(String label) {
            // "Legacy" is what earlier versions saved for the classic view.
            return "Classic".equalsIgnoreCase(label) || "Legacy".equalsIgnoreCase(label) ? CLASSIC : MODERN;
        }
    }

    public static final class Palette {
        public final Color windowBackground;
        public final Color panelBackground;
        public final Color textPrimary;
        public final Color textSecondary;
        public final Color border;
        public final Color tabSelected;
        public final Color tabBackground;
        public final Color accent;
        public final Color surface1;
        public final Color surface2;
        public final Color surface3;
        public final Color success;
        public final Color warning;
        public final Color error;
        /** Second colour in graphs that show two things. */
        public final Color accent2;

        public Palette(Color windowBackground, Color panelBackground, Color textPrimary,
                       Color textSecondary, Color border, Color tabSelected,
                       Color tabBackground, Color accent, Color surface1, Color surface2,
                       Color surface3, Color success, Color warning, Color error,
                       Color accent2) {
            this.windowBackground = windowBackground;
            this.panelBackground = panelBackground;
            this.textPrimary = textPrimary;
            this.textSecondary = textSecondary;
            this.border = border;
            this.tabSelected = tabSelected;
            this.tabBackground = tabBackground;
            this.accent = accent;
            this.surface1 = surface1;
            this.surface2 = surface2;
            this.surface3 = surface3;
            this.success = success;
            this.warning = warning;
            this.error = error;
            this.accent2 = accent2;
        }

        public boolean isDark() {
            return luminance(windowBackground) < 0.5;
        }

        private static double luminance(Color color) {
            return (0.299 * color.getRed() + 0.587 * color.getGreen() + 0.114 * color.getBlue()) / 255.0;
        }
    }

    // The modern view borrows its colours from a circuit board: green solder mask and copper.
    private static final Palette MODERN_LIGHT_PALETTE = new Palette(
            new Color(0xEFF2F1),
            new Color(0xFFFFFF),
            new Color(0x15201D),
            new Color(0x566661),
            new Color(0xDAE1DE),
            new Color(0xFFFFFF),
            new Color(0xEFF2F1),
            new Color(0x0B7A53),
            new Color(0xF5F8F7),
            new Color(0xE3E9E7),
            new Color(0xD6EBE2),
            new Color(0x0B7A53),
            new Color(0x9A6700),
            new Color(0xC23B2E),
            new Color(0xB4602A)
    );

    private static final Palette MODERN_DARK_PALETTE = new Palette(
            new Color(0x101514),
            new Color(0x182020),
            new Color(0xE7EEEB),
            new Color(0x98A8A3),
            new Color(0x283331),
            new Color(0x182020),
            new Color(0x101514),
            new Color(0x43C48C),
            new Color(0x1E2827),
            new Color(0x2A3634),
            new Color(0x1C3B2F),
            new Color(0x43C48C),
            new Color(0xE0A93B),
            new Color(0xF0776A),
            new Color(0xE0945A)
    );

    private static final Path PREFERENCES_PATH = Path.of(
            System.getProperty("user.home"), ".specs", "preferences.properties"
    );

    private static ThemeMode currentMode = ThemeMode.SYSTEM;
    private static Palette currentPalette = MODERN_LIGHT_PALETTE;
    private static ViewMode currentViewMode = ViewMode.MODERN;
    private static int refreshSeconds = 2;

    static {
        loadPreference();
    }

    private ThemeManager() {
    }

    public static void initialize() {
        applyTheme();
        startSystemThemeWatcher();
    }

    public static ThemeMode getMode() {
        return currentMode;
    }

    public static Palette getPalette() {
        return currentPalette;
    }

    public static ViewMode getViewMode() {
        return currentViewMode;
    }

    public static void setMode(ThemeMode mode) {
        currentMode = mode;
        savePreference();
        applyTheme();
    }

    public static void setViewMode(ViewMode mode) {
        currentViewMode = mode;
        savePreference();
        applyTheme();
    }

    /** Seconds between automatic refreshes; 0 when switched off. */
    static int getRefreshSeconds() {
        return refreshSeconds;
    }

    static void setRefreshSeconds(int seconds) {
        refreshSeconds = seconds;
        savePreference();
    }

    public static void applyTheme() {
        boolean dark = resolveDarkMode();
        currentPalette = dark ? MODERN_DARK_PALETTE : MODERN_LIGHT_PALETTE;
        CHANGED.forEach(key -> UIManager.put(key, null)); // back to Java's own look, which is all the classic view uses
        CHANGED.clear();
        if (currentViewMode == ViewMode.MODERN) {
            applyUIManagerDefaults(currentPalette);
        }
        applyPlatformWindowAppearance();

        for (Window window : Window.getWindows()) {
            if (window instanceof RootPaneContainer) {
                SwingUtilities.updateComponentTreeUI(window);
            }
            applyToWindow(window);
        }
        GUI.themeChanged();
    }

    private static void applyWindowBackground(Window window, Color background) {
        window.setBackground(background);
        if (window instanceof RootPaneContainer rootPaneContainer) {
            JRootPane rootPane = rootPaneContainer.getRootPane();
            if (rootPane != null) {
                rootPane.setOpaque(true);
                rootPane.setBackground(background);
                rootPane.getContentPane().setBackground(background);
                rootPane.getLayeredPane().setBackground(background);
            }
        }
    }

    private static void applyPlatformWindowAppearance() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("mac")) {
            applyMacWindowAppearance();
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void applyMacWindowAppearance() {
        try {
            Class<?> appClass = Class.forName("com.apple.eawt.Application");
            Object app = appClass.getMethod("getApplication").invoke(null);
            Class<?> modeClass = Class.forName("com.apple.laf.aqua.AquaAppearance$AppearanceMode");
            String modeName = switch (currentMode) {
                case DARK -> "DARK";
                case LIGHT -> "LIGHT";
                case SYSTEM -> "SYSTEM";
            };
            Object mode = Enum.valueOf((Class<Enum>) modeClass, modeName);
            appClass.getMethod("setAppearance", modeClass).invoke(app, mode);
        } catch (ReflectiveOperationException ignored) {
            // Older JDKs fall back to Swing-only theming.
        }
    }

    public static void applyToComponentTree(Component component) {
        if (component instanceof ModernView modernView) {
            modernView.applyTheme(); // has its own look
            return;
        }
        if (component instanceof JComponent jComponent) {
            styleComponent(jComponent);
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                applyToComponentTree(child);
            }
        }
    }

    public static void applyToWindow(Window window) {
        if (currentViewMode == ViewMode.CLASSIC) {
            applyWindowBackground(window, UIManager.getColor("control"));
        } else {
            applyWindowBackground(window, currentPalette.windowBackground);
            applyToComponentTree(window);
        }
        window.repaint();
    }

    private static void styleComponent(JComponent component) {
        Palette palette = currentPalette;

        if (component instanceof JPanel) {
            component.setBackground(palette.panelBackground);
            component.setForeground(palette.textPrimary);
            component.setOpaque(true);
        } else if (component instanceof JRootPane rootPane) {
            rootPane.setOpaque(true);
            rootPane.setBackground(palette.windowBackground);
        } else if (component instanceof JTabbedPane tabbedPane) {
            tabbedPane.setBackground(palette.windowBackground);
            tabbedPane.setForeground(palette.textPrimary);
            tabbedPane.setOpaque(true);
        } else if (component.getParent() instanceof JTabbedPane && component instanceof JPanel) {
            component.setBackground(palette.panelBackground);
            component.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        } else if (component instanceof JScrollPane scrollPane) {
            scrollPane.setBackground(palette.windowBackground);
            scrollPane.getViewport().setBackground(palette.panelBackground);
            scrollPane.setOpaque(true);
        } else if (component instanceof JTextPane textPane) {
            textPane.setBackground(new Color(0, 0, 0, 0));
            textPane.setForeground(palette.textPrimary);
            textPane.setOpaque(false);
        } else if (component instanceof JTextArea textArea) {
            textArea.setBackground(palette.panelBackground);
            textArea.setForeground(palette.textPrimary);
        } else if (component instanceof JLabel label) {
            label.setForeground(palette.textPrimary);
        } else if (component instanceof JMenuBar || component instanceof JMenu || component instanceof JMenuItem) {
            component.setBackground(palette.panelBackground);
            component.setForeground(palette.textPrimary);
        }

        javax.swing.border.Border border = component.getBorder();
        if (border instanceof javax.swing.border.CompoundBorder compound) {
            border = compound.getInsideBorder();
        }
        if (border instanceof javax.swing.border.TitledBorder titledBorder) {
            titledBorder.setTitleColor(palette.textSecondary);
        }
    }

    private static boolean resolveDarkMode() {
        return switch (currentMode) {
            case DARK -> true;
            case LIGHT -> false;
            case SYSTEM -> isSystemDarkMode();
        };
    }

    static boolean isSystemDarkMode() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("mac")) {
            return isMacDarkMode();
        }
        if (os.contains("win")) {
            return isWindowsDarkMode();
        }
        return isLinuxDarkMode();
    }

    private static boolean isMacDarkMode() {
        try {
            Process process = new ProcessBuilder("defaults", "read", "-g", "AppleInterfaceStyle").start();
            String output = new String(process.getInputStream().readAllBytes()).trim();
            process.waitFor();
            return "Dark".equalsIgnoreCase(output);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isWindowsDarkMode() {
        try {
            Process process = new ProcessBuilder(
                    "reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
                    "/v", "AppsUseLightTheme"
            ).start();
            String output = new String(process.getInputStream().readAllBytes());
            process.waitFor();
            return output.contains("0x0");
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isLinuxDarkMode() {
        try {
            Process process = new ProcessBuilder(
                    "gsettings", "get", "org.gnome.desktop.interface", "color-scheme"
            ).start();
            String output = new String(process.getInputStream().readAllBytes()).trim();
            process.waitFor();
            if (output.toLowerCase().contains("dark")) {
                return true;
            }
        } catch (Exception ignored) {
        }

        try {
            Process process = new ProcessBuilder(
                    "gsettings", "get", "org.gnome.desktop.interface", "gtk-theme"
            ).start();
            String output = new String(process.getInputStream().readAllBytes()).trim().toLowerCase();
            process.waitFor();
            return output.contains("dark");
        } catch (Exception e) {
            return false;
        }
    }

    private static final java.util.Set<String> CHANGED = new java.util.HashSet<>();

    private static void put(String key, Object value) {
        CHANGED.add(key);
        UIManager.put(key, value);
    }

    private static void applyUIManagerDefaults(Palette palette) {
        boolean dark = palette.isDark();

        put("Panel.background", palette.panelBackground);
        put("Viewport.background", palette.panelBackground);
        put("TextArea.background", palette.panelBackground);
        put("TextPane.background", palette.panelBackground);
        put("TextField.background", palette.panelBackground);
        put("ComboBox.background", palette.panelBackground);
        put("List.background", palette.panelBackground);
        put("Table.background", palette.panelBackground);
        put("ScrollPane.background", palette.windowBackground);
        put("ScrollBar.background", palette.windowBackground);
        put("MenuBar.background", palette.panelBackground);
        put("Menu.background", palette.panelBackground);
        put("MenuItem.background", palette.panelBackground);
        put("PopupMenu.background", palette.panelBackground);
        put("OptionPane.background", palette.panelBackground);
        put("Frame.background", palette.windowBackground);
        put("Dialog.background", palette.windowBackground);
        put("window", palette.windowBackground);
        put("control", palette.panelBackground);

        for (String menu : new String[]{"Menu", "MenuItem", "RadioButtonMenuItem"}) {
            put(menu + ".background", palette.panelBackground);
            put(menu + ".foreground", palette.textPrimary);
            put(menu + ".selectionBackground", palette.surface3);
            put(menu + ".selectionForeground", palette.textPrimary);
            put(menu + ".acceleratorForeground", palette.textSecondary);
            put(menu + ".acceleratorSelectionForeground", palette.textSecondary);
            put(menu + ".borderPainted", false);
        }
        put("PopupMenu.border", BorderFactory.createLineBorder(palette.border));
        put("Separator.foreground", palette.border);
        put("Separator.background", palette.panelBackground);
        put("TextField.caretForeground", palette.textPrimary);
        put("ComboBox.foreground", palette.textPrimary);
        put("List.foreground", palette.textPrimary);
        put("ToolTip.background", palette.panelBackground);
        put("ToolTip.foreground", palette.textPrimary);
        put("ToolTip.border", BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(palette.border),
                BorderFactory.createEmptyBorder(4, 8, 4, 8)));

        put("Panel.foreground", palette.textPrimary);
        put("Label.foreground", palette.textPrimary);
        put("TextArea.foreground", palette.textPrimary);
        put("TextPane.foreground", palette.textPrimary);
        put("TextField.foreground", palette.textPrimary);
        put("Menu.foreground", palette.textPrimary);
        put("MenuItem.foreground", palette.textPrimary);
        put("OptionPane.messageForeground", palette.textPrimary);

        put("TabbedPane.background", palette.windowBackground);
        put("TabbedPane.foreground", palette.textPrimary);
        put("TabbedPane.selected", palette.tabSelected);
        put("TabbedPane.contentAreaColor", palette.windowBackground);
        put("TabbedPane.unselectedBackground", palette.tabBackground);
        put("TabbedPane.highlight", palette.accent);
        put("TabbedPane.focus", palette.accent);
        put("TabbedPane.borderHightlightColor", palette.border);
        put("TabbedPane.darkShadow", palette.border);
        put("TabbedPane.shadow", palette.border);

        // Modern scrollbar styling with enhanced appearance
        put("ScrollBar.width", 14);
        put("ScrollBar.thumb", dark ? new Color(90, 95, 110) : new Color(170, 175, 190));
        put("ScrollBar.thumbDarkShadow", dark ? new Color(70, 75, 85) : new Color(150, 155, 170));
        put("ScrollBar.thumbShadow", dark ? new Color(80, 85, 95) : new Color(160, 165, 180));
        put("ScrollBar.track", palette.windowBackground);
        put("ScrollBar.trackHighlight", palette.tabBackground);
        put("ScrollBar.foreground", dark ? new Color(90, 95, 110) : new Color(170, 175, 190));
        put("ScrollBar.background", palette.windowBackground);

        // Button styling
        put("Button.background", palette.accent);
        put("Button.foreground", palette == MODERN_DARK_PALETTE ? palette.windowBackground : Color.WHITE);
        put("Button.focus", palette.accent);
        put("Button.select", palette.surface2);

        if (dark) {
            put("nimbusBase", palette.panelBackground);
            put("nimbusBlueGrey", palette.tabBackground);
            put("control", palette.panelBackground);
        }
    }

    private static void startSystemThemeWatcher() {
        // Asking the system starts a small program, so it happens off the Swing thread.
        Timer timer = new Timer(10000, e -> {
            if (currentMode == ThemeMode.SYSTEM) {
                Thread check = new Thread(() -> {
                    boolean dark = isSystemDarkMode();
                    SwingUtilities.invokeLater(() -> {
                        if (currentMode == ThemeMode.SYSTEM && currentPalette.isDark() != dark) {
                            applyTheme();
                        }
                    });
                }, "system theme check");
                check.setDaemon(true);
                check.start();
            }
        });
        timer.setRepeats(true);
        timer.start();
    }

    private static void loadPreference() {
        Properties properties = new Properties();
        if (Files.exists(PREFERENCES_PATH)) {
            try (InputStream input = Files.newInputStream(PREFERENCES_PATH)) {
                properties.load(input);
                currentMode = ThemeMode.fromLabel(properties.getProperty("theme", ThemeMode.SYSTEM.getLabel()));
                currentViewMode = ViewMode.fromLabel(properties.getProperty("view", ViewMode.MODERN.getLabel()));
                refreshSeconds = Integer.parseInt(properties.getProperty("refresh", String.valueOf(refreshSeconds)));
            } catch (IOException | IllegalArgumentException e) {
                currentMode = ThemeMode.SYSTEM;
                currentViewMode = ViewMode.MODERN;
            }
        }
    }

    private static void savePreference() {
        try {
            Files.createDirectories(PREFERENCES_PATH.getParent());
            Properties properties = new Properties();
            if (Files.exists(PREFERENCES_PATH)) {
                try (InputStream input = Files.newInputStream(PREFERENCES_PATH)) {
                    properties.load(input);
                }
            }
            properties.setProperty("theme", currentMode.getLabel());
            properties.setProperty("view", currentViewMode.getLabel());
            properties.setProperty("refresh", String.valueOf(refreshSeconds));
            try (OutputStream output = Files.newOutputStream(PREFERENCES_PATH)) {
                properties.store(output, "Specs preferences");
            }
        } catch (IOException e) {
            System.err.println("Could not save theme preference: " + e.getMessage());
        }
    }
}
