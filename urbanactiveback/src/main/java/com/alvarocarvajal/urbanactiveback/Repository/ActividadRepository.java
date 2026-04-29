package com.alvarocarvajal.urbanactiveback.Repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.repository.CrudRepository;

import com.alvarocarvajal.urbanactiveback.Model.Actividad;
import com.alvarocarvajal.urbanactiveback.Model.Cliente;

public interface ActividadRepository extends CrudRepository<Actividad, Long> {

    List<Actividad> findByDeporte(String deporte);

    List<Actividad> findByMonitorId(Long monitorId);

    List<Actividad> findAllByReservasCliente(Cliente cliente);

    void deleteByMonitorId(Long monitorId);

    List<Actividad> findByFechaBefore(LocalDateTime fecha);
}