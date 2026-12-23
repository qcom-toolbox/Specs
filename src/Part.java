//Part.java

import com.qcomtoolbox.specsapi.Hardware;
import com.qcomtoolbox.specsapi.Live;
import com.qcomtoolbox.specsapi.Report;

import javax.swing.*;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/** One row of the overview and the page behind it. */
final class Part {
    final String id;
    final String kind;
    final String name;
    final String facts;
    final Ui.Art art;
    /** Everything known about it. */
    final List<Report.Section> sections;
    /** The big live number, and the words under it. Either may give null. */
    Supplier<String> value = () -> null;
    Supplier<String> detail = () -> null;
    /** Key into {@link History} for the small graph, or null. */
    String graph;
    boolean rate;
    /** Live blocks at the top of its page. */
    Supplier<List<JComponent>> blocks = List::of;

    private Part(String id, String kind, String name, String facts, Ui.Art art, List<Report.Section> sections) {
        this.id = id;
        this.kind = kind;
        this.name = name;
        this.facts = facts;
        this.art = art;
        this.sections = sections;
    }

    static List<Part> all() {
        Hardware hw = Specs.hardware();
        Map<String, List<Report.Section>> topics = new LinkedHashMap<>();
        for (Report.Section section : Report.sections(hw)) {
            topics.computeIfAbsent(section.topic, k -> new ArrayList<>()).add(section);
        }
        List<Part> parts = new ArrayList<>();
        parts.add(system(hw, topics.getOrDefault("system", List.of())));
        parts.add(processor(hw, topics.getOrDefault("cpu", List.of())));
        List<Report.Section> gpuSections = topics.getOrDefault("gpu", List.of());
        for (int i = 0; i < hw.gpus.size(); i++) {
            parts.add(graphics(hw.gpus.get(i), i,
                    gpuSections.size() == hw.gpus.size() ? List.of(gpuSections.get(i)) : gpuSections));
        }
        parts.add(memory(hw, topics.getOrDefault("memory", List.of())));
        if (!hw.drives.isEmpty() || !hw.volumes.isEmpty()) {
            parts.add(storage(hw, topics.getOrDefault("storage", List.of())));
        }
        if (!hw.displays.isEmpty()) {
            parts.add(displays(hw, topics.getOrDefault("display", List.of())));
        }
        if (!hw.networks.isEmpty()) {
            parts.add(network(hw, topics.getOrDefault("network", List.of())));
        }
        if (topics.containsKey("board")) {
            parts.add(board(hw, topics.get("board")));
        }
        if (hw.battery != null) {
            parts.add(battery(hw, topics.getOrDefault("battery", List.of())));
        }
        if (topics.containsKey("device")) {
            parts.add(devices(hw, topics.get("device")));
        }
        return parts;
    }

    private static String or(String s, String fallback) {
        return s == null ? fallback : s;
    }

    private static Part system(Hardware hw, List<Report.Section> sections) {
        Hardware.Os os = hw.os;
        Part p = new Part("system", "System", or(os.name, Specs.getOperatingSystemName()),
                Ui.dots(os.version == null ? null : "Version " + os.version, os.architecture, os.firmwareMode, os.hypervisor),
                Ui.Art.of(InfoPanel.getOsIcon(), Glyph.BOARD), sections);
        p.value = () -> uptime(Specs.live().uptimeSeconds);
        p.detail = () -> "since last start";
        p.blocks = () -> List.of(new Ui.Stats(List.of(
                new Ui.Stat("Running for", () -> Report.duration(Specs.live().uptimeSeconds)),
                new Ui.Stat("Programs", () -> number(Specs.live().processes)),
                new Ui.Stat("Threads", () -> number(Specs.live().threads)))));
        return p;
    }

    private static String number(Integer n) {
        return n == null ? null : String.format(Locale.ENGLISH, "%,d", n);
    }

