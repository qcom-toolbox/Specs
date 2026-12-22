//SpecsTab.java

import javax.swing.*;
import java.util.List;
import java.util.function.Supplier;

/** The four boxes of the classic view. */
record SpecsTab(String title, Supplier<String> text, Supplier<ImageIcon> icon) {

    static final List<SpecsTab> ALL = List.of(
            new SpecsTab("Operating System", () -> "Operating System : " + Specs.getOperatingSystemName()
                    + "\nVersion " + Specs.getOperatingSystemVersion(), InfoPanel::getOsIcon),
            new SpecsTab("CPU", () -> "CPU : " + Specs.getCpuFullName()
                    + "\nCores : " + Specs.getCpuCores()
                    + "\nThreads : " + Specs.getCpuThreads(), () -> InfoPanel.getCpuIcon(Specs.getCpuName())),
            new SpecsTab("GPU", () -> "GPU : " + Specs.getGpuName()
                    + "\nVram : " + ("0".equals(Specs.getGpuVram()) ? "Shared" : Specs.getGpuVram() + " MB"),
                    () -> InfoPanel.getGpuIcon(Specs.getGpuName())),
            new SpecsTab("RAM", () -> "RAM (Total) : " + Specs.getRamSize() + " MB"
                    + "\nRAM (Used) : " + Specs.getRamUsed() + " MB"
                    + "\nRAM (Free) : " + Specs.getRamFree() + " MB", InfoPanel::getRamIcon));
}
