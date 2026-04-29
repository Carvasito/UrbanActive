package com.alvarocarvajal.urbanactiveback.Controller;

import java.net.URI;
import java.net.URISyntaxException;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alvarocarvajal.urbanactiveback.Config.GeocodingService;
import com.alvarocarvajal.urbanactiveback.Model.Cliente;
import com.alvarocarvajal.urbanactiveback.Model.Reserva;
import com.alvarocarvajal.urbanactiveback.Repository.ClienteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.UsuarioRepository;
import com.alvarocarvajal.urbanactiveback.Service.DeporteCatalogoService;

@CrossOrigin
@RestController
@RequestMapping("/myapi/cliente")
public class ClienteController {

    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final GeocodingService geocodingService;
    private final DeporteCatalogoService deporteCatalogoService;

    public static final Logger log = LoggerFactory.getLogger(ClienteController.class);

    public ClienteController(ClienteRepository clienteRepository,
                             UsuarioRepository usuarioRepository,
                             GeocodingService geocodingService,
                             DeporteCatalogoService deporteCatalogoService) {
        this.geocodingService = geocodingService;
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.deporteCatalogoService = deporteCatalogoService;
    }

    @GetMapping
    public List<Cliente> getAllClientes() {
        return (List<Cliente>) clienteRepository.findAll();
    }

    @GetMapping("/{id}")
    public Cliente getClienteById(@PathVariable Long id) {
        return clienteRepository.findById(id).orElse(null);
    }

    @PostMapping
    public ResponseEntity<?> createCliente(@RequestBody Cliente newcliente) throws URISyntaxException {
        if (newcliente.getTelefono() == null || newcliente.getTelefono().isBlank()) {
            return ResponseEntity.badRequest().body("El teléfono es obligatorio.");
        }
        if (newcliente.getNombre() == null || newcliente.getNombre().isBlank()) {
            return ResponseEntity.badRequest().body("El nombre es obligatorio.");
        }
        if (newcliente.getApellidos() == null || newcliente.getApellidos().isBlank()) {
            return ResponseEntity.badRequest().body("Los apellidos son obligatorios.");
        }

        if (usuarioRepository.findByUsername(newcliente.getUsername()) != null) {
            log.error("El cliente ya existe: " + newcliente.getUsername());
            return ResponseEntity.badRequest().body("El nombre de usuario ya está en uso. Por favor, elige otro.");
        }

        if (usuarioRepository.findByEmail(newcliente.getEmail()) != null) {
            log.error("El cliente ya existe: " + newcliente.getEmail());
            return ResponseEntity.badRequest().body("El email ya está en uso. Por favor, elige otro.");
        }

        if (newcliente.getPassword() == null || newcliente.getPassword().length() < 8) {
            log.error("La contraseña es demasiado corta.");
            return ResponseEntity.badRequest().body("La contraseña debe tener al menos 8 caracteres.");
        }

        if (newcliente.getUsername() == null || newcliente.getUsername().length() < 5) {
            log.error("El nombre de usuario es demasiado corto: " + newcliente.getUsername());
            return ResponseEntity.badRequest().body("El nombre de usuario debe tener al menos 5 caracteres.");
        }

        if (!newcliente.getEmail().matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            log.error("El email no es válido: " + newcliente.getEmail());
            return ResponseEntity.badRequest().body("El email no es válido.");
        }

        if (!newcliente.getTelefono().matches("^[0-9]{9}$")) {
            log.error("El teléfono no es válido: " + newcliente.getTelefono());
            return ResponseEntity.badRequest().body("El teléfono no es válido.");
        }

        if (!newcliente.getNombre().matches("^[A-Za-zñÑáéíóúÁÉÍÓÚ ]+$")) {
            log.error("El nombre no es válido: " + newcliente.getNombre());
            return ResponseEntity.badRequest().body("El nombre no es válido.");
        }

        if (!newcliente.getApellidos().matches("^[A-Za-zñÑáéíóúÁÉÍÓÚ ]+$")) {
            log.error("Los apellidos no son válidos: " + newcliente.getApellidos());
            return ResponseEntity.badRequest().body("Los apellidos no son válidos.");
        }

        if (newcliente.getUsername().contains(" ")) {
            log.error("El nombre de usuario no puede contener espacios: " + newcliente.getUsername());
            return ResponseEntity.badRequest().body("El nombre de usuario no puede contener espacios.");
        }

        String preferenciasLimpias = limpiarPreferencias(newcliente.getPreferencias());
        if (preferenciasLimpias.length() > 300) {
            return ResponseEntity.badRequest().body("Has introducido demasiados deportes favoritos.");
        }
        registrarPreferenciasEnCatalogo(preferenciasLimpias);
        newcliente.setPreferencias(preferenciasLimpias.isBlank() ? null : preferenciasLimpias);

        if (newcliente.getDireccion() != null && !newcliente.getDireccion().isEmpty()) {
            GeocodingService.Coordenadas coords = geocodingService
                    .obtenerCoordenadas(newcliente.getDireccion());
            if (coords != null) {
                newcliente.setLatitud(coords.getLat());
                newcliente.setLongitud(coords.getLon());
                log.info("Coordenadas asignadas: lat=" + coords.getLat() + ", lon=" + coords.getLon());
            } else {
                log.warn("No se pudieron obtener coordenadas para la dirección: " + newcliente.getDireccion());
            }
        }

        Cliente savedCliente = clienteRepository.save(newcliente);
        log.info("Cliente creado: " + savedCliente.getId());
        return ResponseEntity.created(new URI("/api/cliente/" + savedCliente.getId())).body(savedCliente);
    }

    @PutMapping("/{id}/direccion")
    public ResponseEntity<?> updateClienteDireccion(@PathVariable Long id, @RequestBody String nuevaDireccion) {
        Cliente cliente = clienteRepository.findById(id).orElse(null);
        if (cliente == null) {
            return ResponseEntity.badRequest().body("El cliente no existe");
        }

        GeocodingService.Coordenadas coords = geocodingService.obtenerCoordenadas(nuevaDireccion);
        if (coords != null) {
            cliente.setLatitud(coords.getLat());
            cliente.setLongitud(coords.getLon());
            log.info("Coordenadas asignadas: lat=" + coords.getLat() + ", lon=" + coords.getLon());
        } else {
            log.warn("No se pudieron obtener coordenadas para la dirección: " + nuevaDireccion);
        }

        cliente.setDireccion(nuevaDireccion);
        clienteRepository.save(cliente);
        return ResponseEntity.ok(cliente);
    }

    @GetMapping("/{id}/reservas")
    public List<Reserva> getReservasByClienteId(@PathVariable Long id) {
        Cliente cliente = clienteRepository.findById(id).orElse(null);
        if (cliente != null) {
            return cliente.getReservas();
        } else {
            return null;
        }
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