    /** The largest unit only: "3 days". */
    private static String uptime(Long seconds) {
        if (seconds == null) {
            return null;
        }
        return seconds >= 86400 ? Ui.count((int) (seconds / 86400), "day", "days")
                : seconds >= 3600 ? Ui.count((int) (seconds / 3600), "hour", "hours")
                : Ui.count((int) (seconds / 60), "minute", "minutes");
    }

    private static Part processor(Hardware hw, List<Report.Section> sections) {
        Hardware.Cpu cpu = hw.cpu;
        String cores = cpu.cores == null ? null : cpu.performanceCores != null && cpu.efficiencyCores != null
                ? cpu.performanceCores + " fast + " + cpu.efficiencyCores + " efficient cores" : Ui.count(cpu.cores, "core", "cores");
        Part p = new Part("cpu", "Processor", Specs.getCpuName(),
                Ui.dots(cores, cpu.threads == null ? null : Ui.count(cpu.threads, "thread", "threads"),
                        cpu.maxHz == null ? null : "up to " + Report.hertz(cpu.maxHz)),
                Ui.Art.of(InfoPanel.getCpuIcon(or(cpu.vendor, "") + " " + or(cpu.name, "")), Glyph.CPU), sections);
        p.value = () -> Ui.percent(Specs.live().cpuLoad);
        p.detail = () -> Ui.dots(Report.hertz(Specs.live().cpuHz), Ui.celsius(Specs.live().cpuTemperature));
        p.graph = "cpu";
        p.blocks = () -> {
            List<JComponent> blocks = new ArrayList<>(List.of(
                    new Ui.Stats(List.of(
                            new Ui.Stat("Clock", () -> Report.hertz(Specs.live().cpuHz)),
                            new Ui.Stat("Temperature", () -> Ui.celsius(Specs.live().cpuTemperature)),
                            new Ui.Stat("Power", () -> Ui.watts(Specs.live().cpuWatts)),
                            new Ui.Stat("Highest load", () -> highest("cpu")),
                            new Ui.Stat("Average load", () -> average("cpu")))),
                    new Ui.Graph("Load", false, new Ui.Line("Load", "cpu"))));
            if (Specs.live().threadLoads.length > 1) {
                blocks.add(new Ui.Threads());
            }
            return blocks;
        };
        return p;
    }

    private static String highest(String key) {
        History.Track t = History.track(key);
        return t == null ? null : Ui.percent(t.max);
    }

    private static String average(String key) {
        History.Track t = History.track(key);
        return t == null ? null : Ui.percent(t.average());
    }

    private static Part graphics(Hardware.Gpu gpu, int index, List<Report.Section> sections) {
        String memory = gpu.sharedMemory() ? "Shares system memory" : gpu.vramBytes == null ? null : gigabytes(gpu.vramBytes) + " " + (gpu.memoryType == null ? "memory" : gpu.memoryType);
        Part p = new Part("gpu" + index, "Graphics", or(gpu.name, "Graphics"),
                Ui.dots(memory, gpu.architecture, gpu.driverVersion == null ? null : "Driver " + gpu.driverVersion),
                Ui.Art.of(InfoPanel.getGpuIcon(or(gpu.vendor, "") + " " + or(gpu.name, "")), Glyph.GPU), sections);
        // A fresh Live object arrives with every reading, so look the card up each time.
        Supplier<Live.GpuLive> now = () -> {
            Live.GpuLive found = Specs.live().gpu(gpu.id);
            return found == null ? new Live.GpuLive() : found;
        };
        String key = "gpu " + gpu.id;
        p.value = () -> Ui.percent(now.get().load);
        p.detail = () -> Ui.dots(Report.hertz(now.get().coreHz), Ui.celsius(now.get().temperature));
        p.graph = key;
        p.blocks = () -> {
            List<JComponent> blocks = new ArrayList<>(List.of(
                    new Ui.Stats(List.of(
                            new Ui.Stat("Temperature", () -> Ui.celsius(now.get().temperature)),
                            new Ui.Stat("Power", () -> Ui.watts(now.get().watts)),
                            new Ui.Stat("Core clock", () -> Report.hertz(now.get().coreHz)),
                            new Ui.Stat("Memory clock", () -> Report.hertz(now.get().memoryHz)),
                            new Ui.Stat("Fan", () -> now.get().fanRpm != null ? Math.round(now.get().fanRpm) + " RPM"
                                    : Ui.percent(now.get().fanPercent))))));
            if (now.get().load != null) {
                blocks.add(new Ui.Graph("Load", false, new Ui.Line("Load", key)));
            }
            if (now.get().memoryUsed != null && gpu.vramBytes != null && gpu.vramBytes > 0) {
                blocks.add(new Ui.Bars("Graphics memory", List.of(new Ui.Bar("In use",
                        () -> Report.bytes(now.get().memoryUsed) + " of " + Report.bytes(gpu.vramBytes),
                        () -> now.get().memoryUsed == null ? null : now.get().memoryUsed * 100.0 / gpu.vramBytes))));
            }
            return blocks;
        };
        return p;
    }

