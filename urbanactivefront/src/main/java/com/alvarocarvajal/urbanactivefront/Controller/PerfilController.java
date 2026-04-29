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
import com.alvarocarvajal.urbanactivefront.Model.Monitor;
import com.alvarocarvajal.urbanactivefront.Model.Usuario;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/perfil")
public class PerfilController {

    private static final Logger logger = Logger.getLogger(PerfilController.class.getName());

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

        cargarDatosPreferenciasPerfil(model, usuario, null);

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

            cargarDatosPreferenciasPerfil(model, usuario, null);
            model.addAttribute("success", "Perfil actualizado correctamente.");

        } catch (HttpClientErrorException e) {
            model.addAttribute("usuario", usuario);
            cargarDatosPreferenciasPerfil(model, usuario, preferenciasFormulario);
            model.addAttribute("error", e.getResponseBodyAsString());
        } catch (Exception e) {
            model.addAttribute("usuario", usuario);
            cargarDatosPreferenciasPerfil(model, usuario, preferenciasFormulario);
            model.addAttribute("error", "No se pudo actualizar el perfil.");
        }

        model.addAttribute("currentPage", "perfil");
        return "perfil";
    }

    private void cargarDatosPreferenciasPerfil(Model model, Usuario usuario, String preferenciasOverride) {
        boolean esCliente = usuario != null && "cliente".equalsIgnoreCase(usuario.getRol());
        boolean esMonitor = usuario != null && "monitor".equalsIgnoreCase(usuario.getRol());

        model.addAttribute("esCliente", esCliente);
        model.addAttribute("esMonitor", esMonitor);
        model.addAttribute("mostrarPreferencias", esCliente || esMonitor);

        String preferenciasTexto = preferenciasOverride;

        if (preferenciasTexto == null && usuario != null) {
            try {
                if (esCliente) {
                    String urlCliente = usuarioServiceURL + "/myapi/cliente/" + usuario.getId();
                    Cliente cliente = restTemplate.getForObject(urlCliente, Cliente.class);
                    if (cliente != null) {
                        preferenciasTexto = cliente.getPreferencias();
                    }
                } else if (esMonitor) {
                    String urlMonitor = usuarioServiceURL + "/myapi/monitor/" + usuario.getId();
                    Monitor monitor = restTemplate.getForObject(urlMonitor, Monitor.class);
                    if (monitor != null) {
                        preferenciasTexto = monitor.getPreferencias();
                    }
                }
            } catch (Exception e) {
                logger.info("No se pudieron cargar las preferencias del usuario: " + e.getMessage());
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