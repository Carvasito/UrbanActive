package com.alvarocarvajal.urbanactivefront.Controller;

import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.alvarocarvajal.urbanactivefront.Model.Actividad;
import com.alvarocarvajal.urbanactivefront.Model.ChatMensaje;
import com.alvarocarvajal.urbanactivefront.Model.Usuario;

@Controller
public class ChatController {

    private static final Logger logger = Logger.getLogger(ChatController.class.getName());

    public static final String VISTA_CHATS = "chats";

    private final RestTemplate restTemplate = new RestTemplate();
    private final String usuarioServiceURL;

    public ChatController(@Value("${clientemanager.server}") String usuarioServiceURL) {
        this.usuarioServiceURL = usuarioServiceURL;
    }

    @GetMapping("/chats")
    public String verChats(
            @RequestParam(required = false) Long actividadId,
            @RequestParam(required = false) String enviado,
            Model model) {

        String success = enviado != null ? "Mensaje enviado correctamente." : null;
        return cargarVistaChats(actividadId, model, null, success);
    }

    @PostMapping("/chats/{actividadId}/enviar")
    public String enviarMensaje(
            @PathVariable Long actividadId,
            @RequestParam("contenido") String contenido,
            Model model) {

        Usuario usuario = (Usuario) model.getAttribute("usuario");

        if (usuario == null) {
            return "redirect:/login";
        }

        if (contenido == null || contenido.isBlank()) {
            return cargarVistaChats(actividadId, model, "Escribe un mensaje antes de enviarlo.", null);
        }

        ChatMensaje mensaje = new ChatMensaje();
        mensaje.setContenido(contenido.trim());

        try {
            String url = usuarioServiceURL + "/myapi/chat/actividad/" + actividadId + "/mensajes?usuarioId=" + usuario.getId();
            restTemplate.postForEntity(url, mensaje, ChatMensaje.class);
            return "redirect:/chats?actividadId=" + actividadId + "&enviado=1";
        } catch (HttpClientErrorException e) {
            String error = e.getResponseBodyAsString();
            if (error == null || error.isBlank()) {
                error = "No se pudo enviar el mensaje.";
            }
            return cargarVistaChats(actividadId, model, error, null);
        } catch (Exception e) {
            logger.info("Error enviando mensaje: " + e.getMessage());
            return cargarVistaChats(actividadId, model, "No se pudo enviar el mensaje.", null);
        }
    }

    private String cargarVistaChats(Long actividadId, Model model, String error, String success) {
        Usuario usuario = (Usuario) model.getAttribute("usuario");

        if (usuario == null) {
            return "redirect:/login";
        }

        List<Actividad> actividadesChat = obtenerActividadesChat(usuario.getId());

        if (actividadesChat == null) {
            actividadesChat = List.of();
        }

        actividadesChat = actividadesChat.stream()
                .sorted(Comparator.comparing(Actividad::getFecha, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        Long actividadSeleccionadaId = null;

        if (!actividadesChat.isEmpty()) {
            boolean existeSeleccion = actividadId != null
                    && actividadesChat.stream().anyMatch(a -> a.getId() != null && a.getId().equals(actividadId));

            if (existeSeleccion) {
                actividadSeleccionadaId = actividadId;
            } else {
                actividadSeleccionadaId = actividadesChat.get(0).getId();
            }
        }

        Actividad actividadSeleccionada = null;
        List<ChatMensaje> mensajesChat = List.of();

        if (actividadSeleccionadaId != null) {
            actividadSeleccionada = obtenerDetalleActividad(actividadSeleccionadaId);
            mensajesChat = obtenerMensajesDeActividad(actividadSeleccionadaId, usuario.getId());
            if (mensajesChat == null) {
                mensajesChat = List.of();
            }
        }

        String diasConActividadesTexto = actividadesChat.stream()
                .filter(a -> a.getFecha() != null)
                .map(a -> a.getFecha().toLocalDate().toString())
                .distinct()
                .sorted()
                .collect(Collectors.joining(","));

        model.addAttribute("actividadesChat", actividadesChat);
        model.addAttribute("actividadSeleccionada", actividadSeleccionada);
        model.addAttribute("mensajesChat", mensajesChat);
        model.addAttribute("diasConActividadesTexto", diasConActividadesTexto);
        model.addAttribute("currentPage", "chats");
        model.addAttribute("calendarAction", "/chats");

        if (error != null && !error.isBlank()) {
            model.addAttribute("error", error);
        }

        if (success != null && !success.isBlank()) {
            model.addAttribute("success", success);
        }

        return VISTA_CHATS;
    }

    private List<Actividad> obtenerActividadesChat(Long usuarioId) {
        try {
            String url = usuarioServiceURL + "/myapi/chat/usuario/" + usuarioId + "/actividades";

            ResponseEntity<List<Actividad>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Actividad>>() {
                    });

            return response.getBody();
        } catch (Exception e) {
            logger.info("Error obteniendo actividades de chat: " + e.getMessage());
            return List.of();
        }
    }

    private Actividad obtenerDetalleActividad(Long actividadId) {
        try {
            String url = usuarioServiceURL + "/myapi/actividad/" + actividadId;
            return restTemplate.getForObject(url, Actividad.class);
        } catch (Exception e) {
            logger.info("Error obteniendo detalle de actividad para chat: " + e.getMessage());
            return null;
        }
    }

    private List<ChatMensaje> obtenerMensajesDeActividad(Long actividadId, Long usuarioId) {
        try {
            String url = usuarioServiceURL + "/myapi/chat/actividad/" + actividadId + "/mensajes?usuarioId=" + usuarioId;

            ResponseEntity<List<ChatMensaje>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<ChatMensaje>>() {
                    });

            return response.getBody();
        } catch (Exception e) {
            logger.info("Error obteniendo mensajes del chat: " + e.getMessage());
            return List.of();
        }
    }
}