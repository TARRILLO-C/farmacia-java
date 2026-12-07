package com.sg.farmacia.dto.producto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductoRequestDTO {

    @NotBlank(message = "El código del producto es obligatorio")
    @Size(min = 2, max = 50, message = "El código debe tener entre 2 y 50 caracteres")
    @JsonAlias({"codigo", "codigoBarras", "sku"})
    @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "El código solo admite letras, números, punto, guion y guion bajo")
    private String codigoBarras;

    @NotBlank(message = "El nombre del producto es obligatorio")
    @Size(min = 2, max = 150, message = "El nombre debe contener entre 2 y 150 caracteres")
    private String nombre;

    @Size(max = 500, message = "La descripción no puede exceder los 500 caracteres")
    private String descripcion;

    @NotNull(message = "El precio de venta es obligatorio")
    @Positive(message = "El precio de venta debe ser mayor a 0")
    @JsonAlias({"precio", "precioVenta", "precioBaseVenta"})
    @DecimalMax(value = "99999.99", message = "El precio de venta no puede superar S/ 99,999.99")
    private Double precioVenta;

    @NotNull(message = "El ID de la categoría es obligatorio")
    @Positive(message = "El ID de la categoría debe ser un número positivo")
    private Long categoriaId;

    private Long laboratorioId;
    private String laboratorio; // nombre o alias

    private Long principioActivoId;
    private String principioActivo; // nombre o alias

    private Long presentacionId;
    private String presentacion; // nombre o alias

    // Datos iniciales de lote (opcionales al crear el producto)
    @Size(max = 50, message = "El código de lote no puede exceder 50 caracteres")
    private String lote;
    @PositiveOrZero(message = "El precio de compra no puede ser negativo")
    @DecimalMax(value = "99999.99", message = "El precio de compra no puede superar S/ 99,999.99")
    private Double precioCompra;
    @PositiveOrZero(message = "El stock inicial no puede ser negativo")
    @Max(value = 1000000, message = "El stock no puede superar 1,000,000 unidades")
    private Integer stock;
    @PositiveOrZero(message = "El stock mínimo no puede ser negativo")
    @Max(value = 100000, message = "El stock mínimo no puede superar 100,000 unidades")
    private Integer stockMinimo;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @JsonAlias({"fechaVencimiento", "fechaCaducidad"})
    @Future(message = "La fecha de caducidad debe ser posterior a hoy")
    private LocalDate fechaCaducidad;

    @Builder.Default
    private Boolean requiereReceta = false;

    @Builder.Default
    private Boolean activo = true;

    /**
     * Regla de negocio: el precio de venta no puede quedar por debajo del costo.
     */
    @JsonIgnore
    @AssertTrue(message = "El precio de venta no puede ser menor que el precio de compra")
    public boolean isPrecioVentaCubreCosto() {
        return precioVenta == null || precioCompra == null || precioVenta >= precioCompra;
    }

    public String obtenerCodigo() {
        return this.codigoBarras != null ? this.codigoBarras.trim() : "";
    }

    public String obtenerNombre() {
        return this.nombre != null ? this.nombre.trim() : "";
    }
}
