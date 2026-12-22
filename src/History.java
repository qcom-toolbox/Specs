//History.java

import com.qcomtoolbox.specsapi.Live;
import com.qcomtoolbox.specsapi.Sensor;

import java.util.HashMap;
import java.util.Map;

/** Remembers recent readings for the graphs, and the lowest, highest and average of each since the app started. */
final class History {
    static final int LENGTH = 120;

    static final class Track {
        private final double[] ring = new double[LENGTH];
        private long count;
        private double sum;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        double last;

        private void add(double value) {
            ring[(int) (count++ % LENGTH)] = value;
            sum += value;
            min = Math.min(min, value);
            max = Math.max(max, value);
            last = value;
        }

        double average() {
            return sum / count;
        }

        /** Oldest first. */
        double[] series() {
            int size = (int) Math.min(count, LENGTH);
            double[] out = new double[size];
            for (int i = 0; i < size; i++) {
                out[i] = ring[(int) ((count - size + i) % LENGTH)];
            }
            return out;
        }
    }

    private static final Map<String, Track> tracks = new HashMap<>();
    private static final double[] EMPTY = {};

    private History() {
    }

    static void record(Live live) {
        put("cpu", live.cpuLoad);
        if (live.memoryUsed != null && live.memoryTotal != null && live.memoryTotal > 0) {
            put("memory", live.memoryUsed * 100.0 / live.memoryTotal);
        }
        for (Live.GpuLive gpu : live.gpus) {
            put("gpu " + gpu.id, gpu.load);
        }
        if (!live.drives.isEmpty()) {
            double read = 0;
            double written = 0;
            for (Live.DriveLive drive : live.drives) {
                read += drive.readBytesPerSecond;
                written += drive.writeBytesPerSecond;
            }
            put("read", read);
            put("written", written);
            put("storage", read + written);
        }
        for (Live.NetworkLive network : live.networks) {
            put("down " + network.id, network.downBytesPerSecond);
            put("up " + network.id, network.upBytesPerSecond);
        }
        if (live.battery != null) {
            put("battery", live.battery.percent);
        }
        for (Sensor sensor : live.sensors) {
            put(sensor.key(), sensor.value);
        }
    }

    private static void put(String key, Double value) {
        if (value != null && !value.isNaN() && !value.isInfinite()) {
            tracks.computeIfAbsent(key, k -> new Track()).add(value);
        }
    }

    /** Null until something was recorded under this key. */
    static Track track(String key) {
        return tracks.get(key);
    }

    static double[] series(String key) {
        Track track = tracks.get(key);
        return track == null ? EMPTY : track.series();
    }
}
