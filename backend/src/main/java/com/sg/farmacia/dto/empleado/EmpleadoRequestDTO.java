package com.sg.farmacia.dto.empleado;

import jakarta.validation.constraints.*;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmpleadoRequestDTO {

    @NotBlank(message = "El DNI es obligatorio")
    @Size(min = 8, max = 8, message = "El DNI debe tener exactamente 8 caracteres")
    @Pattern(regexp = "^\\d{8}$", message = "El DNI debe contener exactamente 8 dígitos numéricos")
    private String dni;

    @NotBlank(message = "Los nombres son obligatorios")
    @Size(min = 2, max = 80, message = "Los nombres deben tener entre 2 y 80 caracteres")
    @Pattern(regexp = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ' .-]+$", message = "Los nombres solo puede contener letras y espacios")
    private String nombres;

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(min = 2, max = 80, message = "Los apellidos deben tener entre 2 y 80 caracteres")
    @Pattern(regexp = "^[A-Za-zÁÉÍÓÚÜÑáéíóúüñ' .-]+$", message = "Los apellidos solo puede contener letras y espacios")
    private String apellidos;

    @Size(max = 25, message = "El teléfono no puede exceder 25 caracteres")
    @Pattern(regexp = "^$|^[0-9+()\\s-]{6,20}$", message = "El teléfono solo admite dígitos, espacios, +, ( ) y - (6 a 20 caracteres)")
    private String telefono;

    @Builder.Default
    private Boolean activo = true;
}
