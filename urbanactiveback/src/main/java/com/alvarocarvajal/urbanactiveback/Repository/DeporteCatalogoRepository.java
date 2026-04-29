package com.alvarocarvajal.urbanactiveback.Repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.alvarocarvajal.urbanactiveback.Model.DeporteCatalogo;

public interface DeporteCatalogoRepository extends JpaRepository<DeporteCatalogo, Long> {

    Optional<DeporteCatalogo> findByNombreNormalizado(String nombreNormalizado);

    List<DeporteCatalogo> findAllByOrderByNombreAsc();
}
