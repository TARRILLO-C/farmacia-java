package com.sg.farmacia.dto.caja;

import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CierreCajaDTO {

    @NotNull(message = "El monto real en efectivo al cierre es obligatorio")
    @DecimalMin(value = "0.0", inclusive = true, message = "El monto de cierre no puede ser negativo")
    @DecimalMax(value = "1000000.00", message = "El monto de cierre no puede superar S/ 1,000,000.00")
    private Double montoCierre;

    private Long usuarioId;

    @Size(max = 255, message = "Las observaciones no pueden exceder 255 caracteres")
    private String observaciones;
}

