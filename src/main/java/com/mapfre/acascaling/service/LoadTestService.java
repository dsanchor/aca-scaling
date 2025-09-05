package com.mapfre.acascaling.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class LoadTestService {

    private static final Logger logger = LoggerFactory.getLogger(LoadTestService.class);

    private final Map<String, byte[]> memoryStore = new ConcurrentHashMap<>();
    private final ExecutorService cpuExecutorService = Executors.newCachedThreadPool();
    private final ScheduledExecutorService scheduledExecutorService = Executors.newScheduledThreadPool(4);

    private final AtomicBoolean cpuTestRunning = new AtomicBoolean(false);
    private final AtomicBoolean gradualMemoryRunning = new AtomicBoolean(false);
    private final AtomicInteger activeCpuThreads = new AtomicInteger(0);
    private final AtomicLong totalAllocatedBytes = new AtomicLong(0);

    /**
     * Allocate memory incrementally
     */
    public Map<String, Object> allocateMemory(int sizeKb) {
        try {
            String allocationId = UUID.randomUUID().toString().substring(0, 8);
            byte[] data = new byte[sizeKb * 1024];

            // Fill with random data to ensure actual memory allocation
            for (int i = 0; i < data.length; i++) {
                data[i] = (byte) (Math.random() * 256);
            }

            memoryStore.put(allocationId, data);
            totalAllocatedBytes.addAndGet(data.length);

            var memoryInfo = getMemoryInfo();

            logger.info("Allocated {} KB with ID: {}", sizeKb, allocationId);

            return Map.of(
                    "status", "success",
                    "allocationId", allocationId,
                    "allocatedKb", sizeKb,
                    "totalAllocations", memoryStore.size(),
                    "totalAllocatedMb", totalAllocatedBytes.get() / (1024 * 1024),
                    "memoryInfo", memoryInfo,
                    "timestamp", System.currentTimeMillis());

        } catch (OutOfMemoryError e) {
            logger.error("Out of memory when trying to allocate {} KB", sizeKb);
            return Map.of(
                    "status", "error",
                    "error", "OutOfMemoryError",
                    "message", "Cannot allocate " + sizeKb + " KB - insufficient memory",
                    "suggestion", "Try smaller allocation or clear existing allocations");
        }
    }

    /**
     * Start CPU stress test
     */
    public Map<String, Object> startCpuStressTest(int durationSeconds, int threads, int intensity) {
        if (cpuTestRunning.get()) {
            return Map.of(
                    "status", "error",
                    "error", "CPU test already running",
                    "activeCpuThreads", activeCpuThreads.get());
        }

        cpuTestRunning.set(true);
        int threadCount = threads > 0 ? threads : Runtime.getRuntime().availableProcessors();
        activeCpuThreads.set(threadCount);

        // Start CPU stress threads
        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            CompletableFuture.runAsync(() -> performCpuStress(durationSeconds, intensity, threadId),
                    cpuExecutorService);
        }

        // Schedule automatic stop
        scheduledExecutorService.schedule(() -> {
            cpuTestRunning.set(false);
            activeCpuThreads.set(0);
            logger.info("CPU stress test completed automatically after {} seconds", durationSeconds);
        }, durationSeconds, TimeUnit.SECONDS);

        logger.info("Started CPU stress test - {} threads, {} seconds, intensity {}",
                threadCount, durationSeconds, intensity);

        return Map.of(
                "status", "success",
                "message", "CPU stress test started",
                "durationSeconds", durationSeconds,
                "threads", threadCount,
                "intensity", intensity,
                "availableProcessors", Runtime.getRuntime().availableProcessors(),
                "timestamp", System.currentTimeMillis());
    }

    /**
     * Stop CPU stress test
     */
    public Map<String, Object> stopCpuStressTest() {
        boolean wasRunning = cpuTestRunning.getAndSet(false);
        int stoppedThreads = activeCpuThreads.getAndSet(0);

        logger.info("CPU stress test stopped - was running: {}, threads stopped: {}",
                wasRunning, stoppedThreads);

        return Map.of(
                "status", "success",
                "message", wasRunning ? "CPU stress test stopped" : "No CPU test was running",
                "stoppedThreads", stoppedThreads,
                "timestamp", System.currentTimeMillis());
    }

    /**
     * Clear memory allocations
     */
    public Map<String, Object> clearMemory(String allocationId) {
        if (allocationId != null && !allocationId.isEmpty()) {
            byte[] removed = memoryStore.remove(allocationId);
            if (removed != null) {
                totalAllocatedBytes.addAndGet(-removed.length);
                logger.info("Cleared memory allocation: {} ({} KB)", allocationId, removed.length / 1024);

                return Map.of(
                        "status", "success",
                        "message", "Memory allocation removed",
                        "allocationId", allocationId,
                        "freedKb", removed.length / 1024,
                        "remainingAllocations", memoryStore.size());
            } else {
                return Map.of(
                        "status", "error",
                        "error", "Allocation not found",
                        "allocationId", allocationId);
            }
        } else {
            int count = memoryStore.size();
            long freedBytes = totalAllocatedBytes.getAndSet(0);
            memoryStore.clear();

            // Suggest garbage collection
            System.gc();

            logger.info("Cleared all memory allocations - {} allocations, {} MB freed",
                    count, freedBytes / (1024 * 1024));

            return Map.of(
                    "status", "success",
                    "message", "All memory allocations cleared",
                    "clearedAllocations", count,
                    "freedMb", freedBytes / (1024 * 1024),
                    "timestamp", System.currentTimeMillis());
        }
    }

    /**
     * Get current system status
     */
    public Map<String, Object> getSystemStatus() {
        var memoryInfo = getMemoryInfo();
        var cpuInfo = getCpuInfo();

        return Map.of(
                "status", "success",
                "memoryAllocations", memoryStore.size(),
                "totalAllocatedMb", totalAllocatedBytes.get() / (1024 * 1024),
                "cpuTestRunning", cpuTestRunning.get(),
                "activeCpuThreads", activeCpuThreads.get(),
                "gradualMemoryRunning", gradualMemoryRunning.get(),
                "memoryInfo", memoryInfo,
                "cpuInfo", cpuInfo,
                "timestamp", System.currentTimeMillis());
    }

    /**
     * Run combined memory and CPU test
     */
    public Map<String, Object> runCombinedTest(int memoryKb, int cpuDurationSeconds,
            int cpuThreads, int cpuIntensity) {
        // Allocate memory first
        var memoryResult = allocateMemory(memoryKb);

        // Start CPU test if not already running
        Map<String, Object> cpuResult;
        if (!cpuTestRunning.get()) {
            cpuResult = startCpuStressTest(cpuDurationSeconds, cpuThreads, cpuIntensity);
        } else {
            cpuResult = Map.of(
                    "status", "warning",
                    "message", "CPU test already running - memory allocated only");
        }

        logger.info("Combined test started - Memory: {} KB, CPU: {} seconds",
                memoryKb, cpuDurationSeconds);

        return Map.of(
                "status", "success",
                "message", "Combined memory and CPU test initiated",
                "memoryResult", memoryResult,
                "cpuResult", cpuResult,
                "timestamp", System.currentTimeMillis());
    }

    /**
     * Start gradual memory allocation for autoscaling testing
     */
    public Map<String, Object> startGradualMemoryAllocation(int targetMb, int incrementMb,
            int intervalSeconds) {
        if (gradualMemoryRunning.get()) {
            return Map.of(
                    "status", "error",
                    "error", "Gradual memory allocation already running");
        }

        gradualMemoryRunning.set(true);

        scheduledExecutorService.scheduleAtFixedRate(() -> {
            if (!gradualMemoryRunning.get())
                return;

            long currentMb = totalAllocatedBytes.get() / (1024 * 1024);
            if (currentMb >= targetMb) {
                gradualMemoryRunning.set(false);
                logger.info("Gradual memory allocation completed - target {} MB reached", targetMb);
                return;
            }

            int toAllocate = Math.min(incrementMb, (int) (targetMb - currentMb));
            allocateMemory(toAllocate * 1024); // Convert to KB

        }, 0, intervalSeconds, TimeUnit.SECONDS);

        logger.info("Started gradual memory allocation - target: {} MB, increment: {} MB, interval: {} seconds",
                targetMb, incrementMb, intervalSeconds);

        return Map.of(
                "status", "success",
                "message", "Gradual memory allocation started",
                "targetMb", targetMb,
                "incrementMb", incrementMb,
                "intervalSeconds", intervalSeconds,
                "timestamp", System.currentTimeMillis());
    }

    /**
     * Stop gradual memory allocation
     */
    public Map<String, Object> stopGradualMemoryAllocation() {
        boolean wasRunning = gradualMemoryRunning.getAndSet(false);

        logger.info("Gradual memory allocation stopped - was running: {}", wasRunning);

        return Map.of(
                "status", "success",
                "message", wasRunning ? "Gradual memory allocation stopped" : "No gradual allocation was running",
                "timestamp", System.currentTimeMillis());
    }

    /**
     * Perform CPU intensive operations
     */
    private void performCpuStress(int durationSeconds, int intensity, int threadId) {
        long endTime = System.currentTimeMillis() + (durationSeconds * 1000L);
        double result = 0;
        int iterations = intensity * 1000; // Scale iterations based on intensity

        logger.debug("CPU stress thread {} started - intensity {}, duration {} seconds",
                threadId, intensity, durationSeconds);

        while (System.currentTimeMillis() < endTime && cpuTestRunning.get()) {
            for (int i = 0; i < iterations; i++) {
                // CPU intensive mathematical operations
                result += Math.sqrt(Math.random() * 1000);
                result += Math.sin(Math.random() * Math.PI);
                result += Math.cos(Math.random() * Math.PI);
                result += Math.log(Math.random() * 100 + 1);
                result += Math.pow(Math.random() * 10, 2);

                // Prime number calculation for additional CPU load
                if (i % 100 == 0) {
                    isPrime((int) (Math.random() * 10000) + 1000);
                }
            }

            // Small sleep to prevent complete CPU lock
            try {
                Thread.sleep(1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        activeCpuThreads.decrementAndGet();
        logger.debug("CPU stress thread {} completed", threadId);
    }

    /**
     * Check if number is prime (CPU intensive operation)
     */
    private boolean isPrime(int n) {
        if (n <= 1)
            return false;
        if (n <= 3)
            return true;
        if (n % 2 == 0 || n % 3 == 0)
            return false;

        for (int i = 5; i * i <= n; i += 6) {
            if (n % i == 0 || n % (i + 2) == 0)
                return false;
        }
        return true;
    }

    /**
     * Get memory information
     */
    private Map<String, Object> getMemoryInfo() {
        Runtime runtime = Runtime.getRuntime();
        long usedMemory = runtime.totalMemory() - runtime.freeMemory();
        long totalMemory = runtime.totalMemory();
        long maxMemory = runtime.maxMemory();

        return Map.of(
                "usedMb", usedMemory / (1024 * 1024),
                "totalMb", totalMemory / (1024 * 1024),
                "maxMb", maxMemory / (1024 * 1024),
                "usagePercentage", Math.round((double) usedMemory / totalMemory * 10000.0) / 100.0,
                "availableMb", (maxMemory - usedMemory) / (1024 * 1024));
    }

    /**
     * Get CPU information
     */
    private Map<String, Object> getCpuInfo() {
        return Map.of(
                "availableProcessors", Runtime.getRuntime().availableProcessors(),
                "activeThreads", Thread.activeCount(),
                "cpuTestRunning", cpuTestRunning.get(),
                "activeCpuThreads", activeCpuThreads.get());
    }
}
