package com.sg.farmacia.maintenance;

import com.sg.farmacia.exception.ResourceNotFoundException;
import com.sg.farmacia.model.Caja;
import com.sg.farmacia.model.LoteInventario;
import com.sg.farmacia.repository.CajaRepository;
import com.sg.farmacia.repository.LoteInventarioRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

/**
 * Cron jobs de mantenimiento de la aplicación (Spring {@code @Scheduled}).
 * <p>
 * Las expresiones cron se configuran en application.properties ({@code app.mantenimiento.cron.*}) y se
 * evalúan en la zona horaria de Lima. Cada ejecución queda en el log (con su duración) y en
 * {@link RegistroEjecucionJobs}; los conteos se publican como métricas para el monitoreo.
 * <p>
 * Los respaldos de la base de datos NO se hacen aquí sino con los scripts de {@code scripts/}
 * (mysqldump programado con cron del sistema operativo o el Programador de tareas de Windows), para que
 * el backup funcione aunque la aplicación esté caída.
 */
@Slf4j
@Component
public class MantenimientoScheduler {

    public static final String JOB_RETIRAR_VENCIDOS = "retirar-lotes-vencidos";
    public static final String JOB_ALERTAS_INVENTARIO = "alertas-inventario";
    public static final String JOB_CAJAS_ABIERTAS = "verificar-cajas-abiertas";

    private final LoteInventarioRepository loteRepository;
    private final CajaRepository cajaRepository;
    private final RegistroEjecucionJobs registro;

    private final AtomicInteger lotesStockBajo = new AtomicInteger();
    private final AtomicInteger lotesPorVencer = new AtomicInteger();
    private final AtomicInteger cajasAbiertasProlongadas = new AtomicInteger();

    @Value("${app.mantenimiento.dias-alerta-vencimiento:30}")
    private int diasAlertaVencimiento = 30;

    @Value("${app.mantenimiento.horas-maximas-caja-abierta:16}")
    private int horasMaximasCajaAbierta = 16;

    public MantenimientoScheduler(LoteInventarioRepository loteRepository,
                                  CajaRepository cajaRepository,
                                  RegistroEjecucionJobs registro,
                                  MeterRegistry meterRegistry) {
        this.loteRepository = loteRepository;
        this.cajaRepository = cajaRepository;
        this.registro = registro;
        Gauge.builder("farmacia.inventario.lotes.stock_bajo", lotesStockBajo, AtomicInteger::get)
                .description("Lotes activos con stock en o por debajo del mínimo").register(meterRegistry);
        Gauge.builder("farmacia.inventario.lotes.por_vencer", lotesPorVencer, AtomicInteger::get)
                .description("Lotes que vencen dentro del umbral de alerta").register(meterRegistry);
        Gauge.builder("farmacia.caja.abiertas_prolongadas", cajasAbiertasProlongadas, AtomicInteger::get)
                .description("Cajas abiertas por más horas de las permitidas").register(meterRegistry);
    }

    /**
     * Diario 01:00 — retira de la venta (activo=false) los lotes vencidos para que el FEFO no los use.
     */
    @Scheduled(cron = "${app.mantenimiento.cron.retirar-lotes-vencidos:0 0 1 * * *}", zone = "America/Lima")
    @Transactional
    public void retirarLotesVencidos() {
        ejecutar(JOB_RETIRAR_VENCIDOS, () -> {
            List<LoteInventario> vencidos = loteRepository.findLotesVencidosActivos(LocalDate.now());
            int unidades = 0;
            for (LoteInventario lote : vencidos) {
                lote.setActivo(false);
                unidades += lote.getStockActual() != null ? lote.getStockActual() : 0;
                log.warn("Lote vencido retirado: {} ({}) venció {} con {} unidades",
                        lote.getCodigoLote(), lote.getProducto().getNombre(), lote.getFechaVencimiento(), lote.getStockActual());
            }
            loteRepository.saveAll(vencidos);
            return vencidos.size() + " lote(s) retirados, " + unidades + " unidad(es) para merma";
        });
    }

