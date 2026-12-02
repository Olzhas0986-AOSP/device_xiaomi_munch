/*
 * Copyright (C) 2026 olzhas0986
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.perfoverlay;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Samples the counters shown by the performance overlay. */
final class PerfStats {

    // Frames the display pipeline presented during the last second
    private static final String FPS_NODE = "/sys/class/drm/sde-crtc-0/measured_fps";

    private static final String CPU_STAT = "/proc/stat";
    private static final String CPU_FREQ = "/sys/devices/system/cpu/cpu%d/cpufreq/scaling_cur_freq";
    // First core of every cluster (little, big, prime)
    static final int[] CPU_CLUSTERS = {0, 4, 7};

    private static final String GPU_BUSY = "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage";
    private static final String GPU_FREQ = "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq";
    private static final String GPU_TEMP = "/sys/class/kgsl/kgsl-3d0/temp";

    private static final String THERMAL_DIR = "/sys/class/thermal";
    private static final Pattern CPU_ZONE = Pattern.compile("cpu-\\d-\\d-usr");

    float fps = -1f;
    int cpuLoad = -1;
    final int[] cpuMhz = {-1, -1, -1};
    float cpuTemp = Float.NaN;
    int gpuLoad = -1;
    int gpuMhz = -1;
    float gpuTemp = Float.NaN;
    long ramUsedMb = -1;
    long ramTotalMb = -1;
    int batteryLevel = -1;

    private long mPrevTotal = -1;
    private long mPrevIdle = -1;
    private List<String> mCpuTempNodes;
    private final ActivityManager.MemoryInfo mMemInfo = new ActivityManager.MemoryInfo();

    void update(Context context) {
        fps = readFps();
        updateCpuLoad();
        for (int i = 0; i < CPU_CLUSTERS.length; i++) {
            long khz = readLong(String.format(CPU_FREQ, CPU_CLUSTERS[i]));
            cpuMhz[i] = khz < 0 ? -1 : (int) (khz / 1000);
        }
        cpuTemp = readCpuTemp();

        long busy = parseLeadingLong(readLine(GPU_BUSY));
        gpuLoad = (int) busy;
        long hz = readLong(GPU_FREQ);
        gpuMhz = hz < 0 ? -1 : (int) (hz / 1000000L);
        long milli = readLong(GPU_TEMP);
        gpuTemp = milli < 0 ? Float.NaN : milli / 1000f;

        ActivityManager am = context.getSystemService(ActivityManager.class);
        if (am != null) {
            am.getMemoryInfo(mMemInfo);
            ramTotalMb = mMemInfo.totalMem / (1024 * 1024);
            ramUsedMb = (mMemInfo.totalMem - mMemInfo.availMem) / (1024 * 1024);
        }

        Intent battery = context.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            batteryLevel = level < 0 || scale <= 0 ? -1 : level * 100 / scale;
        }
    }

    private float readFps() {
        String line = readLine(FPS_NODE);
        if (line == null || !line.startsWith("fps:")) {
            return -1f;
        }
        String[] parts = line.split("\\s+");
        if (parts.length < 2) {
            return -1f;
        }
        try {
            return Float.parseFloat(parts[1]);
        } catch (NumberFormatException e) {
            return -1f;
        }
    }

    private void updateCpuLoad() {
        String line = readLine(CPU_STAT);
        if (line == null || !line.startsWith("cpu ")) {
            cpuLoad = -1;
            return;
        }
        String[] f = line.trim().split("\\s+");
        if (f.length < 8) {
            cpuLoad = -1;
            return;
        }
        try {
            long total = 0;
            for (int i = 1; i < f.length && i <= 8; i++) {
                total += Long.parseLong(f[i]);
            }
            long idle = Long.parseLong(f[4]) + Long.parseLong(f[5]);
            if (mPrevTotal >= 0 && total > mPrevTotal) {
                long dTotal = total - mPrevTotal;
                long dIdle = idle - mPrevIdle;
                cpuLoad = (int) Math.max(0, Math.min(100, 100 * (dTotal - dIdle) / dTotal));
            }
            mPrevTotal = total;
            mPrevIdle = idle;
        } catch (NumberFormatException e) {
            cpuLoad = -1;
        }
    }

    private float readCpuTemp() {
        if (mCpuTempNodes == null) {
            mCpuTempNodes = new ArrayList<>();
            File[] zones = new File(THERMAL_DIR).listFiles();
            if (zones != null) {
                for (File zone : zones) {
                    if (!zone.getName().startsWith("thermal_zone")) {
                        continue;
                    }
                    String type = readLine(zone.getPath() + "/type");
                    if (type != null && CPU_ZONE.matcher(type.trim()).matches()) {
                        mCpuTempNodes.add(zone.getPath() + "/temp");
                    }
                }
            }
        }
        float max = Float.NaN;
        for (String node : mCpuTempNodes) {
            long milli = readLong(node);
            if (milli >= 0 && (Float.isNaN(max) || milli / 1000f > max)) {
                max = milli / 1000f;
            }
        }
        return max;
    }

    private static long readLong(String path) {
        return parseLeadingLong(readLine(path));
    }

    private static long parseLeadingLong(String line) {
        if (line == null) {
            return -1;
        }
        String s = line.trim();
        int end = 0;
        while (end < s.length() && Character.isDigit(s.charAt(end))) {
            end++;
        }
        if (end == 0) {
            return -1;
        }
        try {
            return Long.parseLong(s.substring(0, end));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String readLine(String path) {
        try (BufferedReader reader = new BufferedReader(new FileReader(path), 256)) {
            return reader.readLine();
        } catch (IOException e) {
            return null;
        }
    }
}
