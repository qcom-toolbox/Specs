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

        icon = new ImageIcon(Objects.requireNonNull(GUI.class.getResource("/icon/Icon 128x128.png")));
        try {
            jframe = new JFrame("Specs");
        } catch (HeadlessException e) {
            System.out.println("Run me with a GUI idiot");
            System.exit(1);
        }
        jframe.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        jframe.setSize(1000, 700);
        jframe.setMinimumSize(new Dimension(640, 400));
        jframe.setLocationRelativeTo(null);
        jframe.setIconImage(icon.getImage());
        jframe.setLayout(new BorderLayout());

        view = createView();
        jframe.add(view, BorderLayout.CENTER);

        jframe.setJMenuBar(createMenuBar());

        ThemeManager.initialize(jframe);

        jframe.setVisible(true);

        Refresh.start();
    }

    private static JPanel createView() {
        return ThemeManager.getViewMode() == ThemeManager.ViewMode.CLASSIC ? createClassicPanel() : new ModernView();
    }

    private static JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        int above = ThemeManager.getViewMode() == ThemeManager.ViewMode.MODERN ? 0 : ThemeManager.SPACING_SM;
        menuBar.setBorder(BorderFactory.createEmptyBorder(above, ThemeManager.SPACING_MD, above, ThemeManager.SPACING_MD));
        menuBar.setFont(ThemeManager.getFont(ThemeManager.FontScale.BODY, ThemeManager.FontWeight.REGULAR));
        menuBar.setBackground(ThemeManager.getPalette().panelBackground);
        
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
        JMenu menu = new JMenu(text);
        menu.setFont(ThemeManager.getFont(ThemeManager.FontScale.BODY, ThemeManager.FontWeight.MEDIUM));
        menu.setBorder(BorderFactory.createEmptyBorder(ThemeManager.SPACING_SM, 
                                                     ThemeManager.SPACING_MD, 
                                                     ThemeManager.SPACING_SM, 
                                                     ThemeManager.SPACING_MD));
        menu.setBackground(new Color(0, 0, 0, 0));
        return menu;
    }

    private static JMenuItem createStyledMenuItem(String text) {
        JMenuItem item = new JMenuItem(text);
        item.setFont(ThemeManager.getFont(ThemeManager.FontScale.BODY, ThemeManager.FontWeight.REGULAR));
        item.setBorder(BorderFactory.createEmptyBorder(ThemeManager.SPACING_SM, 
                                                     ThemeManager.SPACING_LG, 
                                                     ThemeManager.SPACING_SM, 
                                                     ThemeManager.SPACING_LG));
        item.setBackground(new Color(0, 0, 0, 0));
        return item;
    }

    private static JRadioButtonMenuItem createStyledRadioButtonMenuItem(String text) {
        JRadioButtonMenuItem item = new JRadioButtonMenuItem(text);
        item.setFont(ThemeManager.getFont(ThemeManager.FontScale.BODY, ThemeManager.FontWeight.REGULAR));
        item.setBorder(BorderFactory.createEmptyBorder(ThemeManager.SPACING_SM, 
                                                     ThemeManager.SPACING_LG, 
                                                     ThemeManager.SPACING_SM, 
                                                     ThemeManager.SPACING_LG));
        item.setBackground(new Color(0, 0, 0, 0));
        return item;
    }

    private static JPanel createClassicPanel() {
        SpecsTab.clearPanels();

        JPanel panel = new JPanel(new GridLayout(2, 2, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        for (SpecsTab tab : SpecsTab.getTabs()) {
            JPanel infoPanel = InfoPanel.createInfoPanel(tab.getTitle(), tab.getContent(), tab.getIcon());
            SpecsTab.bindPanel(tab.getId(), infoPanel);
            panel.add(infoPanel);
        }

        return panel;
    }

    /** Shows what was just read. */
    static void showReadings(boolean rescanned) {
        if (view instanceof ModernView modern) {
            modern.showReadings(rescanned);
        } else {
            SpecsTab.refreshAll();
        }
    }

    static void switchViewMode(ThemeManager.ViewMode mode) {
        ThemeManager.setViewMode(mode);
        jframe.remove(view);
        view = createView();
        jframe.add(view, BorderLayout.CENTER);
        jframe.setJMenuBar(createMenuBar());
        ThemeManager.applyToWindow(jframe);
        jframe.revalidate();
        jframe.repaint();
    }
}
