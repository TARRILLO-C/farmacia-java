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
public class MovimientoCajaRequestDTO {

    @NotBlank(message = "El tipo de movimiento es obligatorio (INGRESO o EGRESO)")
    @Pattern(regexp = "(?i)INGRESO|EGRESO", message = "El tipo de movimiento debe ser INGRESO o EGRESO")
    private String tipo; // INGRESO, EGRESO

    @NotBlank(message = "El concepto o motivo del movimiento es obligatorio")
    @Size(min = 3, max = 255, message = "El concepto debe tener entre 3 y 255 caracteres")
    private String concepto;

    @NotNull(message = "El monto es obligatorio")
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
    @DecimalMax(value = "1000000.00", message = "El monto no puede superar S/ 1,000,000.00")
    private Double monto;

    @Builder.Default
    @Size(max = 50, message = "El método de pago no puede exceder 50 caracteres")
    private String metodoPago = "EFECTIVO";

    @Positive(message = "El ID de usuario debe ser positivo")
    private Long usuarioId;

    private Long referenciaId;
}

