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

    /** The version people know: "26H2 (build 26300)" rather than "10.0". */
    public static String getOperatingSystemRelease() {
        if (osName().contains("win") && hardware.os.version != null) {
            return hardware.os.version + (hardware.os.build == null ? "" : " (build " + hardware.os.build + ")");
        }
        return getOperatingSystemVersion();
    }

    public static String getComputerName() {
        return or(hardware.os.hostname, UNKNOWN);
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

    public static String getNetworkType() {
        Hardware.Network n = mainNetwork();
        return n == null ? "Not connected" : "Wi-Fi".equals(n.kind) ? "WiFi" : or(n.kind, UNKNOWN);
    }

    public static String getCpuName() {
        return shortCpuName(or(hardware.cpu.name, "Unknown CPU"));
    }

    /** "Intel(R) Core(TM) i5-12500T CPU @ 2.00GHz" → "Intel Core i5-12500T". */
    static String shortCpuName(String name) {
        return name.replaceAll("\\(.*?\\)", "")
                .replaceAll("(?i)\\s*@?\\s*\\d+(\\.\\d+)?\\s*GHz", "")
                .replaceAll("(?i)\\b\\d{1,2}(st|nd|rd|th)\\s+gen\\b", "")
                .replaceAll("(?i)\\s+\\d+-core\\b|\\s+(CPU|Processor)\\b", "")
                .replaceAll("\\s+", " ").trim();
    }

    public static String getCpuArch() {
        return or(hardware.cpu.architecture, UNKNOWN);
    }

    public static int getCpuCores() {
        return hardware.cpu.cores == null ? getCpuThreads() : hardware.cpu.cores;
    }

    public static int getCpuThreads() {
        return hardware.cpu.threads == null ? Runtime.getRuntime().availableProcessors() : hardware.cpu.threads;
    }

    public static long getCpuBaseClock() {
        return hardware.cpu.baseHz == null ? 0 : hardware.cpu.baseHz;
    }

    public static long getCpuCurrentClock() {
        return live == null || live.cpuHz == null ? 0 : live.cpuHz.longValue();
    }

    public static String getCpuCache(int level) {
        Long bytes = hardware.cpu.cacheTotal(level);
        return bytes == null ? UNKNOWN : com.qcomtoolbox.specsapi.Report.bytes(bytes);
    }

    public static String getCpuSupportedTechnologies() {
        return hardware.cpu.features.isEmpty() ? UNKNOWN : String.join(", ", hardware.cpu.features);
    }

    public static boolean supportsHyperThreading() {
        return getCpuThreads() > getCpuCores();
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

    public static String getGpuDisplayManager() {
        return or(hardware.os.displayServer, UNKNOWN);
    }

    public static String getGpuSupportedTechnologies() {
        return hardware.gpus.isEmpty() ? UNKNOWN : or(hardware.gpus.get(0).api, UNKNOWN);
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

    public static String getRamModules() {
        int fitted = hardware.memory.modules.size();
        Integer slots = hardware.memory.slots;
        return fitted == 0 ? UNKNOWN : slots == null || slots < fitted ? String.valueOf(fitted) : fitted + " of " + slots + " slots";
    }

    public static String getRamRanks() {
        return modules(m -> m.ranks);
    }

    public static String getDdrVersion() {
        return modules(m -> m.type);
    }

    public static String getFormFactor() {
        return modules(m -> m.formFactor);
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
