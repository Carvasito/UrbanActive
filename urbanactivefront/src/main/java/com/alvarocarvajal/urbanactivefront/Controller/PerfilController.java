package com.alvarocarvajal.urbanactivefront.Controller;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.alvarocarvajal.urbanactivefront.Model.Cliente;
import com.alvarocarvajal.urbanactivefront.Model.Usuario;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/perfil")
public class PerfilController {

    private static final Logger logger = Logger.getLogger(PerfilController.class.getName());

    private static final List<String> DEPORTES_DISPONIBLES = List.of(
            "Fútbol",
            "Baloncesto",
            "Tenis",
            "Pádel",
            "Natación",
            "Ciclismo",
            "Running",
            "Trail running",
            "Senderismo",
            "Escalada",
            "Yoga",
            "Pilates",
            "Crossfit",
            "Fitness",
            "Boxeo",
            "Artes marciales",
            "Voleibol",
            "Balonmano",
            "Patinaje",
            "Surf"
    );

    private final String usuarioServiceURL;
    private final RestTemplate restTemplate = new RestTemplate();

    public PerfilController(@Value("${clientemanager.server}") String clienteManagerURL) {
        this.usuarioServiceURL = clienteManagerURL;
    }

    @GetMapping
    public String verPerfil(Model model, HttpSession session) {
        Usuario usuario = (Usuario) session.getAttribute("usuario");

        if (usuario == null) {
            usuario = (Usuario) model.getAttribute("usuario");
        }

        if (usuario != null) {
            try {
                String url = usuarioServiceURL + "/myapi/perfil/" + usuario.getId();
                Usuario usuarioActualizado = restTemplate.getForObject(url, Usuario.class);
                if (usuarioActualizado != null) {
                    usuario = usuarioActualizado;
                    session.setAttribute("usuario", usuarioActualizado);
                }
            } catch (Exception e) {
                logger.info("No se pudo refrescar el usuario desde backend: " + e.getMessage());
            }
            model.addAttribute("usuario", usuario);
        }

        cargarDatosFavoritosPerfil(model, usuario, null);

        model.addAttribute("currentPage", "perfil");
        return "perfil";
    }

    @PostMapping("/guardar")
    public String guardarPerfil(HttpServletRequest request, HttpSession session, Model model) {
        Usuario usuario = (Usuario) session.getAttribute("usuario");

        if (usuario == null) {
            usuario = (Usuario) model.getAttribute("usuario");
        }

        if (usuario == null) {
            model.addAttribute("error", "No se ha encontrado la sesión del usuario.");
            model.addAttribute("currentPage", "perfil");
            return "perfil";
        }

        String preferenciasFormulario = request.getParameter("preferencias");

        Map<String, String> payload = new HashMap<>();
        payload.put("nombre", request.getParameter("nombre"));
        payload.put("apellidos", request.getParameter("apellidos"));
        payload.put("email", request.getParameter("email"));
        payload.put("telefono", request.getParameter("telefono"));
        payload.put("genero", request.getParameter("genero"));
        payload.put("preferencias", preferenciasFormulario);

        String url = usuarioServiceURL + "/myapi/perfil/" + usuario.getId();

        try {
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(payload);

            ResponseEntity<Usuario> response = restTemplate.exchange(
                    url,
                    HttpMethod.PUT,
                    entity,
                    Usuario.class
            );

            Usuario usuarioActualizado = response.getBody();
            if (usuarioActualizado != null) {
                model.addAttribute("usuario", usuarioActualizado);
                session.setAttribute("usuario", usuarioActualizado);
                usuario = usuarioActualizado;
            } else {
                model.addAttribute("usuario", usuario);
            }

            cargarDatosFavoritosPerfil(model, usuario, null);
            model.addAttribute("success", "Perfil actualizado correctamente.");

        } catch (HttpClientErrorException e) {
            model.addAttribute("usuario", usuario);
            cargarDatosFavoritosPerfil(model, usuario, preferenciasFormulario);
            model.addAttribute("error", e.getResponseBodyAsString());
        } catch (Exception e) {
            model.addAttribute("usuario", usuario);
            cargarDatosFavoritosPerfil(model, usuario, preferenciasFormulario);
            model.addAttribute("error", "No se pudo actualizar el perfil.");
        }

        model.addAttribute("currentPage", "perfil");
        return "perfil";
    }

    private void cargarDatosFavoritosPerfil(Model model, Usuario usuario, String preferenciasOverride) {
        boolean esCliente = usuario != null && "cliente".equalsIgnoreCase(usuario.getRol());

        model.addAttribute("esCliente", esCliente);
        model.addAttribute("deportesDisponibles", DEPORTES_DISPONIBLES);

        if (!esCliente) {
            model.addAttribute("preferenciasUsuario", "");
            model.addAttribute("preferenciasLista", List.of());
            return;
        }

        String preferenciasTexto = preferenciasOverride;

        if (preferenciasTexto == null) {
            try {
                String urlCliente = usuarioServiceURL + "/myapi/cliente/" + usuario.getId();
                Cliente cliente = restTemplate.getForObject(urlCliente, Cliente.class);
                if (cliente != null) {
                    preferenciasTexto = cliente.getPreferencias();
                }
            } catch (Exception e) {
                logger.info("No se pudieron cargar las preferencias del cliente: " + e.getMessage());
            }
        }

        if (preferenciasTexto == null) {
            preferenciasTexto = "";
        }

        model.addAttribute("preferenciasUsuario", preferenciasTexto);
        model.addAttribute("preferenciasLista", extraerPreferencias(preferenciasTexto));
    }

    private List<String> extraerPreferencias(String preferencias) {
        if (preferencias == null || preferencias.isBlank()) {
            return List.of();
        }

        return Arrays.stream(preferencias.split("[,;|\\n]"))
                .map(String::trim)
                .filter(texto -> !texto.isBlank())
                .distinct()
                .toList();
    }
}