    /** "15.9 GB" is sold as 16 GB; anything within 4 % of a whole number is shown as that number. */
    private static String gigabytes(long bytes) {
        double gb = bytes / (double) (1 << 30);
        long whole = Math.round(gb);
        return whole > 0 && Math.abs(gb - whole) / whole < 0.04 ? whole + " GB" : Report.bytes(bytes);
    }

    private static Part memory(Hardware hw, List<Report.Section> sections) {
        List<Hardware.Module> modules = hw.memory.modules;
        long fitted = modules.stream().mapToLong(m -> m.bytes == null ? 0 : m.bytes).sum();
        Long total = fitted > 0 ? Long.valueOf(fitted) : hw.memory.totalBytes;
        String type = known(Specs.getDdrVersion());
        String sizes = modules.stream().filter(m -> m.bytes != null)
                .collect(Collectors.groupingBy(m -> m.bytes, LinkedHashMap::new, Collectors.counting())).entrySet().stream()
                .map(e -> e.getValue() + " \u00D7 " + gigabytes(e.getKey())).collect(Collectors.joining(" + "));
        String makers = modules.stream().map(m -> m.manufacturer).filter(java.util.Objects::nonNull).distinct()
                .collect(Collectors.joining(", "));
        Part p = new Part("memory", "Memory", (total == null ? "Memory" : gigabytes(total)) + (type == null ? "" : " " + type),
                Ui.dots(sizes, known(Specs.getRamSpeed()), makers), Ui.Art.maker(Glyph.MEMORY, modules.isEmpty() ? null : modules.get(0).manufacturer), sections);
        p.value = () -> percentUsed();
        p.detail = () -> Specs.live().memoryUsed == null ? null : Report.bytes(Specs.live().memoryUsed) + " in use";
        p.graph = "memory";
        p.blocks = () -> List.of(
                new Ui.Stats(List.of(
                        new Ui.Stat("In use", () -> Report.bytes(Specs.live().memoryUsed)),
                        new Ui.Stat("Available", () -> Report.bytes(Specs.live().memoryAvailable)),
                        new Ui.Stat("Cached", () -> Report.bytes(Specs.live().memoryCached)),
                        new Ui.Stat("Swap in use", () -> Report.bytes(Specs.live().swapUsed)))),
                new Ui.Graph("Memory in use", false, new Ui.Line("In use", "memory")));
        return p;
    }

    private static String known(String s) {
        return Specs.UNKNOWN.equals(s) ? null : s;
    }

    private static String percentUsed() {
        Live live = Specs.live();
        return live.memoryUsed == null || live.memoryTotal == null ? null
                : Ui.percent(live.memoryUsed * 100.0 / live.memoryTotal);
    }

