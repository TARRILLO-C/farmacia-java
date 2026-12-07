package com.sg.farmacia.service;

import com.sg.farmacia.dto.venta.DetalleItemDTO;
import com.sg.farmacia.dto.venta.VentaRequestDTO;
import com.sg.farmacia.dto.venta.VentaResponseDTO;
import com.sg.farmacia.exception.BadRequestException;
import com.sg.farmacia.exception.ResourceNotFoundException;
import com.sg.farmacia.model.*;
import com.sg.farmacia.repository.*;
import com.sg.farmacia.service.impl.VentaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de la anulación de ventas (RF-10 / Proceso 05) y de las reglas de lotes en la venta
 * (no vender lotes vencidos, el lote elegido debe pertenecer al producto).
 */
@ExtendWith(MockitoExtension.class)
class VentaAnulacionYLotesTest {

    @Mock private VentaRepository ventaRepository;
    @Mock private ProductoRepository productoRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private ReciboRepository reciboRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private MetodoPagoRepository metodoPagoRepository;
    @Mock private LoteInventarioRepository loteRepository;
    @Mock private FidelizacionCrmService fidelizacionService;
    @Mock private ConsultaDocumentoService consultaDocumentoService;
    @Mock private CajaRepository cajaRepository;
    @Mock private MovimientoCajaRepository movimientoCajaRepository;

    @InjectMocks
    private VentaServiceImpl ventaService;

    private Producto producto;
    private LoteInventario lote;
    private MetodoPago efectivo;
    private Usuario usuario;

    @BeforeEach
    void setUp() {
        producto = Producto.builder().id(1L).codigo("775001").nombre("Ibuprofeno 400mg")
                .precioBaseVenta(5.0).requiereReceta(false).activo(true).build();
        lote = LoteInventario.builder().id(10L).producto(producto).codigoLote("L-01")
                .stockActual(8).fechaVencimiento(LocalDate.now().plusMonths(3)).activo(true).build();
        efectivo = MetodoPago.builder().id(1L).nombre("Efectivo").activo(true).build();
        usuario = Usuario.builder().id(1L).username("admin").activo(true).build();
    }

    private Venta ventaCompletada(LocalDateTime fecha, int cantidad) {
        Venta venta = Venta.builder().id(50L).numeroVenta("VTA-2026-000050").fecha(fecha)
                .subtotal(25.0).impuesto(4.5).descuentoTotal(0.0).total(29.5)
                .estado("COMPLETADA").metodoPago(efectivo).usuario(usuario).detalles(new ArrayList<>()).build();
        venta.addDetalle(DetalleVenta.builder().lote(lote).cantidad(cantidad).precioUnitario(5.0).subtotal(25.0).build());
        return venta;
    }

    // ------------------------------------------------------------------ Anulación

    @Test
    @DisplayName("Anular una venta del día reincorpora el stock, la marca ANULADA y registra el egreso en caja")
    void anular_exito() {
        Venta venta = ventaCompletada(LocalDateTime.now().minusHours(1), 5);
        Caja caja = Caja.builder().id(3L).estado("ABIERTA").fechaApertura(LocalDateTime.now().minusHours(4))
                .totalVentasEfectivo(100.0).saldoEsperadoEfectivo(150.0).build();
        when(ventaRepository.findById(50L)).thenReturn(Optional.of(venta));
        when(cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA")).thenReturn(Optional.of(caja));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

        VentaResponseDTO resp = ventaService.anularVenta(50L, "Cliente devolvió el producto sellado");

        assertEquals("ANULADA", resp.getEstado());
        assertEquals(13, lote.getStockActual());                  // 8 + 5 reincorporadas
        assertEquals(70.5, caja.getTotalVentasEfectivo(), 0.001); // 100 - 29.5
        assertEquals(120.5, caja.getSaldoEsperadoEfectivo(), 0.001);
        assertTrue(venta.getObservaciones().contains("ANULADA: Cliente devolvió"));
        ArgumentCaptor<MovimientoCaja> mov = ArgumentCaptor.forClass(MovimientoCaja.class);
        verify(movimientoCajaRepository).save(mov.capture());
        assertEquals("ANULACION", mov.getValue().getTipo());
        assertEquals(29.5, mov.getValue().getMonto());
    }

    @Test
    @DisplayName("No se puede anular dos veces la misma venta")
    void anular_yaAnulada() {
        Venta venta = ventaCompletada(LocalDateTime.now(), 1);
        venta.setEstado("ANULADA");
        when(ventaRepository.findById(50L)).thenReturn(Optional.of(venta));

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> ventaService.anularVenta(50L, "Duplicado de prueba"));
        assertTrue(ex.getMessage().contains("ya se encuentra anulada"));
        verify(loteRepository, never()).save(any());
    }

