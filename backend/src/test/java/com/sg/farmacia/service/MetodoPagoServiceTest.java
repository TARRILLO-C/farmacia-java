package com.sg.farmacia.service;

import com.sg.farmacia.dto.metodopago.MetodoPagoRequestDTO;
import com.sg.farmacia.dto.metodopago.MetodoPagoResponseDTO;
import com.sg.farmacia.exception.BadRequestException;
import com.sg.farmacia.model.MetodoPago;
import com.sg.farmacia.repository.MetodoPagoRepository;
import com.sg.farmacia.service.impl.MetodoPagoServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias de la gestión de métodos de pago y de cómo una venta elige su método.
 */
@ExtendWith(MockitoExtension.class)
class MetodoPagoServiceTest {

    @Mock private MetodoPagoRepository repo;
    @InjectMocks private MetodoPagoServiceImpl service;

    private MetodoPago efectivo;
    private MetodoPago tarjeta;
    private MetodoPago yape;

    @BeforeEach
    void setUp() {
        efectivo = MetodoPago.builder().id(1L).nombre("Efectivo").activo(true).build();
        tarjeta = MetodoPago.builder().id(2L).nombre("Tarjeta de Crédito/Débito").activo(true).build();
        yape = MetodoPago.builder().id(3L).nombre("Yape").activo(false).build();
    }

    @Test
    @DisplayName("MP-U01: crear guarda el nombre sin espacios sobrantes y la descripción")
    void crearNormalizaNombre() {
        when(repo.existsByNombreIgnoreCase("Billetera BIM")).thenReturn(false);
        when(repo.save(any(MetodoPago.class))).thenAnswer(inv -> {
            MetodoPago m = inv.getArgument(0);
            m.setId(10L);
            return m;
        });

        MetodoPagoResponseDTO res = service.crear(MetodoPagoRequestDTO.builder()
                .nombre("  Billetera   BIM ").descripcion(" Pago con celular ").build());

        assertEquals("Billetera BIM", res.getNombre());
        assertEquals("Pago con celular", res.getDescripcion());
        assertTrue(res.getActivo());
    }

    @Test
    @DisplayName("MP-U02: no se permiten nombres duplicados aunque cambien mayúsculas")
    void crearDuplicadoFalla() {
        when(repo.existsByNombreIgnoreCase("efectivo")).thenReturn(true);
        assertThrows(BadRequestException.class,
                () -> service.crear(MetodoPagoRequestDTO.builder().nombre("efectivo").build()));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("MP-U03: no se puede desactivar el último método de pago activo")
    void noDesactivaElUltimoActivo() {
        when(repo.findById(1L)).thenReturn(Optional.of(efectivo));
        when(repo.countByActivoTrue()).thenReturn(1L);
        assertThrows(BadRequestException.class, () -> service.eliminar(1L));
        assertTrue(efectivo.getActivo());
    }

    @Test
    @DisplayName("MP-U04: desactivar con otros métodos activos funciona")
    void desactivaSiHayOtros() {
        when(repo.findById(2L)).thenReturn(Optional.of(tarjeta));
        when(repo.countByActivoTrue()).thenReturn(2L);
        service.eliminar(2L);
        assertFalse(tarjeta.getActivo());
        verify(repo).save(tarjeta);
    }

    @Test
    @DisplayName("MP-U05: una venta con un método inactivo es rechazada")
    void ventaConMetodoInactivo() {
        when(repo.findById(3L)).thenReturn(Optional.of(yape));
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> MetodoPagoServiceImpl.resolver(repo, 3L, null));
        assertTrue(ex.getMessage().contains("inactivo"));
    }

    @Test
    @DisplayName("MP-U06: los códigos del POS (TARJETA, CONTADO) se asocian al método registrado")
    void resuelveCodigos() {
        when(repo.findByNombreIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(repo.findByActivoTrue()).thenReturn(List.of(efectivo, tarjeta));

        assertSame(tarjeta, MetodoPagoServiceImpl.resolver(repo, null, "TARJETA"));
        assertSame(efectivo, MetodoPagoServiceImpl.resolver(repo, null, "contado"));
        assertSame(tarjeta, MetodoPagoServiceImpl.resolver(repo, null, "tarjeta de credito/debito"));
    }

    @Test
    @DisplayName("MP-U07: un método desconocido ya no se crea al vuelo desde la venta")
    void metodoDesconocidoNoSeCrea() {
        when(repo.findByNombreIgnoreCase("BITCOIN")).thenReturn(Optional.empty());
        when(repo.findByActivoTrue()).thenReturn(List.of(efectivo, tarjeta));

        assertThrows(BadRequestException.class, () -> MetodoPagoServiceImpl.resolver(repo, null, "BITCOIN"));
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("MP-U08: sin método indicado se usa Efectivo; si está inactivo, el primer activo")
    void metodoPorDefecto() {
        when(repo.findByNombre("Efectivo")).thenReturn(Optional.of(efectivo));
        assertSame(efectivo, MetodoPagoServiceImpl.resolver(repo, null, null));

        efectivo.setActivo(false);
        when(repo.findByActivoTrue()).thenReturn(List.of(tarjeta));
        assertSame(tarjeta, MetodoPagoServiceImpl.resolver(repo, null, " "));
    }
}
