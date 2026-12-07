package com.sg.farmacia.maintenance;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Guarda el resultado de la última ejecución de cada job de mantenimiento
 * (se consulta en GET /api/v1/mantenimiento/estado).
 */
@Component
public class RegistroEjecucionJobs {

    public record Ejecucion(String job, LocalDateTime inicio, long duracionMs, boolean exitoso, String resultado) {
    }

    private final Map<String, Ejecucion> ultimas = new ConcurrentHashMap<>();

    public void registrar(Ejecucion ejecucion) {
        ultimas.put(ejecucion.job(), ejecucion);
    }

    public Map<String, Ejecucion> ultimasEjecuciones() {
        return Collections.unmodifiableMap(new TreeMap<>(ultimas));
    }
}
