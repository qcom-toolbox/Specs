// InfoPanel.java

import javax.swing.*;
import java.awt.*;
import java.util.Objects;

public class InfoPanel {
    private static final java.util.Map<String, ImageIcon> iconCache = new java.util.concurrent.ConcurrentHashMap<>();

    // General method to load an icon from a path
    private static ImageIcon loadIcon(String path) {
        return iconCache.computeIfAbsent(path, p -> {
            try {
                return new ImageIcon(Objects.requireNonNull(InfoPanel.class.getResource(p), "Icon not found: " + p));
            } catch (NullPointerException e) {
                System.err.println(e.getMessage());
                return new ImageIcon();
            }
        });
    }

    public static ImageIcon getUnknownIcon() {
        return loadIcon("/icon/Unknown 128x128.png");
    }

    // Method to get the OS icon
    public static ImageIcon getOsIcon() {
        String osName = System.getProperty("os.name").toLowerCase();
        String osVersion = System.getProperty("os.version", "").toLowerCase();

        String iconPath = getOsIconPath(osName, osVersion);
        return loadIcon(iconPath);
    }

    // Determine OS icon path based on the OS and version
    private static String getOsIconPath(String osName, String osVersion) {
        if (osName.contains("win")) {
            if (osName.contains("xp")) return "/icon/Windows XP 128x128.png";
            if (osName.contains("vista")) return "/icon/Windows Vista 128x128.png";
            if (osName.contains("7")) return "/icon/Windows 7 128x128.png";
            if (osName.contains("8.1")) return "/icon/Windows 8.1 128x128.png";
            if (osName.contains("8")) return "/icon/Windows 8 128x128.png";
            if (osName.contains("10")) return "/icon/Windows 10 128x128.png";
            if (osName.contains("11")) return "/icon/Windows 11 128x128.png";
            return "/icon/Microsoft Windows 128x128.png";
        } else if (osName.contains("mac")) {
            return getMacOsIconPath(osVersion);
        } else if (osName.contains("unix") || osName.contains("linux")) {
            return "/icon/" + Logos.linux(Specs.getOperatingSystemVersion()) + " 128x128.png";
        } else if (osName.contains("bsd")) {
            return "/icon/" + Logos.bsd(Specs.getOperatingSystemVersion()) + " 128x128.png";
        } else {
            return "/icon/Unknown 128x128.png";
        }
    }

    // Get macOS icon path based on version
    private static String getMacOsIconPath(String osVersion) {
        if (osVersion.contains("10.15")) return "/icon/Mac OS 10.15 128x128.png";
        if (osVersion.contains("10.14")) return "/icon/Mac OS 10.14 128x128.png";
        if (osVersion.contains("10.13")) return "/icon/Mac OS 10.13 128x128.png";
        if (osVersion.contains("10.12")) return "/icon/Mac OS 10.12 128x128.png";
        if (osVersion.contains("10.11")) return "/icon/Mac OS 10.11 128x128.png";
        if (osVersion.contains("10.10")) return "/icon/Mac OS 10.10 128x128.png";
        if (osVersion.contains("10.9")) return "/icon/Mac OS 10.9 128x128.png";
        if (osVersion.contains("10.8")) return "/icon/Mac OS 10.8 128x128.png";
        if (osVersion.contains("10.7")) return "/icon/Mac OS 10.7 128x128.png";
        if (osVersion.contains("10.6")) return "/icon/Mac OS 10.6 128x128.png";
        if (osVersion.contains("10.5")) return "/icon/Mac OS 10.5 128x128.png";
        if (osVersion.contains("10.4")) return "/icon/Mac OS 10.4 128x128.png";
        if (osVersion.contains("10.3")) return "/icon/Mac OS 10.3 128x128.png";
        if (osVersion.contains("10.2")) return "/icon/Mac OS 10.2 128x128.png";
        if (osVersion.contains("10.1")) return "/icon/Mac OS 10.1 128x128.png";
        if (osVersion.contains("10.0")) return "/icon/Mac OS 10.0 128x128.png";
        String major = osVersion.split("\\.")[0];
        if (major.matches("1[1-5]|26|27")) return "/icon/Mac OS " + major + " 128x128.png";
        return "/icon/Apple Mac OS 128x128.png";
    }

    private static ImageIcon named(String name) {
        return loadIcon("/icon/" + name + " 128x128.png");
    }

    public static ImageIcon getCpuIcon(String cpuInfo) {
        return named(Logos.cpu(cpuInfo));
    }

    // Method to get the RAM icon
    public static ImageIcon getRamIcon() {
        return loadIcon("/icon/RAM 128x128.png");
    }

    public static ImageIcon getGpuIcon(String gpuInfo) {
        return named(Logos.gpu(gpuInfo));
    }

    /** One box of the classic view, laid out as it was in version 2.0.1. */
    public static JPanel createInfoPanel(String title, String info, ImageIcon icon) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.setBorder(BorderFactory.createTitledBorder(title));

        JLabel iconLabel = new JLabel(icon);
        iconLabel.setBorder(BorderFactory.createEmptyBorder(0, 5, 0, 5));

        JTextPane textPane = new JTextPane();
        textPane.setText(info);
        textPane.setEditable(false);
        textPane.setFont(new Font("Monospaced", Font.PLAIN, 14));
        textPane.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        textPane.setFocusable(false);
        textPane.setOpaque(false);

        panel.add(iconLabel);
        panel.add(textPane);
        return panel;
    }

    public static void updateInfoPanel(JPanel panel, String info, ImageIcon icon) {
        ((JLabel) panel.getComponent(0)).setIcon(icon);
        JTextPane textPane = (JTextPane) panel.getComponent(1);
        if (!textPane.getText().replace("\r", "").equals(info)) {
            textPane.setText(info);
        }
    }
}
