package com.alvarocarvajal.urbanactivefront.Controller;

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
import com.alvarocarvajal.urbanactivefront.Service.DeporteCatalogoClient;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/perfil")
public class PerfilController {

    private static final Logger logger = Logger.getLogger(PerfilController.class.getName());

    private final String usuarioServiceURL;
    private final RestTemplate restTemplate = new RestTemplate();
    private final DeporteCatalogoClient deporteCatalogoClient;

    public PerfilController(@Value("${clientemanager.server}") String clienteManagerURL,
            DeporteCatalogoClient deporteCatalogoClient) {
        this.usuarioServiceURL = clienteManagerURL;
        this.deporteCatalogoClient = deporteCatalogoClient;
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

        cargarDatosDeportesPerfil(model, usuario, null);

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

        // Guardado preventivo en el catálogo global. Así el deporte nuevo empieza
        // a estar disponible para todos aunque el usuario venga de perfil.
        deporteCatalogoClient.registrarDeportesDesdeTexto(preferenciasFormulario);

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

            deporteCatalogoClient.registrarDeportesDesdeTexto(preferenciasFormulario);
            cargarDatosDeportesPerfil(model, usuario, preferenciasFormulario);
            model.addAttribute("success", "Perfil actualizado correctamente.");

        } catch (HttpClientErrorException e) {
            model.addAttribute("usuario", usuario);
            cargarDatosDeportesPerfil(model, usuario, preferenciasFormulario);
            model.addAttribute("error", e.getResponseBodyAsString());
        } catch (Exception e) {
            model.addAttribute("usuario", usuario);
            cargarDatosDeportesPerfil(model, usuario, preferenciasFormulario);
            model.addAttribute("error", "No se pudo actualizar el perfil.");
        }

        model.addAttribute("currentPage", "perfil");
        return "perfil";
    }

    private void cargarDatosDeportesPerfil(Model model, Usuario usuario, String preferenciasOverride) {
        boolean esCliente = usuario != null && "cliente".equalsIgnoreCase(usuario.getRol());
        boolean esMonitor = usuario != null && "monitor".equalsIgnoreCase(usuario.getRol());
        boolean puedeEditarDeportes = esCliente || esMonitor;

        model.addAttribute("esCliente", esCliente);
        model.addAttribute("esMonitor", esMonitor);
        model.addAttribute("puedeEditarDeportes", puedeEditarDeportes);

        if (!puedeEditarDeportes) {
            model.addAttribute("preferenciasUsuario", "");
            model.addAttribute("preferenciasLista", List.of());
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportes());
            return;
        }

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
                        preferenciasTexto = monitor.getEspecialidades();
                    }
                }
            } catch (Exception e) {
                logger.info("No se pudieron cargar los deportes del usuario: " + e.getMessage());
            }
        }

        if (preferenciasTexto == null) {
            preferenciasTexto = "";
        }

        model.addAttribute("preferenciasUsuario", preferenciasTexto);
        model.addAttribute("preferenciasLista", deporteCatalogoClient.extraerDeportes(preferenciasTexto));
        model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(preferenciasTexto));
    }
}
