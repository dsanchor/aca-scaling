package com.mapfre.acascaling.controller;

import com.mapfre.acascaling.service.LoadTestService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/load-test")
@Validated
public class LoadTestController {

    private final LoadTestService loadTestService;

    @Autowired
    public LoadTestController(LoadTestService loadTestService) {
        this.loadTestService = loadTestService;
    }

    /**
     * Allocate memory incrementally
     * 
     * @param sizeKb Size in KB to allocate (1KB - 1GB)
     * @return Allocation details and current memory status
     */
    @PostMapping("/memory")
    public ResponseEntity<Map<String, Object>> allocateMemory(
            @RequestParam @Min(1) @Max(1048576) int sizeKb) {
        return ResponseEntity.ok(loadTestService.allocateMemory(sizeKb));
    }

    /**
     * Start CPU stress test
     * 
     * @param durationSeconds Duration of the test (1-300 seconds)
     * @param threads         Number of threads (0 = auto-detect)
     * @param intensity       CPU intensity level (1-10)
     * @return CPU test details
     */
    @PostMapping("/cpu")
    public ResponseEntity<Map<String, Object>> stressCpu(
            @RequestParam(defaultValue = "30") @Min(1) @Max(300) int durationSeconds,
            @RequestParam(defaultValue = "0") @Min(0) @Max(32) int threads,
            @RequestParam(defaultValue = "5") @Min(1) @Max(10) int intensity) {

        var result = loadTestService.startCpuStressTest(durationSeconds, threads, intensity);
        if (result.containsKey("error")) {
            return ResponseEntity.badRequest().body(result);
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Stop CPU stress test
     * 
     * @return Stop confirmation
     */
    @PostMapping("/cpu/stop")
    public ResponseEntity<Map<String, Object>> stopCpuTest() {
        return ResponseEntity.ok(loadTestService.stopCpuStressTest());
    }

    /**
     * Clear memory allocations
     * 
     * @param allocationId Specific allocation ID to clear (optional)
     * @return Cleanup details
     */
    @DeleteMapping("/memory")
    public ResponseEntity<Map<String, Object>> clearMemory(
            @RequestParam(required = false) String allocationId) {

        var result = loadTestService.clearMemory(allocationId);
        if (result.containsKey("error")) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(result);
    }

    /**
     * Get current system status and resource usage
     * 
     * @return System status details
     */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> getStatus() {
        return ResponseEntity.ok(loadTestService.getSystemStatus());
    }

    /**
     * Combined memory and CPU stress test
     * 
     * @param memoryKb           Memory to allocate in KB
     * @param cpuDurationSeconds CPU test duration
     * @param cpuThreads         Number of CPU threads
     * @param cpuIntensity       CPU intensity level
     * @return Combined test details
     */
    @PostMapping("/combined")
    public ResponseEntity<Map<String, Object>> combinedTest(
            @RequestParam @Min(1) @Max(1048576) int memoryKb,
            @RequestParam(defaultValue = "30") @Min(1) @Max(300) int cpuDurationSeconds,
            @RequestParam(defaultValue = "0") @Min(0) @Max(32) int cpuThreads,
            @RequestParam(defaultValue = "5") @Min(1) @Max(10) int cpuIntensity) {

        return ResponseEntity.ok(loadTestService.runCombinedTest(
                memoryKb, cpuDurationSeconds, cpuThreads, cpuIntensity));
    }

    /**
     * Gradual memory allocation for testing autoscaling thresholds
     * 
     * @param targetMb        Target memory in MB
     * @param incrementMb     Increment size in MB
     * @param intervalSeconds Interval between increments
     * @return Gradual allocation details
     */
    @PostMapping("/memory/gradual")
    public ResponseEntity<Map<String, Object>> gradualMemoryAllocation(
            @RequestParam @Min(1) @Max(4096) int targetMb,
            @RequestParam(defaultValue = "50") @Min(1) @Max(500) int incrementMb,
            @RequestParam(defaultValue = "10") @Min(1) @Max(60) int intervalSeconds) {

        return ResponseEntity.ok(loadTestService.startGradualMemoryAllocation(
                targetMb, incrementMb, intervalSeconds));
    }

    /**
     * Stop gradual memory allocation
     * 
     * @return Stop confirmation
     */
    @PostMapping("/memory/gradual/stop")
    public ResponseEntity<Map<String, Object>> stopGradualMemoryAllocation() {
        return ResponseEntity.ok(loadTestService.stopGradualMemoryAllocation());
    }
}
