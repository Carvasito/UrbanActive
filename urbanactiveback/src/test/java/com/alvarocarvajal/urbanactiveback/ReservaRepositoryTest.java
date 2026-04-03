package com.alvarocarvajal.urbanactiveback;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import com.alvarocarvajal.urbanactiveback.Model.Actividad;
import com.alvarocarvajal.urbanactiveback.Model.Cliente;
import com.alvarocarvajal.urbanactiveback.Model.Reserva;
import com.alvarocarvajal.urbanactiveback.Repository.ActividadRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ClienteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ReservaRepository;

@DataJpaTest
public class ReservaRepositoryTest {

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private ActividadRepository actividadRepository;

    @Autowired
    private ReservaRepository reservaRepository;

    @Test
    public void verificarReservaPorClienteYActividad() {
        // Crear cliente
        Cliente cliente = new Cliente();
        cliente.setNombre("Marta");
        cliente.setEmail("marta@example.com");
        cliente.setUsername("lucia123");
        cliente.setPassword("claveSegura");
        clienteRepository.save(cliente);

        // Crear actividad
        Actividad actividad = new Actividad();
        actividad.setDeporte("Pilates");
        actividad.setUbicacion("Retiro");
        actividad.setEstado("disponible");
        actividadRepository.save(actividad);

        // Crear reserva
        Reserva reserva = new Reserva();
        reserva.setCliente(cliente);
        reserva.setActividad(actividad);
        reservaRepository.save(reserva);

        // Buscar por cliente y actividad
        Reserva resultado = reservaRepository.findByClienteAndActividad(cliente, actividad);

        assertNotNull(resultado, "La reserva debería encontrarse por cliente y actividad");
        assertEquals(cliente.getEmail(), resultado.getCliente().getEmail());
        assertEquals(actividad.getDeporte(), resultado.getActividad().getDeporte());
    }
}
