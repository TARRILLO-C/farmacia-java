package com.sg.farmacia.dto.lote;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoteRequestDTO {

    @NotNull(message = "El ID del producto es obligatorio")
    private Long productoId;

    @NotBlank(message = "El código del lote es obligatorio")
    @Size(max = 50, message = "El código del lote no puede exceder 50 caracteres")
    private String codigoLote;

    @NotNull(message = "La fecha de vencimiento es obligatoria")
    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate fechaVencimiento;

    @NotNull(message = "El stock actual es obligatorio")
    @Min(value = 0, message = "El stock actual no puede ser negativo")
    @Max(value = 1000000, message = "El stock no puede superar 1,000,000 unidades")
    private Integer stockActual;

    @Min(value = 0, message = "El stock mínimo no puede ser negativo")
    @Builder.Default
    private Integer stockMinimo = 5;

    @PositiveOrZero(message = "El precio de compra no puede ser negativo")
    @Builder.Default
    @DecimalMax(value = "99999.99", message = "El precio de compra no puede superar S/ 99,999.99")
    private Double precioCompra = 0.00;

    @Builder.Default
    private Boolean activo = true;
}
