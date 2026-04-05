package com.alvarocarvajal.urbanactivefront.Controller;

import java.util.HashMap;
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
            String url = usuarioServiceURL + "/myapi/perfil/" + usuario.getId();
            try {
                Usuario usuarioActualizado = restTemplate.getForObject(url, Usuario.class);
                model.addAttribute("usuario", usuarioActualizado);
                session.setAttribute("usuario", usuarioActualizado);
            } catch (Exception e) {
                logger.info("No se pudo refrescar el usuario desde backend: " + e.getMessage());
                model.addAttribute("usuario", usuario);
            }
        }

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

        Map<String, String> payload = new HashMap<>();
        payload.put("nombre", request.getParameter("nombre"));
        payload.put("apellidos", request.getParameter("apellidos"));
        payload.put("email", request.getParameter("email"));
        payload.put("telefono", request.getParameter("telefono"));
        payload.put("genero", request.getParameter("genero"));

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
            model.addAttribute("usuario", usuarioActualizado);
            session.setAttribute("usuario", usuarioActualizado);
            model.addAttribute("success", "Perfil actualizado correctamente.");
        } catch (HttpClientErrorException e) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("error", e.getResponseBodyAsString());
        } catch (Exception e) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("error", "No se pudo actualizar el perfil.");
        }

        model.addAttribute("currentPage", "perfil");
        return "perfil";
    }
}