package com.sg.farmacia.maintenance;

import com.sg.farmacia.exception.ResourceNotFoundException;
import com.sg.farmacia.model.Caja;
import com.sg.farmacia.model.LoteInventario;
import com.sg.farmacia.model.Producto;
import com.sg.farmacia.repository.CajaRepository;
import com.sg.farmacia.repository.LoteInventarioRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MantenimientoSchedulerTest {

    private LoteInventarioRepository loteRepository;
    private CajaRepository cajaRepository;
    private RegistroEjecucionJobs registro;
    private SimpleMeterRegistry meterRegistry;
    private MantenimientoScheduler scheduler;
    private Producto producto;

    @BeforeEach
    void setUp() {
        loteRepository = mock(LoteInventarioRepository.class);
        cajaRepository = mock(CajaRepository.class);
        registro = new RegistroEjecucionJobs();
        meterRegistry = new SimpleMeterRegistry();
        scheduler = new MantenimientoScheduler(loteRepository, cajaRepository, registro, meterRegistry);
        producto = Producto.builder().id(1L).nombre("Amoxicilina 500mg").build();
    }

    @Test
    @DisplayName("Retira (desactiva) los lotes vencidos y registra la ejecución")
    void retirarLotesVencidos() {
        LoteInventario vencido = LoteInventario.builder().id(1L).producto(producto).codigoLote("V-1")
                .fechaVencimiento(LocalDate.now().minusDays(2)).stockActual(12).activo(true).build();
        when(loteRepository.findLotesVencidosActivos(any())).thenReturn(List.of(vencido));

        scheduler.retirarLotesVencidos();

        assertFalse(vencido.getActivo());
        verify(loteRepository).saveAll(List.of(vencido));
        RegistroEjecucionJobs.Ejecucion e = registro.ultimasEjecuciones().get(MantenimientoScheduler.JOB_RETIRAR_VENCIDOS);
        assertTrue(e.exitoso());
        assertTrue(e.resultado().startsWith("1 lote(s) retirados, 12 unidad(es)"));
    }

    @Test
    @DisplayName("Las alertas de inventario actualizan las métricas (gauges)")
    void alertasActualizanMetricas() {
        LoteInventario bajo = LoteInventario.builder().producto(producto).codigoLote("B-1").stockActual(2).stockMinimo(5).build();
        when(loteRepository.findLotesBajoStock()).thenReturn(List.of(bajo));
        when(loteRepository.findLotesProximosAVencer(any())).thenReturn(List.of(bajo, bajo));

        scheduler.generarAlertasInventario();

        assertEquals(1.0, meterRegistry.get("farmacia.inventario.lotes.stock_bajo").gauge().value());
        assertEquals(2.0, meterRegistry.get("farmacia.inventario.lotes.por_vencer").gauge().value());
    }

    @Test
    @DisplayName("Detecta cajas abiertas por más horas de las permitidas")
    void detectaCajasProlongadas() {
        Caja vieja = Caja.builder().id(1L).estado("ABIERTA").fechaApertura(LocalDateTime.now().minusHours(20)).build();
        Caja reciente = Caja.builder().id(2L).estado("ABIERTA").fechaApertura(LocalDateTime.now().minusHours(2)).build();
        when(cajaRepository.findCajasAbiertas()).thenReturn(List.of(vieja, reciente));

        scheduler.verificarCajasAbiertas();

        assertEquals(1.0, meterRegistry.get("farmacia.caja.abiertas_prolongadas").gauge().value());
    }

    @Test
    @DisplayName("Un fallo del job queda registrado como no exitoso")
    void falloQuedaRegistrado() {
        when(loteRepository.findLotesVencidosActivos(any())).thenThrow(new IllegalStateException("BD caída"));

        assertThrows(IllegalStateException.class, () -> scheduler.retirarLotesVencidos());
        assertFalse(registro.ultimasEjecuciones().get(MantenimientoScheduler.JOB_RETIRAR_VENCIDOS).exitoso());
    }

    @Test
    @DisplayName("Ejecutar manualmente un job inexistente lanza 404")
    void jobInexistente() {
        assertThrows(ResourceNotFoundException.class, () -> scheduler.ejecutarManual("borrar-todo"));
    }
}
