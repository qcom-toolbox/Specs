import javax.swing.*;
import java.awt.Desktop;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Upload {

    public void uploadSpecs() {
        if (!Specs.isReady()) {
            JOptionPane.showMessageDialog(null, "Still reading your hardware. Try again in a moment.");
            return;
        }

        // ===== 1. OWNER NAME =====
        String owner = JOptionPane.showInputDialog(
                null,
                "Enter the owner's name:",
                "Owner",
                JOptionPane.QUESTION_MESSAGE
        );
        if (owner == null || owner.trim().isEmpty()) {
            JOptionPane.showMessageDialog(
                    null,
                    "Owner name is required!",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
            return;
        }

        // ===== 2. DEVICE FRIENDLY NAME =====
        String denomination = JOptionPane.showInputDialog(
                null,
                "Enter a friendly name for the device\n(ex: Gaming PC, Pro Laptop, Windows Workstation, etc.):",
                "Friendly Name",
                JOptionPane.QUESTION_MESSAGE
        );
        // If empty or cancelled → default value
        if (denomination == null || denomination.trim().isEmpty()) {
            denomination = "Unnamed";
        }

        // ===== DESTINATION CHOICE =====
        String[] options = {"Send to a URL", "Save to a JSON file"};
        int choice = JOptionPane.showOptionDialog(
                null,
                "Where do you want to send / save the data?\n"
                        + "It lists your hardware. Serial numbers and network addresses are left out.",
                "Upload Options",
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[0]
        );
        if (choice == -1) {
            JOptionPane.showMessageDialog(
                    null,
                    "Operation cancelled.",
                    "Info",
                    JOptionPane.INFORMATION_MESSAGE
            );
            return;
        }

        String jsonData = ValidationReport.json(owner.trim(), denomination.trim());

        // ===== SEND OR SAVE =====
        if (choice == 0) {
            // Send to URL
            String siteUrl = JOptionPane.showInputDialog(
                    null,
                    "Enter the destination URL (ex: http://localhost/receiver.php):",
                    "Server URL",
                    JOptionPane.QUESTION_MESSAGE
            );
            if (siteUrl == null || siteUrl.trim().isEmpty()) {
                JOptionPane.showMessageDialog(
                        null,
                        "URL is required!",
                        "Error",
                        JOptionPane.ERROR_MESSAGE
                );
                return;
            }

            send(siteUrl.trim(), jsonData);
        } else {
            // Local save
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setDialogTitle("Save JSON file");

            // Use the friendly name in the suggested filename (sanitize special characters)
            String safeName = denomination.replaceAll("[^a-zA-Z0-9]", "_");
            fileChooser.setSelectedFile(
                    new java.io.File("Specs_" + safeName + ".json")
            );

            int selection = fileChooser.showSaveDialog(null);
            if (selection == JFileChooser.APPROVE_OPTION) {
                try (FileWriter fileWriter = new FileWriter(fileChooser.getSelectedFile(), java.nio.charset.StandardCharsets.UTF_8)) {
                    fileWriter.write(jsonData);
                    JOptionPane.showMessageDialog(
                            null,
                            "File saved successfully!",
                            "Success",
                            JOptionPane.INFORMATION_MESSAGE
                    );
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(
                            null,
                            "Error while saving file: " + e.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE
                    );
                    e.printStackTrace();
                }
            }
        }
    }

    /** Sends in the background, so that a slow server does not freeze the window. */
    private void send(String siteUrl, String json) {
        new SwingWorker<Answer, Void>() {
            @Override
            protected Answer doInBackground() {
                return post(siteUrl, json);
            }

            @Override
            protected void done() {
                Answer answer;
                try {
                    answer = get();
                } catch (Exception e) {
                    answer = new Answer(false, null, null);
                }
                show(answer);
            }
        }.execute();
    }

    private static void show(Answer answer) {
        if (!answer.sent) {
            JOptionPane.showMessageDialog(null, "Failed to send data." + (answer.problem == null ? "" : "\n" + answer.problem),
                    "Error", JOptionPane.ERROR_MESSAGE);
        } else if (answer.page == null || !Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            JOptionPane.showMessageDialog(null, "Data sent successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);
        } else {
            String[] options = {"Show it", "Close"};
            if (JOptionPane.showOptionDialog(null, "Data sent successfully!", "Success", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE, null, options, options[1]) == 0) {
                try {
                    Desktop.getDesktop().browse(answer.page);
                } catch (Exception e) {
                    JOptionPane.showMessageDialog(null, "Your report is at " + answer.page);
                }
            }
        }
    }

    /** What the server said. The page is where it shows the report, null when it does not tell. */
    record Answer(boolean sent, String problem, URI page) {
    }

    static Answer post(String siteUrl, String json) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(siteUrl);
            connection = (HttpURLConnection) url.openConnection();
            connection.setConnectTimeout(10_000);
            connection.setReadTimeout(20_000);
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            try (OutputStream os = connection.getOutputStream()) {
                os.write(json.getBytes(StandardCharsets.UTF_8));
            }
            int code = connection.getResponseCode();
            String body = read(code < 400 ? connection.getInputStream() : connection.getErrorStream());
            boolean isJson = String.valueOf(connection.getContentType()).startsWith("application/json");
            // Older servers answer everything with a redirect to their list, with any problem in its address.
            String legacyProblem = String.valueOf(connection.getURL().getQuery());
            boolean sent = code >= 200 && code < 300 && !legacyProblem.contains("status=error");
            if (!sent) {
                return new Answer(false, isJson ? field(body, "message") : "The server answered with code " + code + ".", null);
            }
            String page = isJson ? field(body, "url") : null;
            // Only ever a page of the server the report went to.
            URI address = page == null || !page.matches("[\\w.-]+\\?id=\\d+") ? null : url.toURI().resolve(page);
            return new Answer(true, null, address);
        } catch (IOException | URISyntaxException | RuntimeException e) {
            return new Answer(false, e instanceof UnknownHostException ? "There is no server at that address." : e.getMessage(), null);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        try (in) {
            return new String(in.readNBytes(65536), StandardCharsets.UTF_8);
        }
    }

    /** A text field of a flat JSON answer, or null. */
    private static String field(String json, String name) {
        Matcher m = Pattern.compile("\"" + name + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }
}
