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
import com.alvarocarvajal.urbanactiveback.Model.Actividad;
import com.alvarocarvajal.urbanactiveback.Model.Monitor;
import com.alvarocarvajal.urbanactiveback.Repository.ActividadRepository;
import com.alvarocarvajal.urbanactiveback.Repository.MonitorRepository;
import com.alvarocarvajal.urbanactiveback.Repository.UsuarioRepository;
import com.alvarocarvajal.urbanactiveback.Service.DeporteCatalogoService;

@CrossOrigin
@RestController
@RequestMapping("/myapi/monitor")
public class MonitorController {

    private final MonitorRepository monitorRepository;
    private final UsuarioRepository usuarioRepository;
    private final ActividadRepository actividadRepository;
    private final GeocodingService geocodingService;
    private final DeporteCatalogoService deporteCatalogoService;
    public static final Logger log = LoggerFactory.getLogger(MonitorController.class);

    public MonitorController(MonitorRepository monitorRepository,
                             UsuarioRepository usuarioRepository,
                             ActividadRepository actividadRepository,
                             GeocodingService geocodingService,
                             DeporteCatalogoService deporteCatalogoService) {
        this.geocodingService = geocodingService;
        this.usuarioRepository = usuarioRepository;
        this.actividadRepository = actividadRepository;
        this.monitorRepository = monitorRepository;
        this.deporteCatalogoService = deporteCatalogoService;
    }

    @GetMapping
    public List<Monitor> getAllMonitores() {
        return (List<Monitor>) monitorRepository.findAll();
    }

    @GetMapping("/{id}")
    public Monitor getMonitorById(@PathVariable Long id) {
        return monitorRepository.findById(id).orElse(null);
    }

    @PostMapping
    public ResponseEntity<?> createMonitor(@RequestBody Monitor newMonitor) throws URISyntaxException {
        if (newMonitor.getTelefono() == null || newMonitor.getTelefono().isBlank()) {
            return ResponseEntity.badRequest().body("El teléfono es obligatorio.");
        }
        if (newMonitor.getNombre() == null || newMonitor.getNombre().isBlank()) {
            return ResponseEntity.badRequest().body("El nombre es obligatorio.");
        }
        if (newMonitor.getApellidos() == null || newMonitor.getApellidos().isBlank()) {
            return ResponseEntity.badRequest().body("Los apellidos son obligatorios.");
        }
        if (usuarioRepository.findByUsername(newMonitor.getUsername()) != null) {
            log.error("El monitor ya existe: " + newMonitor.getUsername());
            return ResponseEntity.badRequest().body("El nombre de usuario ya está en uso. Por favor, elige otro.");
        }
        if (usuarioRepository.findByEmail(newMonitor.getEmail()) != null) {
            log.error("El monitor ya existe: " + newMonitor.getEmail());
            return ResponseEntity.badRequest().body("El email ya está en uso. Por favor, elige otro.");
        }
        if (newMonitor.getPassword().length() < 8) {
            log.error("La contraseña es demasiado corta: " + newMonitor.getPassword());
            return ResponseEntity.badRequest().body("La contraseña debe tener al menos 8 caracteres.");
        }
        if (newMonitor.getUsername().length() < 5) {
            log.error("El nombre de usuario es demasiado corto: " + newMonitor.getUsername());
            return ResponseEntity.badRequest().body("El nombre de usuario debe tener al menos 5 caracteres.");
        }
        if (!newMonitor.getEmail().matches("^[A-Za-z0-9+_.-]+@(.+)$")) {
            log.error("El email no es válido: " + newMonitor.getEmail());
            return ResponseEntity.badRequest().body("El email no es válido.");
        }
        if (!newMonitor.getTelefono().matches("^[0-9]{9}$")) {
            log.error("El teléfono no es válido: " + newMonitor.getTelefono());
            return ResponseEntity.badRequest().body("El teléfono no es válido.");
        }
        if (!newMonitor.getNombre().matches("^[A-Za-zñÑáéíóúÁÉÍÓÚ ]+$")) {
            log.error("El nombre no es válido: " + newMonitor.getNombre());
            return ResponseEntity.badRequest().body("El nombre no es válido.");
        }
        if (!newMonitor.getApellidos().matches("^[A-Za-zñÑáéíóúÁÉÍÓÚ ]+$")) {
            log.error("Los apellidos no son válidos: " + newMonitor.getApellidos());
            return ResponseEntity.badRequest().body("Los apellidos no son válidos.");
        }
        if (newMonitor.getUsername().contains(" ")) {
            log.error("El nombre de usuario no puede contener espacios: " + newMonitor.getUsername());
            return ResponseEntity.badRequest().body("El nombre de usuario no puede contener espacios.");
        }

        String preferenciasLimpias = limpiarPreferencias(newMonitor.getPreferencias());
        if (preferenciasLimpias.length() > 300) {
            return ResponseEntity.badRequest().body("Has introducido demasiadas especialidades.");
        }
        registrarPreferenciasEnCatalogo(preferenciasLimpias);
        newMonitor.setPreferencias(preferenciasLimpias.isBlank() ? null : preferenciasLimpias);

        if (newMonitor.getDireccion() != null && !newMonitor.getDireccion().isEmpty()) {
            GeocodingService.Coordenadas coords = geocodingService.obtenerCoordenadas(newMonitor.getDireccion());
            if (coords != null) {
                newMonitor.setLatitud(coords.getLat());
                newMonitor.setLongitud(coords.getLon());
                log.info("Coordenadas asignadas: lat=" + coords.getLat() + ", lon=" + coords.getLon());
            } else {
                log.warn("No se pudieron obtener coordenadas para la dirección: " + newMonitor.getDireccion());
            }
        }

        Monitor savedMonitor = monitorRepository.save(newMonitor);
        log.info("Monitor creado: " + savedMonitor.getId());
        return ResponseEntity.created(new URI("/api/monitor/" + savedMonitor.getId())).body(savedMonitor);
    }

