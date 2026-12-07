package com.sg.farmacia.dto.proveedor;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.sg.farmacia.util.DocumentoIdentidad;
import jakarta.validation.constraints.*;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProveedorRequestDTO {

    @NotBlank(message = "El RUC del proveedor es obligatorio")
    @Size(min = 8, max = 20, message = "El RUC debe tener entre 8 y 20 caracteres")
    @Pattern(regexp = "^\\d{11}$", message = "El RUC debe contener exactamente 11 dígitos")
    private String ruc;

    @NotBlank(message = "La razón social es obligatoria")
    @Size(min = 2, max = 150, message = "La razón social debe tener entre 2 y 150 caracteres")
    private String razonSocial;

    @Size(max = 150, message = "El contacto no puede exceder 150 caracteres")
    private String contacto;

    @Size(max = 25, message = "El teléfono no puede exceder 25 caracteres")
    @Pattern(regexp = "^$|^[0-9+()\\s-]{6,20}$", message = "El teléfono solo admite dígitos, espacios, +, ( ) y - (6 a 20 caracteres)")
    private String telefono;

    @Size(max = 100, message = "El email no puede exceder 100 caracteres")
    @Email(message = "El email no tiene un formato válido")
    private String email;

    @Builder.Default
    private Boolean activo = true;

    /**
     * Valida prefijo y dígito verificador del RUC (módulo 11 de SUNAT).
     */
    @JsonIgnore
    @AssertTrue(message = "El RUC no es válido: prefijo o dígito verificador incorrecto")
    public boolean isRucConDigitoVerificadorValido() {
        return ruc == null || !ruc.matches("\\d{11}") || DocumentoIdentidad.esRucValido(ruc);
    }
}
