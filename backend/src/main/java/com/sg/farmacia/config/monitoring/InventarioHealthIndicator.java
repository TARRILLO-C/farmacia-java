package com.sg.farmacia.config.monitoring;

import com.sg.farmacia.repository.LoteInventarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Health check de negocio, visible en {@code /actuator/health} (componente "inventario").
 * <p>
 * Comprueba que el módulo de inventario responde y reporta alertas operativas: lotes vencidos aún
 * activos, lotes con stock bajo y lotes por vencer en 30 días. Las alertas no tumban el estado (sigue UP)
 * para no sacar de servicio la aplicación por un tema de negocio, pero quedan visibles para el monitoreo.
 */
@Component("inventario")
@RequiredArgsConstructor
public class InventarioHealthIndicator implements HealthIndicator {

    private final LoteInventarioRepository loteRepository;

    @Override
    public Health health() {
        try {
            LocalDate hoy = LocalDate.now();
            int vencidos = loteRepository.findLotesVencidosActivos(hoy).size();
            int stockBajo = loteRepository.findLotesBajoStock().size();
            int porVencer = loteRepository.findLotesProximosAVencer(hoy.plusDays(30)).size() - vencidos;
            return Health.up()
                    .withDetail("lotesVencidosActivos", vencidos)
                    .withDetail("lotesStockBajo", stockBajo)
                    .withDetail("lotesPorVencer30Dias", Math.max(0, porVencer))
                    .withDetail("requiereAtencion", vencidos > 0 || stockBajo > 0)
                    .build();
        } catch (Exception ex) {
            return Health.down().withDetail("error", ex.getClass().getSimpleName()).build();
        }
    }
}