    private static Part storage(Hardware hw, List<Report.Section> sections) {
        List<Hardware.Drive> drives = hw.drives;
        long total = drives.stream().mapToLong(d -> d.bytes == null ? 0 : d.bytes).sum();
        long free = hw.volumes.stream().mapToLong(v -> v.freeBytes).sum();
        String name = drives.size() == 1 ? or(drives.get(0).model, "Drive")
                : drives.isEmpty() ? Ui.count(hw.volumes.size(), "volume", "volumes")
                : drives.size() + " drives, " + Report.driveBytes(total);
        String kinds = drives.stream().map(d -> Ui.dots(d.bus, d.kind).replace(" \u00B7 ", " ")).filter(s -> !s.isEmpty())
                .collect(Collectors.groupingBy(s -> s, LinkedHashMap::new, Collectors.counting())).entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> (e.getValue() == 1 ? "" : e.getValue() + " ") + e.getKey()).collect(Collectors.joining(", "));
        Part p = new Part("storage", "Storage", name,
                Ui.dots(drives.size() == 1 && total > 0 ? Report.driveBytes(total) : null, kinds,
                        hw.volumes.isEmpty() ? null : Report.bytes(free) + " free"),
                drives.size() == 1 ? Ui.Art.maker(Glyph.STORAGE, drives.get(0).model) : new Ui.Art(null, Glyph.STORAGE), sections);
        p.value = () -> History.track("storage") == null ? null : Report.rate(History.track("storage").last);
        p.detail = () -> "reading and writing";
        p.graph = "storage";
        p.rate = true;
        p.blocks = () -> {
            List<JComponent> blocks = new ArrayList<>();
            if (!hw.volumes.isEmpty()) {
                blocks.add(new Ui.Bars("Space", hw.volumes.stream().map(v -> new Ui.Bar(
                        v.mount + (v.label == null ? "" : "  " + v.label),
                        () -> Report.bytes(v.freeBytes) + " free of " + Report.bytes(v.totalBytes),
                        () -> v.totalBytes == 0 ? null : (v.totalBytes - v.freeBytes) * 100.0 / v.totalBytes)).toList()));
            }
            if (!Specs.live().drives.isEmpty()) {
                blocks.add(new Ui.Graph("Activity", true, new Ui.Line("Reading", "read"), new Ui.Line("Writing", "written")));
            }
            return blocks;
        };
        return p;
    }

    private static Part displays(Hardware hw, List<Report.Section> sections) {
        List<Hardware.Display> all = hw.displays;
        String names = all.stream().map(d -> or(d.name, "Display")).collect(Collectors.joining(", "));
        Hardware.Display first = all.stream().filter(d -> Boolean.TRUE.equals(d.primary)).findFirst().orElse(all.get(0));
        Integer width = first.width != null ? first.width : first.nativeWidth;
        Integer height = first.width != null ? first.height : first.nativeHeight;
        String shape = Ui.dots(width == null ? null : width + " \u00D7 " + height,
                first.refreshHz == null ? null : Math.round(first.refreshHz) + " Hz",
                first.diagonalInches == null ? null : Math.round(first.diagonalInches) + "\u2033");
        return new Part("display", all.size() == 1 ? "Display" : "Displays", names,
                all.size() == 1 ? shape : Ui.dots("Main: " + shape, Ui.count(all.size() - 1, "more", "more")),
                Ui.Art.maker(Glyph.DISPLAY, first.manufacturer, first.name), sections);
    }

    private static Part network(Hardware hw, List<Report.Section> sections) {
        Hardware.Network main = Specs.mainNetwork();
        List<Report.Section> ordered = new ArrayList<>(sections);
        ordered.sort(Comparator.comparingInt(s -> hw.networks.stream().filter(n -> s.title.equals(n.name)).mapToInt(n ->
                n == main ? 0 : (Boolean.TRUE.equals(n.connected) ? 1 : 3) + ("Virtual".equals(n.kind) ? 1 : 0)).min().orElse(9)));
        Part p = new Part("network", "Network", main == null ? "Not connected" : or(main.description, or(main.name, "Network")),
                main == null ? Ui.count(hw.networks.size(), "adapter", "adapters")
                        : Ui.dots(main.kind, Report.bits(main.bitsPerSecond)), main == null ? new Ui.Art(null, Glyph.NETWORK) : Ui.Art.maker(Glyph.NETWORK, main.description), ordered);
        if (main != null) {
            String down = "down " + main.id;
            String up = "up " + main.id;
            p.value = () -> History.track(down) == null ? null : Report.rate(History.track(down).last);
            p.detail = () -> History.track(up) == null ? null : Report.rate(History.track(up).last) + " sent";
            p.graph = down;
            p.rate = true;
            p.blocks = () -> List.of(new Ui.Graph("Traffic", true, new Ui.Line("Received", down), new Ui.Line("Sent", up)));
        }
        return p;
    }

    private static Part board(Hardware hw, List<Report.Section> sections) {
        Hardware.Board b = hw.board;
        return new Part("board", "Motherboard", or(b.model, or(b.systemModel, "Motherboard")),
                Ui.dots(b.vendor != null ? b.vendor : b.systemVendor, b.biosVersion == null ? null : "BIOS " + b.biosVersion, b.biosDate),
                Ui.Art.maker(Glyph.BOARD, b.systemVendor, b.systemModel, b.vendor), sections);
    }

    private static Part battery(Hardware hw, List<Report.Section> sections) {
        Hardware.Battery b = hw.battery;
        Part p = new Part("battery", "Battery", or(b.name, "Battery"),
                Ui.dots(b.healthPercent() == null ? null : b.healthPercent() + "% of its original capacity",
                        b.cycles == null ? null : Ui.count(b.cycles, "charge cycle", "charge cycles")),
                new Ui.Art(null, Glyph.BATTERY), sections);
        Supplier<Live.BatteryLive> now = () -> Specs.live().battery == null ? new Live.BatteryLive() : Specs.live().battery;
        p.value = () -> Ui.percent(now.get().percent);
        p.detail = () -> Boolean.TRUE.equals(now.get().charging) ? "charging"
                : Boolean.TRUE.equals(now.get().pluggedIn) ? "plugged in"
                : now.get().secondsLeft == null ? "on battery" : Report.duration(now.get().secondsLeft) + " left";
        p.graph = "battery";
        p.blocks = () -> List.of(
                new Ui.Stats(List.of(
                        new Ui.Stat("Charge", () -> Ui.percent(now.get().percent)),
                        new Ui.Stat("Power", () -> Ui.watts(now.get().watts)),
                        new Ui.Stat("Voltage", () -> now.get().volts == null ? null : Report.number(now.get().volts, 2) + " V"),
                        new Ui.Stat("Time left", () -> Report.duration(now.get().secondsLeft)))),
                new Ui.Graph("Charge", false, new Ui.Line("Charge", "battery")));
        return p;
    }

    private static Part devices(Hardware hw, List<Report.Section> sections) {
        List<Hardware.Device> real = hw.devices.stream().filter(d -> !"System".equals(d.category)).toList();
        String facts = real.stream().filter(d -> d.category != null)
                .collect(Collectors.groupingBy(d -> d.category.toLowerCase(Locale.ENGLISH), Collectors.counting())).entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(3)
                .map(e -> e.getValue() + " " + (e.getKey().startsWith("usb") ? e.getKey().replace("usb", "USB") : e.getKey()))
                .collect(Collectors.joining(", "));
        return new Part("device", "Everything else", Ui.count(real.size(), "device", "devices"),
                facts, new Ui.Art(null, Glyph.DEVICE), sections);
    }
}
