package com.alvarocarvajal.urbanactiveback.Controller;

import java.time.LocalDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alvarocarvajal.urbanactiveback.Config.GeocodingService;
import com.alvarocarvajal.urbanactiveback.Model.Actividad;
import com.alvarocarvajal.urbanactiveback.Model.Cliente;
import com.alvarocarvajal.urbanactiveback.Model.Reserva;
import com.alvarocarvajal.urbanactiveback.Repository.ActividadRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ClienteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ReservaRepository;
import com.alvarocarvajal.urbanactiveback.Service.DeporteCatalogoService;

import jakarta.transaction.Transactional;

@CrossOrigin
@RestController
@RequestMapping("/myapi/actividad")
public class ActividadController {

    private final ActividadRepository actividadRepository;
    private final ClienteRepository clienteRepository;
    private final ReservaRepository reservaRepository;
    private final GeocodingService geocodingService;
    private final DeporteCatalogoService deporteCatalogoService;

    public static final Logger log = LoggerFactory.getLogger(ActividadController.class);

    public ActividadController(ActividadRepository actividadRepository, ClienteRepository clienteRepository,
            ReservaRepository reservaRepository, GeocodingService geocodingService,
            DeporteCatalogoService deporteCatalogoService) {
        this.geocodingService = geocodingService;
        this.reservaRepository = reservaRepository;
        this.clienteRepository = clienteRepository;
        this.actividadRepository = actividadRepository;
        this.deporteCatalogoService = deporteCatalogoService;
    }

    @GetMapping
    public Iterable<Actividad> getAllActividades() {
        return actividadRepository.findAll();
    }

    @GetMapping("/{id}")
    public Actividad getActividadById(@PathVariable Long id) {
        return actividadRepository.findById(id).orElse(null);
    }

    @PutMapping("/{id}/editar")
    public ResponseEntity<?> editarActividad(@PathVariable Long id, @RequestBody Actividad actividad) {
        Actividad actividadExistente = actividadRepository.findById(id).orElse(null);
        if (actividadExistente != null) {
            if (actividad.getDeporte() != null) {
                String deporteLimpio = deporteCatalogoService.registrarDeporte(actividad.getDeporte());
                if (!deporteLimpio.isBlank()) {
                    actividadExistente.setDeporte(deporteLimpio);
                }
            }
            if (actividad.getUbicacion() != null) {
                actividadExistente.setUbicacion(actividad.getUbicacion());
            }
            if (actividad.getDireccion() != null) {
                actividadExistente.setDireccion(actividad.getDireccion());
            }
            if (actividad.getNivel() != null) {
                actividadExistente.setNivel(actividad.getNivel());
            }
            if (actividad.getDescripcion() != null) {
                actividadExistente.setDescripcion(actividad.getDescripcion());
            }
            if (actividad.getImagenUrl() != null) {
                actividadExistente.setImagenUrl(actividad.getImagenUrl());
            }
            if (actividad.getMaxParticipantes() > 0) {
                actividadExistente.setMaxParticipantes(actividad.getMaxParticipantes());
            }
            if (actividad.getFecha() != null) {
                actividadExistente.setFecha(actividad.getFecha());
            }
            if (actividad.getPrecio() >= 0) {
                actividadExistente.setPrecio(actividad.getPrecio());
            }

            if (!"Cancelada".equals(actividadExistente.getEstado())) {
                if (reservaRepository.countByActividad(actividadExistente) >= actividadExistente.getMaxParticipantes()) {
                    actividadExistente.setEstado("Completa");
                } else {
                    actividadExistente.setEstado("Disponible");
                }
            }

            if (actividad.getDireccion() != null && !actividad.getDireccion().isEmpty()) {
                GeocodingService.Coordenadas coords = geocodingService.obtenerCoordenadas(actividad.getDireccion());
                if (coords != null) {
                    actividadExistente.setLatitud(coords.getLat());
                    actividadExistente.setLongitud(coords.getLon());
                    log.info("Coordenadas asignadas: lat=" + coords.getLat() + ", lon=" + coords.getLon());
                } else {
                    log.warn("No se pudieron obtener coordenadas para la dirección: " + actividad.getDireccion());
                }
            }

            actividadRepository.save(actividadExistente);
            return ResponseEntity.ok("Actividad editada correctamente.");
        } else {
            return ResponseEntity.badRequest().body("Actividad no encontrada.");
        }
    }

    @DeleteMapping("/{id}/eliminar")
    public ResponseEntity<?> eliminarActividad(@PathVariable Long id) {
        Actividad actividad = actividadRepository.findById(id).orElse(null);
        if (actividad != null) {
            borrarReservas(id);
            actividadRepository.delete(actividad);
            return ResponseEntity.ok("Actividad y sus reservas asociadas eliminadas correctamente.");
        } else {
            return ResponseEntity.badRequest().body("Actividad no encontrada.");
        }
    }

    @PostMapping("/{id}/reservar/{usuarioId}")
    public ResponseEntity<?> reservarActividad(@PathVariable Long id, @PathVariable Long usuarioId) {
        Actividad actividad = actividadRepository.findById(id).orElse(null);

        if (actividad == null) {
            return ResponseEntity.badRequest().body("Actividad no encontrada.");
        }

        if (actividad.getPrecio() <= 0) {
            return ResponseEntity.badRequest()
                    .body("Para reservar una actividad gratuita debes completar antes el anuncio.");
        }

        return ResponseEntity.badRequest()
                .body("Esta actividad requiere completar primero el pago simulado.");
    }

