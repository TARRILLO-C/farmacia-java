package com.sg.farmacia.dto.venta;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VentaRequestDTO {

    @Positive(message = "El ID del cliente debe ser positivo")
    private Long clienteId;

    // DNI (boleta) o RUC (factura); si el cliente no existe se registra con datos de RENIEC/SUNAT
    @JsonAlias({"documentoCliente", "dniRuc"})
    @Pattern(regexp = "^$|^\\s*\\d{8}(\\d{3})?\\s*$", message = "El documento del cliente debe ser un DNI (8 dígitos) o un RUC (11 dígitos)")
    private String numeroDocumento;

    private Long usuarioId;

    @Size(max = 30, message = "El código de Cliente Amigo no puede exceder 30 caracteres")
    private String numeroClienteAmigo;

    @Builder.Default
    private Boolean requiereReceta = false;

    @Positive(message = "El ID del método de pago debe ser positivo")
    private Long metodoPagoId;

    @Size(max = 50, message = "El método de pago no puede exceder 50 caracteres")
    private String metodoPago;

    @Builder.Default
    @Pattern(regexp = "(?i)BOLETA|FACTURA|TICKET", message = "El tipo de comprobante debe ser BOLETA, FACTURA o TICKET")
    private String tipoComprobante = "BOLETA";

    @Size(max = 255, message = "Las observaciones no pueden exceder 255 caracteres")
    private String observaciones;

    public boolean isRequiereReceta() {
        return Boolean.TRUE.equals(this.requiereReceta);
    }

    @NotEmpty(message = "La lista de items no puede estar vacía")
    @Valid
    @Size(max = 100, message = "Una venta no puede tener más de 100 ítems")
    private List<DetalleItemDTO> items;

    @JsonSetter("detalles")
    public void setDetalles(List<DetalleItemDTO> detalles) {
        if (this.items == null || this.items.isEmpty()) {
            this.items = detalles;
        }
    }
}
