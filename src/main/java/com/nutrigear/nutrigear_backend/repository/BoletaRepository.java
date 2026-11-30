package com.nutrigear.nutrigear_backend.repository;

import com.nutrigear.nutrigear_backend.model.Boleta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BoletaRepository extends JpaRepository<Boleta, Long> {

    // Boletas de un cliente (por el email de su usuario), de la más nueva a la más antigua
    List<Boleta> findByUsuarioEmailOrderByFechaDesc(String email);

    // Todas las boletas, de la más nueva a la más antigua
    List<Boleta> findAllByOrderByFechaDesc();
}
