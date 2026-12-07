package com.sg.farmacia.service.impl;

import com.sg.farmacia.dto.metodopago.MetodoPagoRequestDTO;
import com.sg.farmacia.dto.metodopago.MetodoPagoResponseDTO;
import com.sg.farmacia.exception.BadRequestException;
import com.sg.farmacia.exception.ResourceNotFoundException;
import com.sg.farmacia.model.MetodoPago;
import com.sg.farmacia.repository.MetodoPagoRepository;
import com.sg.farmacia.service.MetodoPagoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class MetodoPagoServiceImpl implements MetodoPagoService {

    static final String METODO_POR_DEFECTO = "Efectivo";

    private final MetodoPagoRepository metodoPagoRepository;

    @Override
    @Transactional(readOnly = true)
    public List<MetodoPagoResponseDTO> listarTodos() {
        return metodoPagoRepository.findAll().stream()
                .sorted(Comparator.comparing(MetodoPago::getId))
                .map(MetodoPagoResponseDTO::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<MetodoPagoResponseDTO> listarActivos() {
        return metodoPagoRepository.findByActivoTrue().stream()
                .sorted(Comparator.comparing(MetodoPago::getId))
                .map(MetodoPagoResponseDTO::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MetodoPagoResponseDTO obtenerPorId(Long id) {
        return MetodoPagoResponseDTO.fromEntity(buscar(id));
    }

    @Override
    @Transactional
    public MetodoPagoResponseDTO crear(MetodoPagoRequestDTO dto) {
        String nombre = normalizarEspacios(dto.getNombre());
        if (metodoPagoRepository.existsByNombreIgnoreCase(nombre)) {
            throw new BadRequestException("Ya existe un método de pago con el nombre: " + nombre);
        }

        MetodoPago mp = MetodoPago.builder()
                .nombre(nombre)
                .descripcion(descripcionLimpia(dto.getDescripcion()))
                .activo(dto.getActivo() == null || dto.getActivo())
                .build();

        return MetodoPagoResponseDTO.fromEntity(metodoPagoRepository.save(mp));
    }

    @Override
    @Transactional
    public MetodoPagoResponseDTO actualizar(Long id, MetodoPagoRequestDTO dto) {
        MetodoPago mp = buscar(id);

        String nombre = normalizarEspacios(dto.getNombre());
        if (metodoPagoRepository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            throw new BadRequestException("Ya existe un método de pago con el nombre: " + nombre);
        }
        if (Boolean.FALSE.equals(dto.getActivo()) && Boolean.TRUE.equals(mp.getActivo())) {
            validarQueNoEsElUltimoActivo();
        }

        mp.setNombre(nombre);
        mp.setDescripcion(descripcionLimpia(dto.getDescripcion()));
        if (dto.getActivo() != null) {
            mp.setActivo(dto.getActivo());
        }

        return MetodoPagoResponseDTO.fromEntity(metodoPagoRepository.save(mp));
    }

    @Override
    @Transactional
    public void eliminar(Long id) {
        MetodoPago mp = buscar(id);
        if (Boolean.TRUE.equals(mp.getActivo())) {
            validarQueNoEsElUltimoActivo();
        }
        mp.setActivo(false);
        metodoPagoRepository.save(mp);
    }

    @Override
    @Transactional(readOnly = true)
    public MetodoPago resolverMetodoPago(Long id, String nombre) {
        return resolver(metodoPagoRepository, id, nombre);
    }

    /**
     * Determina el método de pago de una venta. Acepta el ID o el nombre (sin distinguir mayúsculas
     * ni tildes, y también códigos como "TARJETA" o "YAPE"). El método debe existir y estar activo:
     * ya no se crean métodos nuevos al vuelo desde una venta.
     */
    public static MetodoPago resolver(MetodoPagoRepository repo, Long id, String nombre) {
        if (id != null) {
            MetodoPago mp = repo.findById(id)
                    .orElseThrow(() -> new BadRequestException("El método de pago seleccionado no existe (ID " + id + ")."));
            return exigirActivo(mp);
        }

        if (nombre != null && !nombre.isBlank()) {
            String buscado = clave(nombre);
            if (buscado.equals("CONTADO")) buscado = clave(METODO_POR_DEFECTO);
            final String b = buscado;

            MetodoPago exacto = repo.findByNombreIgnoreCase(nombre.trim()).orElse(null);
            if (exacto != null) return exigirActivo(exacto);

            List<MetodoPago> activos = repo.findByActivoTrue();
            return activos.stream().filter(m -> clave(m.getNombre()).equals(b)).findFirst()
                    .or(() -> activos.stream().filter(m -> clave(m.getNombre()).startsWith(b)).findFirst())
                    .orElseThrow(() -> new BadRequestException(
                            "El método de pago '" + nombre.trim() + "' no existe o está inactivo."));
        }

        return repo.findByNombre(METODO_POR_DEFECTO)
                .filter(m -> Boolean.TRUE.equals(m.getActivo()))
                .or(() -> repo.findByActivoTrue().stream().findFirst())
                .orElseThrow(() -> new BadRequestException("No hay métodos de pago activos. Registre uno antes de vender."));
    }

    private static MetodoPago exigirActivo(MetodoPago mp) {
        if (!Boolean.TRUE.equals(mp.getActivo())) {
            throw new BadRequestException("El método de pago '" + mp.getNombre() + "' está inactivo.");
        }
        return mp;
    }

    /** Mayúsculas, sin tildes y sin separadores: "Tarjeta de Crédito" -> "TARJETADECREDITO". */
    static String clave(String texto) {
        String sinTildes = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private MetodoPago buscar(Long id) {
        return metodoPagoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Método de pago no encontrado con ID: " + id));
    }

    private void validarQueNoEsElUltimoActivo() {
        if (metodoPagoRepository.countByActivoTrue() <= 1) {
            throw new BadRequestException("Debe quedar al menos un método de pago activo para poder vender.");
        }
    }

    private static String normalizarEspacios(String texto) {
        return texto == null ? null : texto.trim().replaceAll("\\s+", " ");
    }

    private static String descripcionLimpia(String descripcion) {
        if (descripcion == null || descripcion.isBlank()) return null;
        return descripcion.trim();
    }
}
