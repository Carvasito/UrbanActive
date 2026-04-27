package com.alvarocarvajal.urbanactiveback.Controller;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.alvarocarvajal.urbanactiveback.Model.Actividad;
import com.alvarocarvajal.urbanactiveback.Model.ChatMensaje;
import com.alvarocarvajal.urbanactiveback.Model.Cliente;
import com.alvarocarvajal.urbanactiveback.Model.Usuario;
import com.alvarocarvajal.urbanactiveback.Repository.ActividadRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ChatMensajeRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ClienteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ReservaRepository;
import com.alvarocarvajal.urbanactiveback.Repository.UsuarioRepository;

@CrossOrigin
@RestController
@RequestMapping("/myapi/chat")
public class ChatController {

    private final ChatMensajeRepository chatMensajeRepository;
    private final ActividadRepository actividadRepository;
    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final ReservaRepository reservaRepository;

    public ChatController(
            ChatMensajeRepository chatMensajeRepository,
            ActividadRepository actividadRepository,
            UsuarioRepository usuarioRepository,
            ClienteRepository clienteRepository,
            ReservaRepository reservaRepository) {
        this.chatMensajeRepository = chatMensajeRepository;
        this.actividadRepository = actividadRepository;
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.reservaRepository = reservaRepository;
    }

    @GetMapping("/usuario/{usuarioId}/actividades")
    public ResponseEntity<?> obtenerActividadesDeChat(@PathVariable Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);

        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuario no encontrado.");
        }

        List<Actividad> actividades = new ArrayList<>();

        if ("monitor".equalsIgnoreCase(usuario.getRol())) {
            actividades = actividadRepository.findByMonitorId(usuarioId);
        } else if ("cliente".equalsIgnoreCase(usuario.getRol())) {
            Cliente cliente = clienteRepository.findById(usuarioId).orElse(null);
            if (cliente != null) {
                actividades = actividadRepository.findAllByReservasCliente(cliente);
            }
        }

        actividades = actividades.stream()
                .sorted(Comparator.comparing(Actividad::getFecha, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        return ResponseEntity.ok(actividades);
    }

    @GetMapping("/actividad/{actividadId}/mensajes")
    public ResponseEntity<?> obtenerMensajesDeActividad(
            @PathVariable Long actividadId,
            @RequestParam Long usuarioId) {

        Actividad actividad = actividadRepository.findById(actividadId).orElse(null);

        if (actividad == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Actividad no encontrada.");
        }

        if (!usuarioTieneAccesoAlChat(usuarioId, actividad)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("No tienes acceso al chat de esta actividad.");
        }

        List<ChatMensaje> mensajes = chatMensajeRepository.findByActividadIdOrderByFechaEnvioAsc(actividadId);
        return ResponseEntity.ok(mensajes);
    }

    @PostMapping("/actividad/{actividadId}/mensajes")
    public ResponseEntity<?> enviarMensaje(
            @PathVariable Long actividadId,
            @RequestParam Long usuarioId,
            @RequestBody(required = false) ChatMensaje mensajeEntrada) {

        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);
        Actividad actividad = actividadRepository.findById(actividadId).orElse(null);

        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuario no encontrado.");
        }

        if (actividad == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Actividad no encontrada.");
        }

        if (!usuarioTieneAccesoAlChat(usuarioId, actividad)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body("No tienes acceso al chat de esta actividad.");
        }

        if (mensajeEntrada == null || mensajeEntrada.getContenido() == null || mensajeEntrada.getContenido().isBlank()) {
            return ResponseEntity.badRequest().body("No puedes enviar un mensaje vacío.");
        }

        String contenido = mensajeEntrada.getContenido().trim();

        if (contenido.length() > 2000) {
            return ResponseEntity.badRequest().body("El mensaje es demasiado largo.");
        }

        ChatMensaje mensaje = new ChatMensaje();
        mensaje.setActividadId(actividad.getId());
        mensaje.setActividadDeporte(actividad.getDeporte());
        mensaje.setEmisorId(usuario.getId());
        mensaje.setEmisorNombre(construirNombreVisible(usuario));
        mensaje.setEmisorUsername(usuario.getUsername());
        mensaje.setEmisorRol(usuario.getRol());
        mensaje.setContenido(contenido);
        mensaje.setFechaEnvio(LocalDateTime.now());

        chatMensajeRepository.save(mensaje);

        return ResponseEntity.ok(mensaje);
    }

    private boolean usuarioTieneAccesoAlChat(Long usuarioId, Actividad actividad) {
        Usuario usuario = usuarioRepository.findById(usuarioId).orElse(null);

        if (usuario == null || actividad == null) {
            return false;
        }

        if ("monitor".equalsIgnoreCase(usuario.getRol())) {
            return actividad.getMonitor() != null
                    && actividad.getMonitor().getId() != null
                    && actividad.getMonitor().getId().equals(usuarioId);
        }

        if ("cliente".equalsIgnoreCase(usuario.getRol())) {
            Cliente cliente = clienteRepository.findById(usuarioId).orElse(null);
            if (cliente == null) {
                return false;
            }
            return reservaRepository.findByClienteAndActividad(cliente, actividad) != null;
        }

        return false;
    }

    private String construirNombreVisible(Usuario usuario) {
        String nombre = usuario.getNombre() != null ? usuario.getNombre().trim() : "";
        String apellidos = usuario.getApellidos() != null ? usuario.getApellidos().trim() : "";

        String nombreCompleto = (nombre + " " + apellidos).trim();

        if (!nombreCompleto.isBlank()) {
            return nombreCompleto;
        }

        return usuario.getUsername();
    }
}