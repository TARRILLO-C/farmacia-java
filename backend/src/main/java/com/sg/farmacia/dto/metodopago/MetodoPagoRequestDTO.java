package com.sg.farmacia.dto.metodopago;

import jakarta.validation.constraints.*;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetodoPagoRequestDTO {

    @NotBlank(message = "El nombre del método de pago es obligatorio")
    @Size(min = 2, max = 50, message = "El nombre debe tener entre 2 y 50 caracteres")
    @Pattern(regexp = "^[\\p{L}0-9][\\p{L}0-9 ./()\\-]*$",
            message = "El nombre solo puede contener letras, números, espacios y los caracteres . / ( ) -")
    private String nombre;

    @Size(max = 150, message = "La descripción no puede exceder 150 caracteres")
    private String descripcion;

    @Builder.Default
    private Boolean activo = true;
}