    /**
     * Diario 07:00 — alertas de stock bajo y lotes próximos a vencer (log + métricas).
     */
    @Scheduled(cron = "${app.mantenimiento.cron.alertas-inventario:0 0 7 * * *}", zone = "America/Lima")
    @Transactional(readOnly = true)
    public void generarAlertasInventario() {
        ejecutar(JOB_ALERTAS_INVENTARIO, () -> {
            List<LoteInventario> bajos = loteRepository.findLotesBajoStock();
            List<LoteInventario> porVencer = loteRepository.findLotesProximosAVencer(LocalDate.now().plusDays(diasAlertaVencimiento));
            lotesStockBajo.set(bajos.size());
            lotesPorVencer.set(porVencer.size());
            bajos.forEach(l -> log.warn("ALERTA stock bajo: {} lote {} -> {} unid. (mínimo {})",
                    l.getProducto().getNombre(), l.getCodigoLote(), l.getStockActual(), l.getStockMinimo()));
            porVencer.forEach(l -> log.warn("ALERTA por vencer: {} lote {} vence {}",
                    l.getProducto().getNombre(), l.getCodigoLote(), l.getFechaVencimiento()));
            return bajos.size() + " lote(s) con stock bajo, " + porVencer.size() + " por vencer en " + diasAlertaVencimiento + " días";
        });
    }

    /**
     * Cada hora — detecta cajas que quedaron abiertas demasiado tiempo (olvido de cierre/arqueo).
     */
    @Scheduled(cron = "${app.mantenimiento.cron.verificar-cajas:0 0 * * * *}", zone = "America/Lima")
    @Transactional(readOnly = true)
    public void verificarCajasAbiertas() {
        ejecutar(JOB_CAJAS_ABIERTAS, () -> {
            LocalDateTime limite = LocalDateTime.now().minusHours(horasMaximasCajaAbierta);
            List<Caja> prolongadas = cajaRepository.findCajasAbiertas().stream()
                    .filter(c -> c.getFechaApertura() != null && c.getFechaApertura().isBefore(limite))
                    .toList();
            cajasAbiertasProlongadas.set(prolongadas.size());
            prolongadas.forEach(c -> log.warn("ALERTA caja ID {} abierta desde {} (más de {} h sin cierre)",
                    c.getId(), c.getFechaApertura(), horasMaximasCajaAbierta));
            return prolongadas.size() + " caja(s) abiertas por más de " + horasMaximasCajaAbierta + " h";
        });
    }

    /**
     * Ejecución manual desde el endpoint de administración.
     */
    public RegistroEjecucionJobs.Ejecucion ejecutarManual(String job) {
        switch (job) {
            case JOB_RETIRAR_VENCIDOS -> retirarLotesVencidos();
            case JOB_ALERTAS_INVENTARIO -> generarAlertasInventario();
            case JOB_CAJAS_ABIERTAS -> verificarCajasAbiertas();
            default -> throw new ResourceNotFoundException("Job de mantenimiento no existe: " + job
                    + ". Disponibles: " + jobsDisponibles().keySet());
        }
        return registro.ultimasEjecuciones().get(job);
    }

    public static Map<String, String> jobsDisponibles() {
        Map<String, String> jobs = new LinkedHashMap<>();
        jobs.put(JOB_RETIRAR_VENCIDOS, "Diario 01:00 - desactiva lotes vencidos");
        jobs.put(JOB_ALERTAS_INVENTARIO, "Diario 07:00 - alertas de stock bajo y vencimientos");
        jobs.put(JOB_CAJAS_ABIERTAS, "Cada hora - cajas abiertas sin cierre");
        return jobs;
    }

    private void ejecutar(String job, Supplier<String> tarea) {
        LocalDateTime inicio = LocalDateTime.now();
        long t0 = System.nanoTime();
        try {
            String resultado = tarea.get();
            long ms = Duration.ofNanos(System.nanoTime() - t0).toMillis();
            log.info("[MANTENIMIENTO] Job '{}' OK en {} ms: {}", job, ms, resultado);
            registro.registrar(new RegistroEjecucionJobs.Ejecucion(job, inicio, ms, true, resultado));
        } catch (RuntimeException ex) {
            long ms = Duration.ofNanos(System.nanoTime() - t0).toMillis();
            log.error("[MANTENIMIENTO] Job '{}' FALLÓ en {} ms", job, ms, ex);
            registro.registrar(new RegistroEjecucionJobs.Ejecucion(job, inicio, ms, false, ex.getMessage()));
            throw ex;
        }
    }
}
