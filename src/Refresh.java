//Refresh.java

import javax.swing.*;

/** Reads the hardware on one background thread and hands the results to the window. */
public class Refresh {
    private static final java.util.concurrent.ScheduledExecutorService worker =
            java.util.concurrent.Executors.newSingleThreadScheduledExecutor(task -> {
                Thread thread = new Thread(task, "hardware reader");
                thread.setDaemon(true);
                return thread;
            });
    private static java.util.concurrent.ScheduledFuture<?> autoRefresh;

    /** First read, then automatic refreshes at the saved interval. */
    public static void start() {
        refreshNow(false);
        worker.schedule(() -> refresh(false), 1, java.util.concurrent.TimeUnit.SECONDS); // loads need two readings
        schedule();
    }

    /** @param rescan also look for added or removed hardware */
    public static void refreshNow(boolean rescan) {
        worker.execute(() -> refresh(rescan));
    }

    private static void refresh(boolean rescan) {
        try {
            if (rescan || Specs.hardware() == null) {
                Specs.scan();
            }
            com.qcomtoolbox.specsapi.Live live = Specs.poll();
            SwingUtilities.invokeLater(() -> {
                History.record(live);
                GUI.showReadings(rescan);
            });
        } catch (Exception e) {
            System.err.println("Unexpected error while updating system specs: " + e.getMessage());
        }
    }

    private static void schedule() {
        if (autoRefresh != null) {
            autoRefresh.cancel(false);
            autoRefresh = null;
        }
        int seconds = ThemeManager.getRefreshSeconds();
        if (seconds > 0) {
            autoRefresh = worker.scheduleWithFixedDelay(() -> refresh(false), seconds, seconds,
                    java.util.concurrent.TimeUnit.SECONDS);
        }
    }

    public static void showAutoRefreshDialog(JFrame parent) {
        String[] options = {"1 second", "2 seconds", "5 seconds", "10 seconds", "15 seconds", "60 seconds", "Custom", "Disabled"};
        String selected = (String) JOptionPane.showInputDialog(
                parent,
                "Select Auto Refresh Interval:",
                "Auto Refresh",
                JOptionPane.QUESTION_MESSAGE,
                null,
                options,
                options[1]
        );

        if (selected != null) {
            switch (selected) {
                case "1 second" -> setAutoRefresh(1);
                case "2 seconds" -> setAutoRefresh(2);
                case "5 seconds" -> setAutoRefresh(5);
                case "10 seconds" -> setAutoRefresh(10);
                case "15 seconds" -> setAutoRefresh(15);
                case "60 seconds" -> setAutoRefresh(60);
                case "Custom" -> handleCustomInterval(parent);
                case "Disabled" -> stopAutoRefresh();
            }
        }
    }

    private static void handleCustomInterval(JFrame parent) {
        String input = JOptionPane.showInputDialog(parent, "Enter custom interval in seconds (only numbers):");
        if (input != null) {
            try {
                int customInterval = Integer.parseInt(input);
                if (customInterval > 0) {
                    setAutoRefresh(customInterval);
                } else {
                    JOptionPane.showMessageDialog(parent, "Enter a positive number.", "Error", JOptionPane.ERROR_MESSAGE);
                }
            } catch (NumberFormatException e) {
                JOptionPane.showMessageDialog(parent, "Invalid input. Auto refresh disabled.", "Error", JOptionPane.ERROR_MESSAGE);
                stopAutoRefresh();
            }
        }
    }

    private static void setAutoRefresh(int seconds) {
        ThemeManager.setRefreshSeconds(seconds);
        schedule();
    }

    private static void stopAutoRefresh() {
        setAutoRefresh(0);
    }
}
