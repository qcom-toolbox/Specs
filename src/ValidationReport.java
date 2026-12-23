//ValidationReport.java

import com.qcomtoolbox.specsapi.Hardware;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What "Validate" sends to a Specs Server (https://github.com/qcom-toolbox/Specs-Server), as JSON.
 *
 * <p>The basic fields are those every server has always taken. "format" says which version of the details follows;
 * older servers ignore both. What identifies a machine is left out, because servers show reports publicly:
 * serial numbers, network addresses, the computer's network name, folder names and what is plugged in over USB.
 */
final class ValidationReport {
    static final String FORMAT = "v0";

    private ValidationReport() {
    }

    static String json(String owner, String denomination) {
        Hardware hw = Specs.hardware();
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("os", Specs.getOperatingSystemName());
        report.put("version", Specs.getOperatingSystemVersion());
        report.put("cpu", Specs.getCpuName());
        // Text, as older servers have always received them.
        report.put("cores", String.valueOf(Specs.getCpuCores()));
        report.put("threads", String.valueOf(Specs.getCpuThreads()));
        report.put("gpu", Specs.getGpuName());
        report.put("vram", Specs.getGpuVram());
        report.put("ram", String.valueOf(Specs.getRamSize()));
        report.put("owner", owner);
        report.put("denomination", denomination);
        report.put("device", isPortable(hw) ? "laptop" : "desktop");
        report.put("format", FORMAT);
        report.put("details", details(hw));
        StringBuilder out = new StringBuilder();
        write(out, report);
        return out.toString();
    }

    private static boolean isPortable(Hardware hw) {
        return hw.battery != null;
    }

    /** Pairs of name and value, without the values this machine did not report. */
    private static Map<String, Object> map(Object... pairs) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            Object value = pairs[i + 1];
            boolean empty = value == null || value instanceof Map<?, ?> m && m.isEmpty() || value instanceof List<?> l && l.isEmpty();
            if (!empty) {
                map.put((String) pairs[i], value);
            }
        }
        return map;
    }

    private static Map<String, Object> details(Hardware hw) {
        List<Object> modules = new ArrayList<>();
        for (Hardware.Module m : hw.memory.modules) {
            modules.add(map("slot", m.slot, "bank", m.bank, "bytes", m.bytes, "type", m.type, "formFactor", m.formFactor, "manufacturer", m.manufacturer,
                    "partNumber", m.partNumber, "ratedMts", m.ratedMts, "configuredMts", m.configuredMts,
                    "ratedCasLatency", m.ratedCasLatency, "latencyNs", m.latencyNs, "voltage", m.voltage, "ranks", m.ranks));
        }
        List<Object> gpus = new ArrayList<>();
        for (Hardware.Gpu g : hw.gpus) {
            gpus.add(map("name", g.name, "vendor", g.vendor, "architecture", g.architecture, "vramBytes", g.vramBytes,
                    "memoryType", g.memoryType, "memoryMaker", g.memoryMaker, "memoryBytesPerSecond", g.memoryBytesPerSecond, "cores", g.cores,
                    "busWidthBits", g.busWidthBits, "maxCoreHz", g.maxCoreHz, "maxMemoryHz", g.maxMemoryHz, "powerLimitWatts", g.powerLimitWatts,
                    "driverVersion", g.driverVersion, "driverDate", g.driverDate, "pcieCurrent", g.pcieCurrent, "pcieMax", g.pcieMax, "api", g.api));
        }
        List<Object> drives = new ArrayList<>();
        for (Hardware.Drive d : hw.drives) {
            if (!Boolean.TRUE.equals(d.removable)) {
                drives.add(map("model", d.model, "vendor", d.vendor, "bus", d.bus, "kind", d.kind, "bytes", d.bytes, "link", d.link,
                        "healthPercent", d.healthPercent, "powerOnHours", d.powerOnHours, "powerCycles", d.powerCycles,
                        "bytesRead", d.bytesRead, "bytesWritten", d.bytesWritten, "trim", d.trim));
            }
        }
        List<Object> displays = new ArrayList<>();
        for (Hardware.Display d : hw.displays) {
            displays.add(map("name", d.name, "manufacturer", d.manufacturer, "connection", d.connection, "width", d.width, "height", d.height,
                    "refreshHz", d.refreshHz, "nativeWidth", d.nativeWidth, "nativeHeight", d.nativeHeight, "diagonalInches", d.diagonalInches,
                    "year", d.year, "primary", d.primary, "bitsPerPixel", d.bitsPerPixel));
        }
        List<Object> networks = new ArrayList<>();
        for (Hardware.Network n : hw.networks) {
            if (!"Virtual".equals(n.kind) && n.description != null && !n.description.matches(".*#\\d+")) { // "#2" is the same card again
                networks.add(map("description", n.description, "kind", n.kind, "bitsPerSecond", n.bitsPerSecond));
            }
        }
        List<Object> devices = new ArrayList<>();
        Set<String> seen = new HashSet<>(List.of("System", "Graphics")); // the chipset's inner parts, and what "gpus" has
        for (Hardware.Device d : hw.devices) {
            if (!"USB".equals(d.bus) && d.name != null && !seen.contains(String.valueOf(d.category)) && seen.add(d.name)) {
                devices.add(map("bus", d.bus, "name", d.name, "vendor", d.vendor, "category", d.category));
            }
        }
        long total = 0;
        long free = 0;
        for (Hardware.Volume v : hw.volumes) {
            if (v.driveId != null) { // not network folders
                total += v.totalBytes;
                free += v.freeBytes;
            }
        }
        List<Object> slots = new ArrayList<>();
        for (Hardware.Slot s : hw.board.slots) {
            slots.add(map("name", s.name, "type", s.type, "inUse", s.inUse));
        }
        Hardware.Os os = hw.os;
        Hardware.Cpu cpu = hw.cpu;
        Hardware.Board board = hw.board;
        Hardware.Battery battery = hw.battery;
        return map(
                "client", map("name", "Specs", "version", About.VERSION),
                "os", map("name", os.name, "version", os.version, "build", os.build, "kernel", os.kernel, "architecture", os.architecture,
                        "desktop", os.desktop, "displayServer", os.displayServer, "firmwareMode", os.firmwareMode, "secureBoot", os.secureBoot,
                        "tpm", os.tpm, "hypervisor", os.hypervisor),
                "cpu", map("name", cpu.name, "vendor", cpu.vendor, "microarchitecture", cpu.microarchitecture, "socket", cpu.socket,
                        "packages", cpu.packages, "sockets", cpu.sockets, "cores", cpu.cores, "threads", cpu.threads, "performanceCores", cpu.performanceCores,
                        "efficiencyCores", cpu.efficiencyCores, "baseHz", cpu.baseHz, "maxHz", cpu.maxHz, "l1Bytes", cpu.cacheTotal(1),
                        "l2Bytes", cpu.cacheTotal(2), "l3Bytes", cpu.cacheTotal(3), "virtualization", cpu.virtualization,
                        "features", cpu.features),
                "gpus", gpus,
                "memory", map("totalBytes", hw.memory.totalBytes, "slots", hw.memory.slots, "maxCapacityBytes", hw.memory.maxCapacityBytes,
                        "errorCorrection", hw.memory.errorCorrection, "channels", hw.memory.channels, "modules", modules),
                "board", map("systemVendor", board.systemVendor, "systemModel", board.systemModel, "chassis", board.chassis, "vendor", board.vendor,
                        "model", board.model, "biosVendor", board.biosVendor, "biosVersion", board.biosVersion, "biosDate", board.biosDate, "slots", slots),
                "drives", drives,
                "storage", total == 0 ? null : map("totalBytes", total, "freeBytes", free),
                "displays", displays,
                "networks", networks,
                "battery", battery == null ? null : map("manufacturer", battery.manufacturer, "chemistry", battery.chemistry,
                        "healthPercent", battery.healthPercent(), "designWh", battery.designWh, "fullWh", battery.fullWh, "cycles", battery.cycles),
                "devices", devices);
    }

    private static void write(StringBuilder out, Object value) {
        if (value instanceof Map<?, ?> map) {
            String separator = "{";
            for (Map.Entry<?, ?> e : map.entrySet()) {
                out.append(separator);
                write(out, e.getKey());
                out.append(':');
                write(out, e.getValue());
                separator = ",";
            }
            out.append(map.isEmpty() ? "{}" : "}");
        } else if (value instanceof List<?> list) {
            String separator = "[";
            for (Object item : list) {
                out.append(separator);
                write(out, item);
                separator = ",";
            }
            out.append(list.isEmpty() ? "[]" : "]");
        } else if (value instanceof Double d && (d.isNaN() || d.isInfinite())) {
            out.append("null");
        } else if (value instanceof Number || value instanceof Boolean) {
            out.append(value);
        } else {
            out.append('"').append(escape(String.valueOf(value))).append('"');
        }
    }

    /** Makes text safe inside a JSON string. */
    static String escape(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                out.append('\\').append(c);
            } else if (c < ' ') {
                out.append(String.format("\\u%04x", (int) c));
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
