package com.alvarocarvajal.urbanactiveback.Repository;

import java.util.List;

import org.springframework.data.repository.CrudRepository;

import com.alvarocarvajal.urbanactiveback.Model.ChatMensaje;

public interface ChatMensajeRepository extends CrudRepository<ChatMensaje, Long> {

    List<ChatMensaje> findByActividadIdOrderByFechaEnvioAsc(Long actividadId);

    void deleteByActividadId(Long actividadId);
}