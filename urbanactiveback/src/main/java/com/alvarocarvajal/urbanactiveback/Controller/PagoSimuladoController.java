package com.alvarocarvajal.urbanactiveback.Controller;

import java.time.LocalDateTime;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alvarocarvajal.urbanactiveback.Model.Actividad;
import com.alvarocarvajal.urbanactiveback.Model.Cliente;
import com.alvarocarvajal.urbanactiveback.Model.Pago;
import com.alvarocarvajal.urbanactiveback.Model.Reserva;
import com.alvarocarvajal.urbanactiveback.Repository.ActividadRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ClienteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.PagoRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ReservaRepository;

import jakarta.transaction.Transactional;

@CrossOrigin
@RestController
@RequestMapping("/myapi/pago-simulado")
public class PagoSimuladoController {

    private final ActividadRepository actividadRepository;
    private final ClienteRepository clienteRepository;
    private final ReservaRepository reservaRepository;
    private final PagoRepository pagoRepository;

    public static final Logger log = LoggerFactory.getLogger(PagoSimuladoController.class);

    public PagoSimuladoController(
            ActividadRepository actividadRepository,
            ClienteRepository clienteRepository,
            ReservaRepository reservaRepository,
            PagoRepository pagoRepository) {
        this.actividadRepository = actividadRepository;
        this.clienteRepository = clienteRepository;
        this.reservaRepository = reservaRepository;
        this.pagoRepository = pagoRepository;
    }

    @Transactional
    @PostMapping("/anuncio/{actividadId}/completar/{usuarioId}")
    public ResponseEntity<?> completarReservaConAnuncio(
            @PathVariable Long actividadId,
            @PathVariable Long usuarioId) {

        Cliente cliente = clienteRepository.findById(usuarioId).orElse(null);
        Actividad actividad = actividadRepository.findById(actividadId).orElse(null);

        ResponseEntity<?> validacion = validarReserva(cliente, actividad, usuarioId);
        if (validacion != null) {
            return validacion;
        }

        if (actividad.getPrecio() > 0) {
            return ResponseEntity.badRequest()
                    .body("Esta actividad requiere pago. Debes usar el formulario de pago simulado.");
        }

        Pago pago = new Pago();
        pago.setMetodoPago("anuncio_simulado");
        pago.setEstado("completado");
        pago.setCantidad(0);
        pago = pagoRepository.save(pago);

        Reserva reserva = new Reserva();
        reserva.setCliente(cliente);
        reserva.setActividad(actividad);
        reserva.setPago(pago);
        reservaRepository.save(reserva);

        actualizarEstadoActividadTrasReserva(actividad);

        return ResponseEntity.ok("Reserva completada correctamente tras visualizar el anuncio.");
    }

    @Transactional
    @PostMapping("/tarjeta/{actividadId}/procesar/{usuarioId}")
    public ResponseEntity<?> procesarPagoConTarjeta(
            @PathVariable Long actividadId,
            @PathVariable Long usuarioId,
            @RequestBody Map<String, String> datosTarjeta) {

        Cliente cliente = clienteRepository.findById(usuarioId).orElse(null);
        Actividad actividad = actividadRepository.findById(actividadId).orElse(null);

        ResponseEntity<?> validacion = validarReserva(cliente, actividad, usuarioId);
        if (validacion != null) {
            return validacion;
        }

        if (actividad.getPrecio() <= 0) {
            return ResponseEntity.badRequest()
                    .body("Esta actividad es gratuita. Debes completar la reserva viendo el anuncio.");
        }

        String numeroTarjeta = limpiarNumeroTarjeta(datosTarjeta.get("numeroTarjeta"));
        String titular = datosTarjeta.get("titular");
        String caducidad = datosTarjeta.get("caducidad");
        String cvv = datosTarjeta.get("cvv");

        if (titular == null || titular.isBlank()) {
            return ResponseEntity.badRequest().body("El titular de la tarjeta es obligatorio.");
        }

        if (!"4242424242424242".equals(numeroTarjeta)
                || !"12/30".equals(caducidad)
                || !"123".equals(cvv)) {
            return ResponseEntity.badRequest()
                    .body("Pago simulado rechazado. Usa la tarjeta de prueba 4242 4242 4242 4242 / 12/30 / 123.");
        }

        Pago pago = new Pago();
        pago.setMetodoPago("tarjeta_simulada");
        pago.setEstado("completado");
        pago.setCantidad(actividad.getPrecio());
        pago = pagoRepository.save(pago);

        Reserva reserva = new Reserva();
        reserva.setCliente(cliente);
        reserva.setActividad(actividad);
        reserva.setPago(pago);
        reservaRepository.save(reserva);

        actualizarEstadoActividadTrasReserva(actividad);

        return ResponseEntity.ok("Pago simulado completado y reserva creada correctamente.");
    }

    private ResponseEntity<?> validarReserva(Cliente cliente, Actividad actividad, Long usuarioId) {
        if (cliente == null || actividad == null) {
            return ResponseEntity.badRequest().body("Cliente o actividad no encontrados.");
        }

        if (actividad.getFecha() == null || actividad.getFecha().isBefore(LocalDateTime.now())) {
            return ResponseEntity.badRequest()
                    .body("Esta actividad ya ha ocurrido. No es posible inscribirse en ella.");
        }

        if ("Cancelada".equalsIgnoreCase(actividad.getEstado())) {
            return ResponseEntity.badRequest()
                    .body("Esta actividad ha sido cancelada. No es posible inscribirse en ella.");
        }

        boolean yaReservado = actividad.getReservas() != null
                && actividad.getReservas().stream()
                        .anyMatch(reserva -> reserva.getCliente() != null
                                && reserva.getCliente().getId() != null
                                && reserva.getCliente().getId().equals(usuarioId));

        if (yaReservado) {
            return ResponseEntity.badRequest().body("Ya te encuentras apuntado en la actividad.");
        }

        if (reservaRepository.countByActividad(actividad) >= actividad.getMaxParticipantes()) {
            return ResponseEntity.badRequest()
                    .body("Esta actividad está llena. No es posible inscribirse en ella.");
        }

        return null;
    }

    private void actualizarEstadoActividadTrasReserva(Actividad actividad) {
        if (reservaRepository.countByActividad(actividad) >= actividad.getMaxParticipantes()) {
            actividad.setEstado("Completa");
        } else {
            actividad.setEstado("Disponible");
        }
        actividadRepository.save(actividad);
    }

    private String limpiarNumeroTarjeta(String numeroTarjeta) {
        if (numeroTarjeta == null) {
            return "";
        }
        return numeroTarjeta.replaceAll("\\s+", "").trim();
    }
}