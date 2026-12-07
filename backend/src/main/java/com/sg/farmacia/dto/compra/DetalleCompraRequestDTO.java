package com.sg.farmacia.dto.compra;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DetalleCompraRequestDTO {

    @NotNull(message = "El ID del producto es obligatorio")
    private Long productoId;

    @NotBlank(message = "El código de lote asignado es obligatorio")
    @Size(max = 50, message = "El código de lote no puede exceder 50 caracteres")
    @JsonAlias({"codigoLote", "lote"})
    private String loteAsignado;

    @NotNull(message = "La fecha de vencimiento del lote es obligatoria")
    @JsonFormat(pattern = "yyyy-MM-dd")
    @Future(message = "La fecha de vencimiento del lote debe ser posterior a hoy")
    private LocalDate fechaVencimiento;

    @NotNull(message = "La cantidad es obligatoria")
    @Min(value = 1, message = "La cantidad debe ser mayor a 0")
    @Max(value = 100000, message = "La cantidad no puede superar 100000 unidades")
    private Integer cantidad;

    @NotNull(message = "El precio unitario es obligatorio")
    @Positive(message = "El precio unitario debe ser positivo")
    @DecimalMax(value = "99999.99", message = "El precio unitario no puede superar S/ 99,999.99")
    @JsonAlias({"precioCompraUnitario", "precioCompra"})
    private Double precioUnitario;

    private Double subtotal;
}
