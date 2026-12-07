package com.sg.farmacia.service.impl;

import com.sg.farmacia.dto.venta.DetalleItemDTO;
import com.sg.farmacia.dto.venta.DetalleVentaResponseDTO;
import com.sg.farmacia.dto.venta.VentaRequestDTO;
import com.sg.farmacia.dto.venta.VentaResponseDTO;
import com.sg.farmacia.exception.BadRequestException;
import com.sg.farmacia.exception.ResourceNotFoundException;
import com.sg.farmacia.model.*;
import com.sg.farmacia.repository.*;
import com.sg.farmacia.service.ConsultaDocumentoService;
import com.sg.farmacia.service.FidelizacionCrmService;
import com.sg.farmacia.service.VentaService;
import com.sg.farmacia.util.DocumentoIdentidad;
import io.micrometer.core.instrument.Metrics;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VentaServiceImpl implements VentaService {

    private static final String COMPROBANTE_BOLETA = "BOLETA";
    private static final String COMPROBANTE_FACTURA = "FACTURA";
    private static final String COMPROBANTE_TICKET = "TICKET";
    private static final Set<String> TIPOS_COMPROBANTE = Set.of(COMPROBANTE_BOLETA, COMPROBANTE_FACTURA, COMPROBANTE_TICKET);
    private static final String ESTADO_COMPLETADA = "COMPLETADA";
    private static final String ESTADO_ANULADA = "ANULADA";

    private final VentaRepository ventaRepository;
    private final ProductoRepository productoRepository;
    private final ClienteRepository clienteRepository;
    private final ReciboRepository reciboRepository;
    private final UsuarioRepository usuarioRepository;
    private final MetodoPagoRepository metodoPagoRepository;
    private final LoteInventarioRepository loteRepository;
    private final FidelizacionCrmService fidelizacionService;
    private final ConsultaDocumentoService consultaDocumentoService;
    private final com.sg.farmacia.repository.CajaRepository cajaRepository;
    private final com.sg.farmacia.repository.MovimientoCajaRepository movimientoCajaRepository;

    @Override
    @Transactional
    public VentaResponseDTO procesarVenta(VentaRequestDTO dto) {
        log.info("Iniciando procesamiento de venta. RequiereReceta: {}", dto.isRequiereReceta());

        // 1. Validar lista de items
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new BadRequestException("La venta debe contener al menos un producto en la lista de items.");
        }

        // 2. Resolver Cliente, Usuario y Método de Pago
        String tipoComprobante = normalizarTipoComprobante(dto.getTipoComprobante());
        Cliente cliente = resolverCliente(dto);
        validarDocumentoSegunComprobante(tipoComprobante, cliente);
        Usuario usuario = resolverUsuario(dto.getUsuarioId());
        MetodoPago metodoPago = resolverMetodoPago(dto.getMetodoPagoId(), dto.getMetodoPago());

        boolean requiereRecetaFinal = dto.isRequiereReceta();

        // 3. Procesar items con estrategia FEFO para descuento de lotes
        double subtotalAcumulado = 0.0;
        List<DetalleVenta> detalles = new ArrayList<>();

        for (DetalleItemDTO item : dto.getItems()) {
            if (item.getProductoId() == null) {
                throw new BadRequestException("El identificador del producto es obligatorio.");
            }
            if (item.getCantidad() == null || item.getCantidad() <= 0) {
                throw new BadRequestException("La cantidad solicitada debe ser mayor a cero.");
            }

            Producto producto = productoRepository.findById(item.getProductoId())
                    .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + item.getProductoId()));

            if (!Boolean.TRUE.equals(producto.getActivo())) {
                throw new BadRequestException("El producto '" + producto.getNombre() + "' no se encuentra activo para la venta.");
            }

            if (Boolean.TRUE.equals(producto.getRequiereReceta())) {
                requiereRecetaFinal = true;
            }

            // Seleccionar lote(s) con stock disponible
            int cantidadRestante = item.getCantidad();
            List<LoteInventario> lotesDisponibles;

            LocalDate hoy = LocalDate.now();
            if (item.getLoteId() != null) {
                LoteInventario loteEspecifico = loteRepository.findById(item.getLoteId())
                        .orElseThrow(() -> new ResourceNotFoundException("Lote no encontrado con ID: " + item.getLoteId()));
                if (loteEspecifico.getProducto() == null || !producto.getId().equals(loteEspecifico.getProducto().getId())) {
                    throw new BadRequestException("El lote " + loteEspecifico.getCodigoLote()
                            + " no pertenece al producto '" + producto.getNombre() + "'.");
                }
                if (!Boolean.TRUE.equals(loteEspecifico.getActivo())) {
                    throw new BadRequestException("El lote " + loteEspecifico.getCodigoLote() + " no está activo para la venta.");
                }
                if (estaVencido(loteEspecifico, hoy)) {
                    throw new BadRequestException("El lote " + loteEspecifico.getCodigoLote() + " está vencido ("
                            + loteEspecifico.getFechaVencimiento() + ") y no puede venderse.");
                }
                lotesDisponibles = List.of(loteEspecifico);
            } else {
                // Estrategia FEFO: Primer lote que vence, primero en salir (nunca lotes vencidos)
                lotesDisponibles = loteRepository.findByProductoIdAndActivoTrueOrderByFechaVencimientoAsc(producto.getId())
                        .stream()
                        .filter(l -> !estaVencido(l, hoy))
                        .collect(Collectors.toList());
            }

            int stockTotalDisponible = lotesDisponibles.stream()
                    .mapToInt(l -> l.getStockActual() != null ? l.getStockActual() : 0)
                    .sum();

            if (stockTotalDisponible < cantidadRestante) {
                throw new BadRequestException("Stock insuficiente para el producto: " + producto.getNombre() +
                        ". Stock disponible: " + stockTotalDisponible + ", solicitado: " + cantidadRestante);
            }

            double precioUnitario = producto.getPrecioBaseVenta();

            for (LoteInventario lote : lotesDisponibles) {
                if (cantidadRestante <= 0) break;
                int disponibleEnLote = lote.getStockActual() != null ? lote.getStockActual() : 0;
                if (disponibleEnLote <= 0) continue;

                int aDescontar = Math.min(disponibleEnLote, cantidadRestante);
                lote.setStockActual(disponibleEnLote - aDescontar);
                loteRepository.save(lote);

                double subtotalItem = redondear(precioUnitario * aDescontar);
                subtotalAcumulado += subtotalItem;

                DetalleVenta det = DetalleVenta.builder()
                        .lote(lote)
                        .cantidad(aDescontar)
                        .precioUnitario(precioUnitario)
                        .descuento(0.00)
                        .subtotal(subtotalItem)
                        .build();

                detalles.add(det);
                cantidadRestante -= aDescontar;
            }
        }

        // Si la venta incluye medicamentos con receta, exigir cliente
        if (requiereRecetaFinal && cliente == null) {
            throw new BadRequestException("La venta incluye productos bajo receta médica; es obligatorio registrar o asociar un cliente válido.");
        }

        // 4. Calcular Descuento por Cliente Amigo (si aplica)
        double descuentoTotal = 0.0;
        boolean esAmigo = cliente != null && cliente.isEsClienteAmigo();

        if (esAmigo) {
            Double porcentaje = cliente.getPorcentajeDescuento();
            if (porcentaje == null || porcentaje <= 0.0) {
                porcentaje = 5.0; // Descuento estándar del 5%
            }
            double tasa = (porcentaje > 1.0) ? (porcentaje / 100.0) : porcentaje;
            descuentoTotal = redondear(subtotalAcumulado * tasa);
        }

        // 5. Calcular Impuesto (18% IGV en Perú) y Total
        double subtotal = redondear(subtotalAcumulado);
        double montoBase = redondear(Math.max(0.0, subtotal - descuentoTotal));
        double impuesto = redondear(montoBase * 0.18);
        double total = redondear(montoBase + impuesto);

        // 6. Generar número correlativo de venta
        long nextVentaId = (ventaRepository.findMaxId() != null ? ventaRepository.findMaxId() : 0L) + 1;
        int anio = LocalDate.now().getYear();
        String numeroVenta = String.format("VTA-%d-%06d", anio, nextVentaId);

        // 7. Guardar Venta
        Venta venta = Venta.builder()
                .numeroVenta(numeroVenta)
                .fecha(LocalDateTime.now())
                .subtotal(subtotal)
                .impuesto(impuesto)
                .descuentoTotal(descuentoTotal)
                .total(total)
                .cliente(cliente)
                .usuario(usuario)
                .metodoPago(metodoPago)
                .estado("COMPLETADA")
                .observaciones(dto.getObservaciones())
                .detalles(new ArrayList<>())
                .build();

        for (DetalleVenta det : detalles) {
            venta.addDetalle(det);
        }

        Venta ventaGuardada = ventaRepository.save(venta);

        // 8. Generar Recibo Fiscal
        long nextReciboId = (reciboRepository.findMaxId() != null ? reciboRepository.findMaxId() : 0L) + 1;
        String serie = switch (tipoComprobante) {
            case COMPROBANTE_FACTURA -> "F001";
            case COMPROBANTE_TICKET -> "T001";
            default -> "B001";
        };
        String correlativo = String.format("%08d", nextReciboId);
        String numeroRecibo = serie + "-" + correlativo;

        String clienteNom = cliente != null ? cliente.getNombreCompleto() : "PÚBLICO GENERAL";
        String clienteDoc = cliente != null ? cliente.getNumeroDocumento() : "00000000";
        String clienteDir = cliente != null ? cliente.getDireccion() : "VENTA EN MOSTRADOR";

        Recibo recibo = Recibo.builder()
                .numeroRecibo(numeroRecibo)
                .serie(serie)
                .correlativo(correlativo)
                .tipoComprobante(tipoComprobante)
                .fechaEmision(ventaGuardada.getFecha())
                .montoSubtotal(subtotal)
                .montoImpuesto(impuesto)
                .montoDescuento(descuentoTotal)
                .montoTotal(total)
                .metodoPago(metodoPago.getNombre())
                .venta(ventaGuardada)
                .clienteNombre(clienteNom)
                .clienteDocumento(clienteDoc)
                .clienteDireccion(clienteDir)
                .build();

        Recibo reciboGuardado = reciboRepository.save(recibo);
        ventaGuardada.setRecibo(reciboGuardado);

        // 9. Si es Cliente Amigo, acumular puntos
        if (esAmigo) {
            int puntosGanados = (int) (total / 10.0);
            if (puntosGanados > 0) {
                fidelizacionService.acumularPuntos(cliente.getId(), puntosGanados);
            }
        }

        // 10. Registrar venta en Caja activa si existe una abierta
        try {
            cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA").ifPresent(cajaActiva -> {
                String metodoNom = metodoPago.getNombre() != null ? metodoPago.getNombre().toUpperCase() : "EFECTIVO";
                if (metodoNom.contains("TARJETA")) {
                    cajaActiva.setTotalVentasTarjeta((cajaActiva.getTotalVentasTarjeta() != null ? cajaActiva.getTotalVentasTarjeta() : 0.0) + total);
                } else if (metodoNom.contains("YAPE") || metodoNom.contains("PLIN") || metodoNom.contains("DIGITAL")) {
                    cajaActiva.setTotalVentasDigital((cajaActiva.getTotalVentasDigital() != null ? cajaActiva.getTotalVentasDigital() : 0.0) + total);
                } else {
                    cajaActiva.setTotalVentasEfectivo((cajaActiva.getTotalVentasEfectivo() != null ? cajaActiva.getTotalVentasEfectivo() : 0.0) + total);
                    cajaActiva.setSaldoEsperadoEfectivo((cajaActiva.getSaldoEsperadoEfectivo() != null ? cajaActiva.getSaldoEsperadoEfectivo() : 0.0) + total);
                }

                com.sg.farmacia.model.MovimientoCaja mov = com.sg.farmacia.model.MovimientoCaja.builder()
                        .caja(cajaActiva)
                        .tipo("VENTA")
                        .concepto("Venta POS - Recibo " + numeroRecibo)
                        .monto(total)
                        .metodoPago(metodoNom)
                        .fecha(java.time.LocalDateTime.now())
                        .usuario(usuario)
                        .referenciaId(ventaGuardada.getId())
                        .build();

                movimientoCajaRepository.save(mov);
                cajaRepository.save(cajaActiva);
                log.info("Venta ID {} registrada en Caja activa ID {}", ventaGuardada.getId(), cajaActiva.getId());
            });
        } catch (Exception ex) {
            log.warn("No se pudo vincular la venta a la caja activa: {}", ex.getMessage());
        }

        log.info("Venta procesada con éxito: Venta {}, Recibo {}, Total S/ {}",
                numeroVenta, numeroRecibo, total);

        // Métricas de negocio (expuestas en /actuator/prometheus y /actuator/metrics)
        Metrics.counter("farmacia.ventas.procesadas", "comprobante", tipoComprobante).increment();
        Metrics.summary("farmacia.ventas.monto", "comprobante", tipoComprobante).record(total);

        return mapearAVentaResponse(ventaGuardada, esAmigo);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VentaResponseDTO> listarTodas() {
        return ventaRepository.findAllConDetalles().stream()
                .map(v -> mapearAVentaResponse(v, v.getCliente() != null && v.getCliente().isEsClienteAmigo()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VentaResponseDTO> listarHistorial(LocalDate fechaInicio, LocalDate fechaFin, String dniCliente) {
        LocalDateTime desde = (fechaInicio != null) ? fechaInicio.atStartOfDay() : null;
        LocalDateTime hasta = (fechaFin != null) ? fechaFin.atTime(LocalTime.MAX) : null;
        String dni = (dniCliente != null && !dniCliente.trim().isEmpty()) ? dniCliente.trim() : null;

        return ventaRepository.buscarHistorial(desde, hasta, dni).stream()
                .map(v -> mapearAVentaResponse(v, v.getCliente() != null && v.getCliente().isEsClienteAmigo()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<VentaResponseDTO> listarPorClienteId(Long clienteId) {
        return ventaRepository.findByClienteId(clienteId).stream()
                .map(v -> mapearAVentaResponse(v, v.getCliente() != null && v.getCliente().isEsClienteAmigo()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public VentaResponseDTO obtenerPorId(Long id) {
        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Venta no encontrada con ID: " + id));
        boolean esAmigo = venta.getCliente() != null && venta.getCliente().isEsClienteAmigo();
        return mapearAVentaResponse(venta, esAmigo);
    }

    /**
     * Proceso 05 (BPMN): anulación de una venta del turno con reincorporación del stock a sus lotes.
     * Reglas: la venta debe estar COMPLETADA y pertenecer al turno actual (caja abierta) o al día de hoy.
     */
    @Override
    @Transactional
    public VentaResponseDTO anularVenta(Long id, String motivo) {
        if (motivo == null || motivo.trim().length() < 5) {
            throw new BadRequestException("Debe indicar el motivo de la anulación (mínimo 5 caracteres).");
        }
        Venta venta = ventaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Venta no encontrada con ID: " + id));

        if (ESTADO_ANULADA.equalsIgnoreCase(venta.getEstado())) {
            throw new BadRequestException("La venta " + venta.getNumeroVenta() + " ya se encuentra anulada.");
        }
        if (!ESTADO_COMPLETADA.equalsIgnoreCase(venta.getEstado())) {
            throw new BadRequestException("Solo se pueden anular ventas en estado COMPLETADA (estado actual: " + venta.getEstado() + ").");
        }

        Optional<Caja> cajaAbierta = cajaRepository != null
                ? cajaRepository.findFirstByEstadoOrderByFechaAperturaDesc("ABIERTA")
                : Optional.empty();
        boolean esDeHoy = venta.getFecha() != null && venta.getFecha().toLocalDate().equals(LocalDate.now());
        boolean esDelTurno = cajaAbierta.isPresent() && venta.getFecha() != null
                && !venta.getFecha().isBefore(cajaAbierta.get().getFechaApertura());
        if (!esDeHoy && !esDelTurno) {
            throw new BadRequestException("Solo se pueden anular ventas del turno o del día. La venta "
                    + venta.getNumeroVenta() + " es del " + venta.getFecha().toLocalDate() + ".");
        }

        // 1. Reincorporar el stock a cada lote de origen
        for (DetalleVenta det : venta.getDetalles()) {
            LoteInventario lote = det.getLote();
            if (lote != null && det.getCantidad() != null) {
                int actual = lote.getStockActual() != null ? lote.getStockActual() : 0;
                lote.setStockActual(actual + det.getCantidad());
                loteRepository.save(lote);
            }
        }

        // 2. Marcar la venta como ANULADA conservando el motivo (trazabilidad)
        venta.setEstado(ESTADO_ANULADA);
        String obs = "ANULADA: " + motivo.trim();
        if (venta.getObservaciones() != null && !venta.getObservaciones().isBlank()) {
            obs = venta.getObservaciones() + " | " + obs;
        }
        venta.setObservaciones(obs.length() > 255 ? obs.substring(0, 255) : obs);

        // 3. Revertir puntos de Cliente Amigo
        boolean esAmigo = venta.getCliente() != null && venta.getCliente().isEsClienteAmigo();
        if (esAmigo) {
            int puntos = (int) (venta.getTotal() / 10.0);
            if (puntos > 0) {
                fidelizacionService.acumularPuntos(venta.getCliente().getId(), -puntos);
            }
        }

        // 4. Registrar la devolución del importe en la caja abierta
        cajaAbierta.ifPresent(caja -> {
            String metodoNom = venta.getMetodoPago() != null && venta.getMetodoPago().getNombre() != null
                    ? venta.getMetodoPago().getNombre().toUpperCase() : "EFECTIVO";
            double total = venta.getTotal();
            if (metodoNom.contains("TARJETA")) {
                caja.setTotalVentasTarjeta(nvl(caja.getTotalVentasTarjeta()) - total);
            } else if (metodoNom.contains("YAPE") || metodoNom.contains("PLIN") || metodoNom.contains("DIGITAL")) {
                caja.setTotalVentasDigital(nvl(caja.getTotalVentasDigital()) - total);
            } else {
                caja.setTotalVentasEfectivo(nvl(caja.getTotalVentasEfectivo()) - total);
                caja.setSaldoEsperadoEfectivo(nvl(caja.getSaldoEsperadoEfectivo()) - total);
            }
            movimientoCajaRepository.save(MovimientoCaja.builder()
                    .caja(caja)
                    .tipo("ANULACION")
                    .concepto("Anulación de venta " + venta.getNumeroVenta() + " - " + motivo.trim())
                    .monto(total)
                    .metodoPago(metodoNom)
                    .fecha(LocalDateTime.now())
                    .usuario(venta.getUsuario())
                    .referenciaId(venta.getId())
                    .build());
            cajaRepository.save(caja);
        });

        Venta anulada = ventaRepository.save(venta);
        Metrics.counter("farmacia.ventas.anuladas").increment();
        log.warn("Venta {} ANULADA. Motivo: {}", venta.getNumeroVenta(), motivo.trim());
        return mapearAVentaResponse(anulada, esAmigo);
    }

    // =========================================================================
    // Métodos Auxiliares
    // =========================================================================

    private static boolean estaVencido(LoteInventario lote, LocalDate hoy) {
        return lote.getFechaVencimiento() != null && lote.getFechaVencimiento().isBefore(hoy);
    }

    private static double nvl(Double valor) {
        return valor != null ? valor : 0.0;
    }

    private Cliente resolverCliente(VentaRequestDTO dto) {
        if (dto.getClienteId() != null) {
            Cliente c = clienteRepository.findById(dto.getClienteId())
                    .orElseThrow(() -> new ResourceNotFoundException("Cliente no encontrado con ID: " + dto.getClienteId()));
            if (!Boolean.TRUE.equals(c.getActivo())) {
                throw new BadRequestException("El cliente con ID " + dto.getClienteId() + " no está activo.");
            }
            return c;
        }

        if (dto.getNumeroDocumento() != null && !dto.getNumeroDocumento().isBlank()) {
            // Validar el formato antes de consultar RENIEC/SUNAT para no gastar consultas en documentos que se rechazarán
            String tipo = normalizarTipoComprobante(dto.getTipoComprobante());
            String numero = DocumentoIdentidad.normalizar(dto.getNumeroDocumento());
            if (COMPROBANTE_BOLETA.equals(tipo) && !DocumentoIdentidad.esDniValido(numero)) {
                throw new BadRequestException("La boleta solo puede emitirse a un DNI de 8 dígitos. Para un RUC emita una factura.");
            }
            if (COMPROBANTE_FACTURA.equals(tipo) && !DocumentoIdentidad.esRucValido(numero)) {
                throw new BadRequestException("La factura solo puede emitirse a un RUC válido de 11 dígitos. Para un DNI emita una boleta.");
            }
            Cliente c = consultaDocumentoService.obtenerORegistrarCliente(dto.getNumeroDocumento());
            if (!Boolean.TRUE.equals(c.getActivo())) {
                throw new BadRequestException("El cliente con documento " + c.getNumeroDocumento() + " no está activo.");
            }
            return c;
        }

        if (dto.getNumeroClienteAmigo() != null && !dto.getNumeroClienteAmigo().trim().isEmpty()) {
            return clienteRepository.findByNumeroClienteAmigo(dto.getNumeroClienteAmigo().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("No se encontró cliente con código de afiliado: " + dto.getNumeroClienteAmigo()));
        }

        return null;
    }

    private String normalizarTipoComprobante(String tipo) {
        String t = (tipo == null || tipo.isBlank()) ? COMPROBANTE_BOLETA : tipo.trim().toUpperCase();
        if (!TIPOS_COMPROBANTE.contains(t)) {
            throw new BadRequestException("Tipo de comprobante no válido: " + tipo + ". Use BOLETA, FACTURA o TICKET.");
        }
        return t;
    }

    /**
     * Boleta exige DNI y factura exige RUC; el ticket puede emitirse sin cliente.
     */
    private void validarDocumentoSegunComprobante(String tipoComprobante, Cliente cliente) {
        String documento = cliente != null ? cliente.getNumeroDocumento() : null;
        switch (tipoComprobante) {
            case COMPROBANTE_BOLETA -> {
                if (cliente == null) {
                    throw new BadRequestException("La boleta requiere el DNI del cliente.");
                }
                if (!DocumentoIdentidad.esDniValido(documento)) {
                    throw new BadRequestException("La boleta solo puede emitirse a un DNI de 8 dígitos. Para un RUC emita una factura.");
                }
            }
            case COMPROBANTE_FACTURA -> {
                if (cliente == null) {
                    throw new BadRequestException("La factura requiere el RUC del cliente.");
                }
                if (!DocumentoIdentidad.esRucValido(documento)) {
                    throw new BadRequestException("La factura solo puede emitirse a un RUC válido de 11 dígitos. Para un DNI emita una boleta.");
                }
            }
            default -> {
                // TICKET: documento opcional
            }
        }
    }

    private Usuario resolverUsuario(Long usuarioId) {
        if (usuarioId != null) {
            return usuarioRepository.findById(usuarioId)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado con ID: " + usuarioId));
        }

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && !auth.getName().equalsIgnoreCase("anonymousUser")) {
            return usuarioRepository.findByUsername(auth.getName())
                    .orElseGet(() -> usuarioRepository.findAll().stream().findFirst().orElseThrow(() ->
                            new BadRequestException("No hay usuarios registrados en el sistema.")));
        }

        return usuarioRepository.findAll().stream().findFirst()
                .orElseThrow(() -> new BadRequestException("No hay usuarios registrados en el sistema para asociar la venta."));
    }

    private MetodoPago resolverMetodoPago(Long id, String nombre) {
        if (id != null) {
            return metodoPagoRepository.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Método de pago no encontrado con ID: " + id));
        }
        if (nombre != null && !nombre.isBlank()) {
            return metodoPagoRepository.findByNombre(nombre.trim())
                    .orElseGet(() -> metodoPagoRepository.save(MetodoPago.builder().nombre(nombre.trim()).activo(true).build()));
        }
        return metodoPagoRepository.findByNombre("Efectivo")
                .orElseGet(() -> metodoPagoRepository.save(MetodoPago.builder().nombre("Efectivo").activo(true).build()));
    }

    private VentaResponseDTO mapearAVentaResponse(Venta venta, boolean esAmigo) {
        List<DetalleVentaResponseDTO> detallesDTO = (venta.getDetalles() != null)
                ? venta.getDetalles().stream()
                .map(d -> DetalleVentaResponseDTO.builder()
                        .id(d.getId())
                        .productoId(d.getLote() != null && d.getLote().getProducto() != null ? d.getLote().getProducto().getId() : null)
                        .productoNombre(d.getLote() != null && d.getLote().getProducto() != null ? d.getLote().getProducto().getNombre() : "")
                        .codigoBarras(d.getLote() != null && d.getLote().getProducto() != null ? d.getLote().getProducto().getCodigo() : "")
                        .loteId(d.getLote() != null ? d.getLote().getId() : null)
                        .codigoLote(d.getLote() != null ? d.getLote().getCodigoLote() : "")
                        .cantidad(d.getCantidad())
                        .precioUnitario(d.getPrecioUnitario())
                        .descuento(d.getDescuento())
                        .subtotalItem(d.getSubtotal())
                        .subtotal(d.getSubtotal())
                        .build())
                .collect(Collectors.toList())
                : new ArrayList<>();

        String numRecibo = venta.getRecibo() != null ? venta.getRecibo().getNumeroRecibo() : null;
        Long reciboId = venta.getRecibo() != null ? venta.getRecibo().getId() : null;

        return VentaResponseDTO.builder()
                .id(venta.getId())
                .numeroVenta(venta.getNumeroVenta())
                .fecha(venta.getFecha())
                .fechaVenta(venta.getFecha())
                .subtotal(venta.getSubtotal())
                .impuesto(venta.getImpuesto())
                .igv(venta.getImpuesto())
                .descuentoTotal(venta.getDescuentoTotal())
                .total(venta.getTotal())
                .requiereReceta(venta.isRequiereReceta())
                .clienteId(venta.getCliente() != null ? venta.getCliente().getId() : null)
                .clienteNombre(venta.getCliente() != null ? venta.getCliente().getNombreCompleto() : "PÚBLICO GENERAL")
                .clienteDocumento(venta.getCliente() != null ? venta.getCliente().getNumeroDocumento() : "00000000")
                .esClienteAmigo(esAmigo)
                .usuarioId(venta.getUsuario() != null ? venta.getUsuario().getId() : null)
                .usuarioNombre(venta.getUsuario() != null ? venta.getUsuario().getNombre() : null)
                .reciboId(reciboId)
                .numeroRecibo(numRecibo)
                .codigoComprobante(numRecibo)
                .metodoPagoId(venta.getMetodoPago() != null ? venta.getMetodoPago().getId() : null)
                .metodoPago(venta.getMetodoPago() != null ? venta.getMetodoPago().getNombre() : "EFECTIVO")
                .tipoComprobante(venta.getTipoComprobante())
                .estado(venta.getEstado())
                .observaciones(venta.getObservaciones())
                .detalles(detallesDTO)
                .build();
    }

    private double redondear(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
