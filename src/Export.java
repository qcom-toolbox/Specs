//Export.java

import com.qcomtoolbox.specsapi.Report;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/** Copies or saves the full report. Serial numbers and addresses stay out unless the user ticks the box. */
final class Export {
    private Export() {
    }

    static void copyText(String text) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
    }

    static void copy() {
        if (Specs.isReady()) {
            copyText(Report.text(Specs.hardware(), Specs.live(), false));
        }
    }

    static void save(JFrame parent) {
        if (!Specs.isReady()) {
            return;
        }
        FileNameExtensionFilter text = new FileNameExtensionFilter("Text (*.txt)", "txt");
        FileNameExtensionFilter json = new FileNameExtensionFilter("JSON (*.json)", "json");
        JCheckBox personal = new JCheckBox("<html>Include serial numbers<br>and network addresses</html>");
        personal.setVerticalTextPosition(SwingConstants.TOP);
        JPanel options = new JPanel(new BorderLayout());
        options.setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 0));
        options.add(personal, BorderLayout.NORTH);

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save report");
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.addChoosableFileFilter(text);
        chooser.addChoosableFileFilter(json);
        chooser.setFileFilter(text);
        chooser.setAccessory(options);
        chooser.setSelectedFile(new File("Specs report"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File file = chooser.getSelectedFile();
        String name = file.getName().toLowerCase();
        boolean asJson = name.endsWith(".json") || !name.endsWith(".txt") && chooser.getFileFilter() == json;
        if (!name.endsWith(".json") && !name.endsWith(".txt")) {
            file = new File(file.getParentFile(), file.getName() + (asJson ? ".json" : ".txt"));
        }
        if (file.exists() && JOptionPane.showConfirmDialog(parent, file.getName() + " already exists. Replace it?",
                "Save report", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            Files.writeString(file.toPath(), asJson
                    ? Report.json(Specs.hardware(), Specs.live(), personal.isSelected())
                    : Report.text(Specs.hardware(), Specs.live(), personal.isSelected()));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(parent, "The report could not be saved: " + e.getMessage(), "Save report",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
