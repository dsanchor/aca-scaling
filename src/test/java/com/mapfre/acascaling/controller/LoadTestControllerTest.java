package com.mapfre.acascaling.controller;

import com.mapfre.acascaling.service.LoadTestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(LoadTestController.class)
class LoadTestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LoadTestService loadTestService;

    @Test
    void allocateMemory_ShouldReturnSuccess() throws Exception {
        when(loadTestService.allocateMemory(anyInt()))
                .thenReturn(Map.of("status", "success", "allocatedKb", 1024));

        mockMvc.perform(post("/api/v1/load-test/memory")
                .param("sizeKb", "1024"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));
    }

    @Test
    void getStatus_ShouldReturnSystemStatus() throws Exception {
        when(loadTestService.getSystemStatus())
                .thenReturn(Map.of("status", "success", "memoryAllocations", 0));

        mockMvc.perform(get("/api/v1/load-test/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"));
    }
}
