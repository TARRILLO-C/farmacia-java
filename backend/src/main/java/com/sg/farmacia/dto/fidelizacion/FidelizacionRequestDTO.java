package com.sg.farmacia.dto.fidelizacion;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FidelizacionRequestDTO {

    @NotNull(message = "El ID del cliente es obligatorio")
    private Long clienteId;

    @Builder.Default
    @Pattern(regexp = "(?i)ACTIVO|INACTIVO|SUSPENDIDO", message = "El estado de membresía debe ser ACTIVO, INACTIVO o SUSPENDIDO")
    private String estadoMembresia = "ACTIVO";

    @Size(max = 30, message = "El código de afiliado no puede exceder 30 caracteres")
    private String codigoAfiliado;

    @PositiveOrZero(message = "El porcentaje de descuento no puede ser negativo")
    @Builder.Default
    @DecimalMax(value = "100.0", message = "El porcentaje de descuento no puede superar 100")
    private Double porcentajeDescuento = 0.0;

    @PositiveOrZero(message = "Los puntos no pueden ser negativos")
    @Builder.Default
    private Integer puntosAcumulados = 0;

    @JsonFormat(pattern = "yyyy-MM-dd")
    @PastOrPresent(message = "La fecha de afiliación no puede ser futura")
    private LocalDate fechaAfiliacion;
}
