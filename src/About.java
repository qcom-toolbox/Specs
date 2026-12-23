//About.java

import javax.swing.*;
import java.util.Objects;

public class About {
    static final String VERSION = "3.0.0 Beta 3";

    public static void showAbout(JFrame parent) {
        ImageIcon icon = new ImageIcon(Objects.requireNonNull(GUI.class.getResource("/icon/Icon 128x128.png")));
        JOptionPane.showMessageDialog(parent,
                "Specs\nVersion " + VERSION + "\n© 2026\nFree software under the GNU GPL v3",
                "About",
                JOptionPane.INFORMATION_MESSAGE,
                icon);
    }
}
