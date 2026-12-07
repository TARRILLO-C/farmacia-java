package com.sg.farmacia.dto.venta;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DetalleItemDTO {

    @NotNull(message = "El productoId es obligatorio")
    @Positive(message = "El productoId debe ser positivo")
    private Long productoId;

    @Positive(message = "El loteId debe ser positivo")
    private Long loteId;

    @NotNull(message = "La cantidad es obligatoria")
    @Min(value = 1, message = "La cantidad debe ser al menos 1")
    @Max(value = 1000, message = "La cantidad por ítem no puede superar 1000 unidades")
    private Integer cantidad;
}
