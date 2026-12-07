package com.sg.farmacia.dto.cliente;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClienteRequestDTO {

    @Builder.Default
    @Pattern(regexp = "(?i)DNI|RUC|CE|PASAPORTE", message = "El tipo de documento debe ser DNI, RUC, CE o PASAPORTE")
    private String tipoDocumento = "DNI";

    @NotBlank(message = "El documento de identidad es obligatorio")
    @Size(min = 8, max = 20, message = "El documento debe tener entre 8 y 20 caracteres")
    @JsonAlias({"documentoIdentidad", "dni", "ruc", "dniRuc", "numeroDocumento"})
    @Pattern(regexp = "^[A-Za-z0-9]+$", message = "El documento solo puede contener letras y números")
    private String numeroDocumento;

    @JsonAlias({"nombre"})
    @Size(max = 100, message = "El nombre no puede exceder 100 caracteres")
    private String nombre;

    @JsonAlias({"apellido"})
    @Size(max = 100, message = "El apellido no puede exceder 100 caracteres")
    private String apellido;

    @JsonAlias({"nombreCompleto"})
    @Size(max = 150, message = "El nombre completo no puede exceder 150 caracteres")
    private String nombreCompleto;

    @Size(max = 255, message = "La dirección no puede exceder los 255 caracteres")
    private String direccion;

    @Size(max = 25, message = "El teléfono no puede exceder los 25 caracteres")
    @Pattern(regexp = "^$|^[0-9+()\\s-]{6,20}$", message = "El teléfono solo admite dígitos, espacios, +, ( ) y - (6 a 20 caracteres)")
    private String telefono;

    @Email(message = "El email no tiene un formato válido")
    @Size(max = 100, message = "El email no puede exceder 100 caracteres")
    private String email;

    @Builder.Default
    private Boolean esClienteAmigo = false;

    @JsonAlias({"codigoClienteAmigo", "codigoAfiliado"})
    @Size(max = 30, message = "El código de Cliente Amigo no puede exceder 30 caracteres")
    private String numeroClienteAmigo;

    @DecimalMin(value = "0.0", message = "El porcentaje de descuento no puede ser negativo")
    @DecimalMax(value = "100.0", message = "El porcentaje de descuento no puede superar 100")
    private Double porcentajeDescuento;

    @Builder.Default
    private Boolean activo = true;

    public String getDniRuc() {
        return this.numeroDocumento;
    }

    public void setDniRuc(String dniRuc) {
        this.numeroDocumento = dniRuc;
    }

    public String obtenerNombreCompleto() {
        if (this.nombreCompleto != null && !this.nombreCompleto.trim().isEmpty()) {
            return this.nombreCompleto.trim();
        }
        String n = this.nombre != null ? this.nombre.trim() : "";
        String a = this.apellido != null ? this.apellido.trim() : "";
        String combinado = (n + " " + a).trim();
        return combinado.isEmpty() ? "CLIENTE S/N" : combinado;
    }
}
