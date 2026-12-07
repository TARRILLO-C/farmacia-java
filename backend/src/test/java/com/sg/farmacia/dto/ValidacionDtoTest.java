package com.sg.farmacia.dto;

import com.sg.farmacia.dto.caja.MovimientoCajaRequestDTO;
import com.sg.farmacia.dto.cliente.ClienteRequestDTO;
import com.sg.farmacia.dto.empleado.EmpleadoRequestDTO;
import com.sg.farmacia.dto.producto.ProductoRequestDTO;
import com.sg.farmacia.dto.proveedor.ProveedorRequestDTO;
import com.sg.farmacia.dto.usuario.UsuarioRequestDTO;
import com.sg.farmacia.dto.venta.DetalleItemDTO;
import com.sg.farmacia.dto.venta.VentaRequestDTO;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas unitarias de las reglas de Bean Validation de los DTO de entrada
 * (técnica de caja negra: particiones de equivalencia y valores límite).
 */
class ValidacionDtoTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    private static <T> Set<String> camposConError(Set<ConstraintViolation<T>> violaciones) {
        return violaciones.stream().map(v -> v.getPropertyPath().toString()).collect(Collectors.toSet());
    }

    private ProductoRequestDTO productoValido() {
        return ProductoRequestDTO.builder()
                .codigoBarras("7750123450012").nombre("Paracetamol 500mg").precioVenta(2.5)
                .categoriaId(1L).precioCompra(1.2).stock(100).stockMinimo(10)
                .fechaCaducidad(LocalDate.now().plusYears(1)).build();
    }

    @Test
    @DisplayName("Producto válido no tiene violaciones")
    void productoValido_sinErrores() {
        assertTrue(validator.validate(productoValido()).isEmpty());
    }

    @Test
    @DisplayName("Producto: precio de venta menor al costo es rechazado")
    void producto_precioVentaMenorQueCosto() {
        ProductoRequestDTO dto = productoValido();
        dto.setPrecioVenta(1.0);
        dto.setPrecioCompra(2.0);
        assertTrue(camposConError(validator.validate(dto)).contains("precioVentaCubreCosto"));
    }

    @Test
    @DisplayName("Producto: valores límite de precio, stock y caducidad")
    void producto_valoresLimite() {
        ProductoRequestDTO dto = productoValido();
        dto.setPrecioVenta(0.0);                       // límite inferior excluido
        dto.setStock(-1);                              // negativo
        dto.setFechaCaducidad(LocalDate.now());        // hoy no es futuro
        Set<String> campos = camposConError(validator.validate(dto));
        assertTrue(campos.containsAll(List.of("precioVenta", "stock", "fechaCaducidad")), campos.toString());

        dto = productoValido();
        dto.setPrecioVenta(99999.99);                  // límite superior incluido
        dto.setPrecioCompra(null);
        assertTrue(validator.validate(dto).isEmpty());
        dto.setPrecioVenta(100000.0);
        assertTrue(camposConError(validator.validate(dto)).contains("precioVenta"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<script>", "COD 01", "a", "DROP;TABLE"})
    @DisplayName("Producto: códigos con caracteres no permitidos o muy cortos son rechazados")
    void producto_codigoInvalido(String codigo) {
        ProductoRequestDTO dto = productoValido();
        dto.setCodigoBarras(codigo);
        assertTrue(camposConError(validator.validate(dto)).contains("codigoBarras"));
    }

    @Test
    @DisplayName("Proveedor: RUC con dígito verificador incorrecto es rechazado")
    void proveedor_rucDigitoVerificador() {
        ProveedorRequestDTO dto = ProveedorRequestDTO.builder()
                .ruc("20100123453").razonSocial("Droguería Continental").email("ventas@continental.pe").build();
        assertTrue(validator.validate(dto).isEmpty());
        dto.setRuc("20100123456");
        assertTrue(camposConError(validator.validate(dto)).contains("rucConDigitoVerificadorValido"));
        dto.setRuc("2010012345");
        assertTrue(camposConError(validator.validate(dto)).contains("ruc"));
    }

    @Test
    @DisplayName("Proveedor/Cliente: email y teléfono con formato inválido")
    void emailYTelefonoInvalidos() {
        ProveedorRequestDTO prov = ProveedorRequestDTO.builder()
                .ruc("20100123453").razonSocial("Droguería").email("no-es-email").telefono("abc").build();
        assertTrue(camposConError(validator.validate(prov)).containsAll(List.of("email", "telefono")));

        ClienteRequestDTO cli = ClienteRequestDTO.builder()
                .numeroDocumento("45892341").email("x@").porcentajeDescuento(150.0).build();
        assertTrue(camposConError(validator.validate(cli)).containsAll(List.of("email", "porcentajeDescuento")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1234567", "123456789", "1234567a"})
    @DisplayName("Empleado: DNI debe tener exactamente 8 dígitos")
    void empleado_dniInvalido(String dni) {
        EmpleadoRequestDTO dto = EmpleadoRequestDTO.builder().dni(dni).nombres("Ana").apellidos("Pérez").build();
        assertTrue(camposConError(validator.validate(dto)).contains("dni"));
    }

    @Test
    @DisplayName("Empleado: nombres con números son rechazados; con tildes y ñ se aceptan")
    void empleado_nombres() {
        EmpleadoRequestDTO dto = EmpleadoRequestDTO.builder().dni("45892341").nombres("Ana 2").apellidos("Muñoz Peña").build();
        Set<String> campos = camposConError(validator.validate(dto));
        assertTrue(campos.contains("nombres"));
        assertFalse(campos.contains("apellidos"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"corta1", "solamenteletras", "12345678", "abc 1234567890123456789012345678901234567890123456789012345678901234"})
    @DisplayName("Usuario: contraseñas débiles o fuera de rango son rechazadas")
    void usuario_passwordDebil(String password) {
        UsuarioRequestDTO dto = UsuarioRequestDTO.builder().username("jperez").password(password).build();
        assertTrue(camposConError(validator.validate(dto)).contains("password"));
    }

    @Test
    @DisplayName("Usuario: contraseña vacía al editar (conservar la actual) y contraseña fuerte son aceptadas")
    void usuario_passwordAceptada() {
        assertTrue(validator.validate(UsuarioRequestDTO.builder().username("jperez").password("").build()).isEmpty());
        assertTrue(validator.validate(UsuarioRequestDTO.builder().username("jperez").password("Farmacia2026").build()).isEmpty());
        assertFalse(validator.validate(UsuarioRequestDTO.builder().username("j perez!").password("Farmacia2026").build()).isEmpty());
    }

    @Test
    @DisplayName("Venta: comprobante desconocido, cantidad fuera de rango y documento mal formado")
    void venta_reglas() {
        VentaRequestDTO dto = VentaRequestDTO.builder()
                .tipoComprobante("RECIBO")
                .numeroDocumento("12AB")
                .items(List.of(DetalleItemDTO.builder().productoId(1L).cantidad(5000).build()))
                .build();
        Set<String> campos = camposConError(validator.validate(dto));
        assertTrue(campos.contains("tipoComprobante"));
        assertTrue(campos.contains("numeroDocumento"));
        assertTrue(campos.contains("items[0].cantidad"), campos.toString());
    }

    @Test
    @DisplayName("Venta: lista de ítems vacía es rechazada")
    void venta_sinItems() {
        VentaRequestDTO dto = VentaRequestDTO.builder().tipoComprobante("TICKET").items(List.of()).build();
        assertTrue(camposConError(validator.validate(dto)).contains("items"));
    }

    @Test
    @DisplayName("Caja: el tipo de movimiento solo admite INGRESO o EGRESO y el monto debe ser positivo")
    void caja_movimiento() {
        MovimientoCajaRequestDTO dto = MovimientoCajaRequestDTO.builder().tipo("RETIRO").concepto("Pago").monto(0.0).build();
        assertTrue(camposConError(validator.validate(dto)).containsAll(List.of("tipo", "monto")));
        dto = MovimientoCajaRequestDTO.builder().tipo("egreso").concepto("Pago de luz").monto(80.0).build();
        assertTrue(validator.validate(dto).isEmpty());
    }
}
