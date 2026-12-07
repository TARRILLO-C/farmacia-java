package com.sg.farmacia.dto.compra;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompraRequestDTO {

    @NotNull(message = "El proveedor es obligatorio")
    private Long proveedorId;

    private Long usuarioId;

    @NotBlank(message = "El número de factura es obligatorio")
    @Size(min = 3, max = 30, message = "El número de factura debe tener entre 3 y 30 caracteres")
    @JsonAlias({"numeroComprobante", "comprobante"})
    private String numeroFactura;

    @NotEmpty(message = "La compra debe tener al menos un detalle de producto")
    @Valid
    @Size(max = 200, message = "Una compra no puede tener más de 200 líneas de detalle")
    private List<DetalleCompraRequestDTO> detalles;
}
