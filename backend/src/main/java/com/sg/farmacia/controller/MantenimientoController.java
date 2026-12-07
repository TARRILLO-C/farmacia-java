package com.sg.farmacia.controller;

import com.sg.farmacia.dto.ApiResponse;
import com.sg.farmacia.maintenance.MantenimientoScheduler;
import com.sg.farmacia.maintenance.RegistroEjecucionJobs;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Administración de los jobs de mantenimiento (solo ADMIN, ver SecurityConfig).
 */
@RestController
@RequestMapping("/api/v1/mantenimiento")
@RequiredArgsConstructor
public class MantenimientoController {

    private final MantenimientoScheduler scheduler;
    private final RegistroEjecucionJobs registro;

    @GetMapping("/estado")
    public ResponseEntity<ApiResponse<Map<String, Object>>> estado() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("jobs", MantenimientoScheduler.jobsDisponibles());
        data.put("ultimasEjecuciones", registro.ultimasEjecuciones());
        return ResponseEntity.ok(ApiResponse.success(data, "Estado de los jobs de mantenimiento"));
    }

    @PostMapping("/jobs/{job}")
    public ResponseEntity<ApiResponse<RegistroEjecucionJobs.Ejecucion>> ejecutar(@PathVariable String job) {
        return ResponseEntity.ok(ApiResponse.success(scheduler.ejecutarManual(job), "Job ejecutado manualmente"));
    }
}
