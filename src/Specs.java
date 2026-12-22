//Specs.java

import com.qcomtoolbox.specsapi.Hardware;
import com.qcomtoolbox.specsapi.Live;
import com.qcomtoolbox.specsapi.SpecsApi;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Everything the app knows about this PC. The values come from Specs-API
 * (https://github.com/qcom-toolbox/Specs-API) and are read on a background thread, so the getters never wait.
 */
public class Specs {
    static final String UNKNOWN = "Unknown";

    private static volatile Hardware hardware;
    private static volatile Live live;

    /** Reads the hardware. Takes a moment: never call it on the Swing thread. */
    static void scan() {
        hardware = hardware == null ? SpecsApi.hardware() : SpecsApi.rescan();
    }

    /** Takes fresh live readings. Never call it on the Swing thread. */
    static Live poll() {
        live = SpecsApi.live();
        return live;
    }

    static boolean isReady() {
        return hardware != null && live != null;
    }

    static Hardware hardware() {
        return hardware;
    }

    static Live live() {
        return live;
    }

    private static String or(Object value, String fallback) {
        return value == null ? fallback : value.toString();
    }

    private static String osName() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ENGLISH);
    }

    public static String getOperatingSystemName() {
        return System.getProperty("os.name", UNKNOWN).replace("-", " ");
    }

    /** The version in the form the validation server expects: "10.0", "15.4.1", "Arch Linux 6.14.3". */
    public static String getOperatingSystemVersion() {
        String version = System.getProperty("os.version", UNKNOWN);
        if (hardware != null && hardware.os.name != null && !osName().contains("win") && !osName().contains("mac")) {
            version = hardware.os.name + " " + or(hardware.os.version, version);
        }
        return version.replace("-", " ");
    }

    /** The adapter that carries traffic: connected and real before connected and virtual. */
    static Hardware.Network mainNetwork() {
        Hardware.Network best = null;
        int bestScore = 0;
        for (Hardware.Network n : hardware.networks) {
            int score = !Boolean.TRUE.equals(n.connected) ? 0 : "Virtual".equals(n.kind) ? 1 : n.addresses.isEmpty() ? 2 : 3;
            if (score > bestScore) {
                best = n;
                bestScore = score;
            }
        }
        return best;
    }

    public static String getCpuName() {
        return shortCpuName(or(hardware.cpu.name, "Unknown CPU"));
    }

    /** The name as the maker writes it, for the classic view: "12th Gen Intel Core i5-12500T". */
    static String getCpuFullName() {
        return or(hardware.cpu.name, "Unknown CPU").replaceAll("\\(.*?\\)", "")
                .replaceAll("(?i)\\s*(CPU)?\\s*@\\s*\\d+(\\.\\d+)?\\s*GHz", "").replaceAll("\\s+", " ").trim();
    }

    /** "Intel(R) Core(TM) i5-12500T CPU @ 2.00GHz" → "Intel Core i5-12500T". */
    static String shortCpuName(String name) {
        return name.replaceAll("\\(.*?\\)", "")
                .replaceAll("(?i)\\s*@?\\s*\\d+(\\.\\d+)?\\s*GHz", "")
                .replaceAll("(?i)\\b\\d{1,2}(st|nd|rd|th)\\s+gen\\b", "")
                .replaceAll("(?i)\\s+\\d+-core\\b|\\s+(CPU|Processor)\\b", "")
                .replaceAll("\\s+", " ").trim();
    }

    public static int getCpuCores() {
        return hardware.cpu.cores == null ? getCpuThreads() : hardware.cpu.cores;
    }

    public static int getCpuThreads() {
        return hardware.cpu.threads == null ? Runtime.getRuntime().availableProcessors() : hardware.cpu.threads;
    }

    public static List<GpuInfo> getAllGpus() {
        List<GpuInfo> result = new ArrayList<>();
        for (Hardware.Gpu gpu : hardware.gpus) {
            result.add(new GpuInfo(or(gpu.name, "Unknown GPU"), gpu.vramBytes == null ? 0 : gpu.vramBytes >> 20));
        }
        return result;
    }

    public static String getGpuName() {
        return hardware.gpus.isEmpty() ? "Unknown GPU" : or(hardware.gpus.get(0).name, "Unknown GPU");
    }

    /** Megabytes; 0 when the GPU shares system memory. */
    public static String getGpuVram() {
        List<GpuInfo> gpus = getAllGpus();
        return String.valueOf(gpus.isEmpty() ? 0 : gpus.get(0).getVram());
    }

    public static long getRamSize() {
        Long total = hardware.memory.totalBytes;
        return total == null ? -1 : total >> 20;
    }

    public static long getRamUsed() {
        return live == null || live.memoryUsed == null ? -1 : live.memoryUsed >> 20;
    }

    public static long getRamFree() {
        long total = getRamSize();
        long used = getRamUsed();
        return total < 0 || used < 0 ? -1 : total - used;
    }

    private static String modules(java.util.function.Function<Hardware.Module, Object> what) {
        String all = hardware.memory.modules.stream().map(what).filter(java.util.Objects::nonNull).map(Object::toString)
                .distinct().collect(Collectors.joining(" + "));
        return all.isEmpty() ? UNKNOWN : all;
    }

    public static String getRamSpeed() {
        String speed = modules(m -> m.configuredMts != null ? m.configuredMts : m.ratedMts);
        return speed.equals(UNKNOWN) ? speed : speed + " MT/s";
    }

    public static String getDdrVersion() {
        return modules(m -> m.type);
    }

    public static class GpuInfo {
        private final String name;
        private final long vram;

        public GpuInfo(String name, long vram) {
            this.name = name;
            this.vram = vram;
        }

        public String getName() {
            return name;
        }

        public long getVram() {
            return vram;
        }
    }
}
