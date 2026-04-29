package com.alvarocarvajal.urbanactiveback.Controller;

import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alvarocarvajal.urbanactiveback.Model.Cliente;
import com.alvarocarvajal.urbanactiveback.Model.Monitor;
import com.alvarocarvajal.urbanactiveback.Model.Usuario;
import com.alvarocarvajal.urbanactiveback.Repository.UsuarioRepository;
import com.alvarocarvajal.urbanactiveback.Service.DeporteCatalogoService;

@CrossOrigin
@RestController
@RequestMapping("/myapi/perfil")
public class PerfilController {

    private static final Logger log = LoggerFactory.getLogger(PerfilController.class);

    private final UsuarioRepository usuarioRepository;
    private final DeporteCatalogoService deporteCatalogoService;

    public PerfilController(UsuarioRepository usuarioRepository, DeporteCatalogoService deporteCatalogoService) {
        this.usuarioRepository = usuarioRepository;
        this.deporteCatalogoService = deporteCatalogoService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> obtenerPerfil(@PathVariable Long id) {
        Usuario usuario = usuarioRepository.findById(id).orElse(null);

        if (usuario == null) {
            return ResponseEntity.badRequest().body("Usuario no encontrado.");
        }

        return ResponseEntity.ok(usuario);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> actualizarPerfil(@PathVariable Long id, @RequestBody Map<String, String> datos) {
        Usuario usuario = usuarioRepository.findById(id).orElse(null);

        if (usuario == null) {
            return ResponseEntity.badRequest().body("Usuario no encontrado.");
        }

        String nombre = datos.get("nombre");
        String apellidos = datos.get("apellidos");
        String email = datos.get("email");
        String telefono = datos.get("telefono");
        String genero = datos.get("genero");
        String preferencias = datos.get("preferencias");

        if (nombre == null || nombre.isBlank()) {
            return ResponseEntity.badRequest().body("El nombre es obligatorio.");
        }

        if (apellidos == null || apellidos.isBlank()) {
            return ResponseEntity.badRequest().body("Los apellidos son obligatorios.");
        }

        if (email == null || email.isBlank()) {
            return ResponseEntity.badRequest().body("El email es obligatorio.");
        }

        if (telefono == null || telefono.isBlank()) {
            return ResponseEntity.badRequest().body("El teléfono es obligatorio.");
        }

        if (!email.matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            return ResponseEntity.badRequest().body("El email no es válido.");
        }

        if (!telefono.matches("^[0-9]{9}$")) {
            return ResponseEntity.badRequest().body("El teléfono debe tener 9 dígitos.");
        }

        if (!nombre.matches("^[A-Za-zñÑáéíóúÁÉÍÓÚ ]+$")) {
            return ResponseEntity.badRequest().body("El nombre no es válido.");
        }

        if (!apellidos.matches("^[A-Za-zñÑáéíóúÁÉÍÓÚ ]+$")) {
            return ResponseEntity.badRequest().body("Los apellidos no son válidos.");
        }

        Usuario otroConEseEmail = usuarioRepository.findByEmail(email);
        if (otroConEseEmail != null && !otroConEseEmail.getId().equals(usuario.getId())) {
            return ResponseEntity.badRequest().body("Ese email ya está en uso por otro usuario.");
        }

        usuario.setNombre(nombre);
        usuario.setApellidos(apellidos);
        usuario.setEmail(email);
        usuario.setTelefono(telefono);

        if (genero != null && !genero.isBlank()) {
            usuario.setGenero(genero);
        }

        if (usuario instanceof Cliente cliente) {
            String preferenciasLimpias = limpiarPreferencias(preferencias);
            if (preferenciasLimpias.length() > 300) {
                return ResponseEntity.badRequest().body("Has introducido demasiados deportes favoritos.");
            }
            registrarPreferenciasEnCatalogo(preferenciasLimpias);
            cliente.setPreferencias(preferenciasLimpias.isBlank() ? null : preferenciasLimpias);
        }

        if (usuario instanceof Monitor monitor) {
            String preferenciasLimpias = limpiarPreferencias(preferencias);
            if (preferenciasLimpias.length() > 300) {
                return ResponseEntity.badRequest().body("Has introducido demasiadas especialidades.");
            }
            registrarPreferenciasEnCatalogo(preferenciasLimpias);
            monitor.setPreferencias(preferenciasLimpias.isBlank() ? null : preferenciasLimpias);
        }

        usuarioRepository.save(usuario);
        log.info("Perfil actualizado para el usuario con ID: {}", usuario.getId());

        return ResponseEntity.ok(usuario);
    }

    private String limpiarPreferencias(String preferenciasRaw) {
        if (preferenciasRaw == null || preferenciasRaw.isBlank()) {
            return "";
        }

        Map<String, String> valoresUnicos = new LinkedHashMap<>();

        for (String parte : preferenciasRaw.split("[,;|\\n]")) {
            String limpia = parte == null ? "" : parte.trim().replaceAll("\\s+", " ");
            if (limpia.isBlank()) {
                continue;
            }

            String clave = normalizarTexto(limpia);
            if (!valoresUnicos.containsKey(clave)) {
                valoresUnicos.put(clave, capitalizarTexto(limpia));
            }
        }

        return String.join(", ", valoresUnicos.values());
    }

    private void registrarPreferenciasEnCatalogo(String preferenciasLimpias) {
        if (preferenciasLimpias == null || preferenciasLimpias.isBlank()) {
            return;
        }

        for (String deporte : preferenciasLimpias.split("[,;|\\n]")) {
            String limpio = deporte == null ? "" : deporte.trim();
            if (!limpio.isBlank()) {
                deporteCatalogoService.registrarSiNoExiste(limpio);
            }
        }
    }

    private String normalizarTexto(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase();
    }

    private String capitalizarTexto(String texto) {
        String[] partes = texto.trim().replaceAll("\\s+", " ").split(" ");
        StringBuilder resultado = new StringBuilder();

        for (int i = 0; i < partes.length; i++) {
            String palabra = partes[i];
            if (palabra.isBlank()) {
                continue;
            }

            String palabraFormateada = palabra.substring(0, 1).toUpperCase() +
                    (palabra.length() > 1 ? palabra.substring(1).toLowerCase() : "");

            if (resultado.length() > 0) {
                resultado.append(" ");
            }
            resultado.append(palabraFormateada);
        }

        return resultado.toString();
    }
}