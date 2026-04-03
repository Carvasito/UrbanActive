package com.alvarocarvajal.urbanactiveback.Repository;

import org.springframework.data.repository.CrudRepository;

import com.alvarocarvajal.urbanactiveback.Model.Monitor;

public interface MonitorRepository extends CrudRepository<Monitor, Long> {
    // Aquí puedes definir métodos adicionales de consulta si es necesario
    // Por ejemplo, para encontrar un monitor por su nombre:
    // List<Monitor> findByNombre(String nombre);

    Monitor findByUsername(String username);
    Monitor findByEmail(String email);
}
