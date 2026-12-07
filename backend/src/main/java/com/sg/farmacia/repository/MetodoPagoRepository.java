package com.sg.farmacia.repository;

import com.sg.farmacia.model.MetodoPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MetodoPagoRepository extends JpaRepository<MetodoPago, Long> {

    Optional<MetodoPago> findByNombre(String nombre);

    Optional<MetodoPago> findByNombreIgnoreCase(String nombre);

    List<MetodoPago> findByActivoTrue();

    long countByActivoTrue();

    boolean existsByNombre(String nombre);

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);
}