    @PutMapping("/{id}/direccion")
    public ResponseEntity<?> updateMonitorDireccion(@PathVariable Long id, @RequestBody String nuevaDireccion) {
        Monitor monitor = monitorRepository.findById(id).orElse(null);
        if (monitor == null) {
            log.error("Monitor no encontrado con ID: " + id);
            return ResponseEntity.badRequest().body("Monitor no encontrado");
        }
        monitor.setDireccion(nuevaDireccion);

        GeocodingService.Coordenadas coords = geocodingService.obtenerCoordenadas(nuevaDireccion);
        if (coords != null) {
            monitor.setLatitud(coords.getLat());
            monitor.setLongitud(coords.getLon());
            log.info("Coordenadas actualizadas: lat=" + coords.getLat() + ", lon=" + coords.getLon());
        } else {
            log.warn("No se pudieron obtener coordenadas para la dirección: " + nuevaDireccion);
        }

        monitorRepository.save(monitor);
        log.info("Dirección del monitor actualizada: " + id);
        return ResponseEntity.ok(monitor);
    }

    @PostMapping("/{monitorId}/actividades")
    public ResponseEntity<?> crearActividad(@PathVariable Long monitorId, @RequestBody Actividad nuevaActividad) {
        Monitor monitor = monitorRepository.findById(monitorId).orElse(null);
        if (monitor == null) {
            log.error("Monitor no encontrado con ID: " + monitorId);
            return ResponseEntity.badRequest().body("Monitor no encontrado");
        }

        if (nuevaActividad.getFecha() == null) {
            return ResponseEntity.badRequest().body("La fecha de la actividad no puede ser nula.");
        }

        if (nuevaActividad.getDeporte() == null || nuevaActividad.getDeporte().isBlank()) {
            return ResponseEntity.badRequest().body("El deporte es obligatorio.");
        }

        if (nuevaActividad.getFecha().isBefore(java.time.LocalDate.now().atStartOfDay())) {
            log.error("La fecha de la actividad no puede ser anterior a la fecha actual.");
            return ResponseEntity.badRequest()
                    .body("La fecha de la actividad no puede ser anterior a la fecha actual.");
        }

        if (nuevaActividad.getMaxParticipantes() <= 0) {
            log.error("El número máximo de participantes debe ser mayor que 0.");
            return ResponseEntity.badRequest().body("El número máximo de participantes debe ser mayor que 0.");
        }

        if (nuevaActividad.getPrecio() < 0) {
            log.error("El precio no puede ser negativo.");
            return ResponseEntity.badRequest().body("El precio no puede ser negativo.");
        }

        if (nuevaActividad.getDireccion() == null || nuevaActividad.getDireccion().isEmpty()) {
            log.error("La dirección es obligatoria.");
            return ResponseEntity.badRequest().body("La dirección es obligatoria.");
        }

        if (nuevaActividad.getDescripcion() == null || nuevaActividad.getDescripcion().isEmpty()) {
            log.error("La descripción es obligatoria.");
            return ResponseEntity.badRequest().body("La descripción es obligatoria.");
        }

        deporteCatalogoService.registrarSiNoExiste(nuevaActividad.getDeporte());
        nuevaActividad.setDeporte(capitalizarTexto(nuevaActividad.getDeporte()));

        nuevaActividad.setMonitor(monitor);
        nuevaActividad.setEstado("Disponible");

        if (nuevaActividad.getDireccion() != null && !nuevaActividad.getDireccion().isEmpty()) {
            GeocodingService.Coordenadas coords = geocodingService.obtenerCoordenadas(nuevaActividad.getDireccion());
            if (coords != null) {
                nuevaActividad.setLatitud(coords.getLat());
                nuevaActividad.setLongitud(coords.getLon());
                log.info("Coordenadas asignadas: lat=" + coords.getLat() + ", lon=" + coords.getLon());
            } else {
                log.warn("No se pudieron obtener coordenadas para la dirección: " + nuevaActividad.getDireccion());
            }
        }

        Actividad actividadGuardada = actividadRepository.save(nuevaActividad);
        log.info("Actividad creada con ID: " + actividadGuardada.getId() + " para el monitor: " + monitorId);

        return ResponseEntity.ok(actividadGuardada);
    }

    @GetMapping("/{monitorId}/actividades")
    public List<Actividad> getActividadesByMonitorId(@PathVariable Long monitorId) {
        Monitor monitor = monitorRepository.findById(monitorId).orElse(null);
        if (monitor == null) {
            log.error("Monitor no encontrado con ID: " + monitorId);
            return null;
        }
        return actividadRepository.findByMonitorId(monitorId);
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