    @Transactional
    @PostMapping("/{id}/cancelar/{usuarioId}")
    public ResponseEntity<?> cancelarReserva(@PathVariable Long id, @PathVariable Long usuarioId) {
        Cliente cliente = clienteRepository.findById(usuarioId).orElse(null);
        Actividad actividad = actividadRepository.findById(id).orElse(null);

        if (cliente == null || actividad == null) {
            return ResponseEntity.badRequest().body("Cliente o actividad no encontrados.");
        }

        if (actividad.getFecha().isBefore(LocalDateTime.now())) {
            return ResponseEntity.badRequest()
                    .body("Esta actividad ya ha ocurrido. No es posible cancelar la inscripción.");
        }

        if ("Cancelada".equalsIgnoreCase(actividad.getEstado())) {
            return ResponseEntity.badRequest()
                    .body("Esta actividad ha sido cancelada. No es posible cancelar la inscripción.");
        }

        Reserva reserva = reservaRepository.findByClienteAndActividad(cliente, actividad);

        if (reserva != null) {
            reservaRepository.delete(reserva);

            if (reservaRepository.countByActividad(actividad) < actividad.getMaxParticipantes()) {
                actividad.setEstado("Disponible");
            } else {
                actividad.setEstado("Completa");
            }
            actividadRepository.save(actividad);

            return ResponseEntity.ok("Has cancelado tu inscripción a la actividad.");
        } else {
            return ResponseEntity.badRequest().body("No tienes una reserva activa para esta actividad.");
        }
    }

    @Transactional
    @PostMapping("/{id}/cancelarActividad")
    public ResponseEntity<?> cancelarActividad(@PathVariable Long id) {
        Actividad actividad = actividadRepository.findById(id).orElse(null);

        if (actividad == null) {
            return ResponseEntity.badRequest().body("Actividad no encontrada.");
        }

        if ("Cancelada".equalsIgnoreCase(actividad.getEstado())) {
            return ResponseEntity.badRequest().body("La actividad ya está cancelada.");
        }

        if (actividad.getFecha().isBefore(LocalDateTime.now())) {
            return ResponseEntity.badRequest().body("No se puede cancelar una actividad que ya ha ocurrido.");
        }

        borrarReservas(id);

        actividad.setEstado("Cancelada");
        actividadRepository.save(actividad);
        return ResponseEntity.ok("Actividad cancelada correctamente.");
    }

    @PostMapping("/{id}/reabrirActividad")
    public ResponseEntity<?> reabrirActividad(@PathVariable Long id) {
        Actividad actividad = actividadRepository.findById(id).orElse(null);

        if (actividad == null) {
            return ResponseEntity.badRequest().body("Actividad no encontrada.");
        }

        if (!"Cancelada".equalsIgnoreCase(actividad.getEstado())) {
            return ResponseEntity.badRequest().body("La actividad no está cancelada.");
        }

        if (reservaRepository.countByActividad(actividad) >= actividad.getMaxParticipantes()) {
            actividad.setEstado("Completa");
        } else {
            actividad.setEstado("Disponible");
        }

        actividadRepository.save(actividad);
        return ResponseEntity.ok("Actividad reabierta correctamente.");
    }

    @GetMapping("/{id}/reservado/{usuarioId}")
    public ResponseEntity<?> isReservado(@PathVariable Long id, @PathVariable Long usuarioId) {
        Cliente cliente = clienteRepository.findById(usuarioId).orElse(null);
        Actividad actividad = actividadRepository.findById(id).orElse(null);

        if (cliente == null || actividad == null) {
            return ResponseEntity.badRequest().body("Cliente o actividad no encontrados.");
        }

        boolean yaReservado = actividad.getReservas().stream()
                .anyMatch(reserva -> reserva.getCliente().getId().equals(usuarioId));

        return ResponseEntity.ok(yaReservado);
    }

    @GetMapping("/misActividades/{usuarioId}")
    public Iterable<Actividad> getActividadesByClienteId(@PathVariable Long usuarioId) {
        Cliente cliente = clienteRepository.findById(usuarioId).orElse(null);
        if (cliente != null) {
            return actividadRepository.findAllByReservasCliente(cliente);
        } else {
            return null;
        }
    }

    @Transactional
    @DeleteMapping("{id}/borrarReservas")
    public ResponseEntity<?> borrarReservas(@PathVariable Long id) {
        Actividad actividad = actividadRepository.findById(id).orElse(null);

        if (actividad == null) {
            return ResponseEntity.badRequest().body("Actividad no encontrada.");
        }

        List<Reserva> reservas = actividad.getReservas();
        if (reservas != null && !reservas.isEmpty()) {
            for (Reserva reserva : reservas) {
                reserva.setPago(null);
            }
            reservaRepository.deleteAll(reservas);
            return ResponseEntity.ok("Reservas asociadas eliminadas correctamente.");
        } else {
            return ResponseEntity.ok("No hay reservas asociadas a esta actividad.");
        }
    }
}