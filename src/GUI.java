//GUI.java

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.Objects;

public class GUI {
    private static ImageIcon icon;
    private static JFrame jframe;
    private static JPanel view;

    public static void main(String[] args) {
        System.setProperty("sun.awt.noerasebackground", "true"); // no flashing while the window is resized

        icon = new ImageIcon(Objects.requireNonNull(GUI.class.getResource("/icon/Icon 128x128.png")));
        try {
            jframe = new JFrame("Specs");
        } catch (HeadlessException e) {
            System.out.println("Run me with a GUI idiot");
            System.exit(1);
        }
        jframe.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        boolean classic = ThemeManager.getViewMode() == ThemeManager.ViewMode.CLASSIC;
        jframe.setSize(classic ? new Dimension(1200, 600) : new Dimension(1100,
                Math.min(890, GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds().height))); // every tile
        jframe.setMinimumSize(new Dimension(480, 360));
        jframe.setLocationRelativeTo(null);
        jframe.setIconImage(icon.getImage());

        ThemeManager.initialize();
        view = createView();
        jframe.add(view, BorderLayout.CENTER);
        jframe.setJMenuBar(createMenuBar());

        jframe.setVisible(true);

        Refresh.start();
    }

    /** Colours are fixed when a menu is made, so a new theme needs new menus. */
    static void themeChanged() {
        if (view != null) {
            jframe.setJMenuBar(createMenuBar());
            jframe.revalidate();
        }
    }

    private static JPanel createView() {
        return ThemeManager.getViewMode() == ThemeManager.ViewMode.CLASSIC ? createClassicPanel() : new ModernView();
    }

    private static JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        if (ThemeManager.getViewMode() == ThemeManager.ViewMode.MODERN) {
            menuBar.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
        }

        JMenu fileMenu = createStyledMenu("File");

        JMenuItem refreshMenuItem = createStyledMenuItem("Refresh");
        refreshMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0));
        refreshMenuItem.addActionListener(e -> Refresh.refreshNow(true));
        fileMenu.add(refreshMenuItem);

        int menuKey = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        JMenuItem copyMenuItem = createStyledMenuItem("Copy Report");
        copyMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_C, menuKey | InputEvent.SHIFT_DOWN_MASK));
        copyMenuItem.addActionListener(e -> Export.copy());
        fileMenu.add(copyMenuItem);

        JMenuItem saveMenuItem = createStyledMenuItem("Save Report...");
        saveMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, menuKey));
        saveMenuItem.addActionListener(e -> Export.save(jframe));
        fileMenu.add(saveMenuItem);

        JMenuItem uploadMenuItem = createStyledMenuItem("Validate");
        uploadMenuItem.addActionListener(e -> new Upload().uploadSpecs());
        fileMenu.add(uploadMenuItem);

        JMenu settingsMenu = createStyledMenu("Settings");

        JMenuItem autoRefreshMenuItem = createStyledMenuItem("Auto Refresh");
        autoRefreshMenuItem.addActionListener(e -> Refresh.showAutoRefreshDialog(jframe));
        settingsMenu.add(autoRefreshMenuItem);

        JMenu themeMenu = createStyledMenu("Theme");
        ButtonGroup themeGroup = new ButtonGroup();
        for (ThemeManager.ThemeMode mode : ThemeManager.ThemeMode.values()) {
            JRadioButtonMenuItem themeItem = createStyledRadioButtonMenuItem(mode.getLabel());
            themeItem.setSelected(mode == ThemeManager.getMode());
            themeItem.addActionListener(e -> ThemeManager.setMode(mode));
            themeGroup.add(themeItem);
            themeMenu.add(themeItem);
        }
        settingsMenu.add(themeMenu);

        JMenu viewMenu = createStyledMenu("View");
        ButtonGroup viewGroup = new ButtonGroup();
        for (ThemeManager.ViewMode mode : ThemeManager.ViewMode.values()) {
            JRadioButtonMenuItem viewItem = createStyledRadioButtonMenuItem(mode.getLabel());
            viewItem.setSelected(mode == ThemeManager.getViewMode());
            viewItem.addActionListener(e -> switchViewMode(mode));
            viewGroup.add(viewItem);
            viewMenu.add(viewItem);
        }
        settingsMenu.add(viewMenu);

        JMenuItem aboutItem = createStyledMenuItem("About");
        aboutItem.addActionListener(e -> About.showAbout(jframe));
        settingsMenu.add(aboutItem);
        fileMenu.add(settingsMenu);

        JMenuItem quitMenuItem = createStyledMenuItem("Quit");
        quitMenuItem.addActionListener(e -> System.exit(0));
        fileMenu.addSeparator();
        fileMenu.add(quitMenuItem);

        menuBar.add(fileMenu);

        JMenu stressTestMenu = createStyledMenu("Stress Test");
        JMenuItem stressTestMenuItem = createStyledMenuItem("Stress Test");
        stressTestMenuItem.addActionListener(e -> StressTest.showStressTest(jframe, icon));
        stressTestMenu.add(stressTestMenuItem);
        menuBar.add(stressTestMenu);

        JMenu helpMenu = createStyledMenu("Help");
        JMenuItem helpMenuItem = createStyledMenuItem("Help");
        helpMenuItem.addActionListener(e -> Help.showHelp(jframe, icon));
        helpMenu.add(helpMenuItem);
        menuBar.add(helpMenu);

        return menuBar;
    }

    private static JMenu createStyledMenu(String text) {
        return styled(new JMenu(text));
    }

    private static JMenuItem createStyledMenuItem(String text) {
        return styled(new JMenuItem(text));
    }

    private static JRadioButtonMenuItem createStyledRadioButtonMenuItem(String text) {
        return styled(new JRadioButtonMenuItem(text));
    }

    /** The classic view keeps Java's own menus. */
    private static <T extends JMenuItem> T styled(T item) {
        if (ThemeManager.getViewMode() == ThemeManager.ViewMode.MODERN) {
            item.setFont(Ui.text(14));
            item.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        }
        return item;
    }

    private static JPanel createClassicPanel() {
        JPanel panel = new JPanel(new GridLayout(2, 2, 10, 10));
        for (SpecsTab tab : SpecsTab.ALL) {
            panel.add(Specs.isReady() ? InfoPanel.createInfoPanel(tab.title(), tab.text().get(), tab.icon().get())
                    : InfoPanel.createInfoPanel(tab.title(), "", null));
        }
        return panel;
    }

    private static void refreshClassicPanel() {
        for (int i = 0; i < SpecsTab.ALL.size(); i++) {
            SpecsTab tab = SpecsTab.ALL.get(i);
            InfoPanel.updateInfoPanel((JPanel) view.getComponent(i), tab.text().get(), tab.icon().get());
        }
    }

    /** Shows what was just read. */
    static void showReadings(boolean rescanned) {
        if (view instanceof ModernView modern) {
            modern.showReadings(rescanned);
        } else {
            refreshClassicPanel();
        }
    }

    static void switchViewMode(ThemeManager.ViewMode mode) {
        jframe.remove(view);
        view = null;
        ThemeManager.setViewMode(mode);
        view = createView();
        jframe.add(view, BorderLayout.CENTER);
        themeChanged();
        jframe.repaint();
    }
}
