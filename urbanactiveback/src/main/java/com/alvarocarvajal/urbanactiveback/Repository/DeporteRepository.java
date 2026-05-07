package com.alvarocarvajal.urbanactiveback.Repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.alvarocarvajal.urbanactiveback.Model.Deporte;

public interface DeporteRepository extends JpaRepository<Deporte, Long> {

    Optional<Deporte> findByNombreNormalizado(String nombreNormalizado);
}