    @Test
    @DisplayName("No se puede anular una venta de otro día fuera del turno")
    void anular_fueraDeTurno() {
        Venta venta = ventaCompletada(LocalDateTime.now().minusDays(3), 1);
        when(ventaRepository.findById(50L)).thenReturn(Optional.of(venta));
        when(cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA")).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class, () -> ventaService.anularVenta(50L, "Fuera de plazo"));
        assertEquals(8, lote.getStockActual());
    }

    @Test
    @DisplayName("El motivo de anulación es obligatorio")
    void anular_sinMotivo() {
        assertThrows(BadRequestException.class, () -> ventaService.anularVenta(50L, "  "));
        verifyNoInteractions(ventaRepository);
    }

    @Test
    @DisplayName("Anular una venta inexistente lanza 404")
    void anular_inexistente() {
        when(ventaRepository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> ventaService.anularVenta(99L, "No existe esta venta"));
    }

    // ------------------------------------------------------------------ Reglas de lotes en la venta

    private VentaRequestDTO ticket(Long loteId, int cantidad) {
        return VentaRequestDTO.builder().tipoComprobante("TICKET")
                .items(List.of(DetalleItemDTO.builder().productoId(1L).loteId(loteId).cantidad(cantidad).build()))
                .build();
    }

    @Test
    @DisplayName("FEFO ignora lotes vencidos aunque sigan activos")
    void venta_noUsaLotesVencidos() {
        LoteInventario vencido = LoteInventario.builder().id(11L).producto(producto).codigoLote("L-VENCIDO")
                .stockActual(50).fechaVencimiento(LocalDate.now().minusDays(1)).activo(true).build();
        when(usuarioRepository.findAll()).thenReturn(List.of(usuario));
        when(metodoPagoRepository.findByNombre("Efectivo")).thenReturn(Optional.of(efectivo));
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto));
        when(loteRepository.findByProductoIdAndActivoTrueOrderByFechaVencimientoAsc(1L))
                .thenReturn(List.of(vencido, lote));

        // Hay 58 unidades "activas", pero solo 8 vendibles: pedir 10 debe fallar
        BadRequestException ex = assertThrows(BadRequestException.class, () -> ventaService.procesarVenta(ticket(null, 10)));
        assertTrue(ex.getMessage().contains("Stock insuficiente"));
        assertEquals(50, vencido.getStockActual());
    }

    @Test
    @DisplayName("Elegir explícitamente un lote vencido es rechazado")
    void venta_loteEspecificoVencido() {
        LoteInventario vencido = LoteInventario.builder().id(11L).producto(producto).codigoLote("L-VENCIDO")
                .stockActual(50).fechaVencimiento(LocalDate.now().minusDays(1)).activo(true).build();
        when(usuarioRepository.findAll()).thenReturn(List.of(usuario));
        when(metodoPagoRepository.findByNombre("Efectivo")).thenReturn(Optional.of(efectivo));
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto));
        when(loteRepository.findById(11L)).thenReturn(Optional.of(vencido));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> ventaService.procesarVenta(ticket(11L, 1)));
        assertTrue(ex.getMessage().contains("vencido"));
    }

    @Test
    @DisplayName("Un lote de otro producto es rechazado")
    void venta_loteDeOtroProducto() {
        Producto otro = Producto.builder().id(2L).nombre("Amoxicilina").build();
        LoteInventario ajeno = LoteInventario.builder().id(12L).producto(otro).codigoLote("AMX-1")
                .stockActual(30).fechaVencimiento(LocalDate.now().plusYears(1)).activo(true).build();
        when(usuarioRepository.findAll()).thenReturn(List.of(usuario));
        when(metodoPagoRepository.findByNombre("Efectivo")).thenReturn(Optional.of(efectivo));
        when(productoRepository.findById(1L)).thenReturn(Optional.of(producto));
        when(loteRepository.findById(12L)).thenReturn(Optional.of(ajeno));

        BadRequestException ex = assertThrows(BadRequestException.class, () -> ventaService.procesarVenta(ticket(12L, 1)));
        assertTrue(ex.getMessage().contains("no pertenece"));
    }
}
