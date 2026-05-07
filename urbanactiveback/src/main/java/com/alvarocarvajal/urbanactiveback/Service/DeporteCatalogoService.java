package com.alvarocarvajal.urbanactiveback.Service;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.alvarocarvajal.urbanactiveback.Model.Deporte;
import com.alvarocarvajal.urbanactiveback.Repository.ActividadRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ClienteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.DeporteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.MonitorRepository;

@Service
public class DeporteCatalogoService {

    private static final Logger log = LoggerFactory.getLogger(DeporteCatalogoService.class);

    private static final List<String> DEPORTES_BASE = List.of(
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

    private final DeporteRepository deporteRepository;
    private final ClienteRepository clienteRepository;
    private final MonitorRepository monitorRepository;
    private final ActividadRepository actividadRepository;

    public DeporteCatalogoService(DeporteRepository deporteRepository,
            ClienteRepository clienteRepository,
            MonitorRepository monitorRepository,
            ActividadRepository actividadRepository) {
        this.deporteRepository = deporteRepository;
        this.clienteRepository = clienteRepository;
        this.monitorRepository = monitorRepository;
        this.actividadRepository = actividadRepository;
    }

    public List<String> obtenerTodos() {
        Map<String, String> deportes = new LinkedHashMap<>();

        DEPORTES_BASE.forEach(deporte -> agregarDeporteAlMapa(deportes, deporte));

        // Cada bloque va protegido por separado para que un problema puntual de tabla/relación
        // no deje el desplegable vacío ni haga que el frontend vuelva a la lista fija.
        try {
            deporteRepository.findAll().forEach(deporte -> agregarDeporteAlMapa(deportes, deporte.getNombre()));
        } catch (Exception e) {
            log.warn("No se pudo leer la tabla global de deportes. Se continuará con usuarios y actividades.", e);
        }

        try {
            clienteRepository.findAll().forEach(cliente -> agregarListaDeportesAlMapa(deportes, cliente.getPreferencias()));
        } catch (Exception e) {
            log.warn("No se pudieron leer las preferencias de clientes para el catálogo global.", e);
        }

        try {
            monitorRepository.findAll().forEach(monitor -> agregarListaDeportesAlMapa(deportes, monitor.getEspecialidades()));
        } catch (Exception e) {
            log.warn("No se pudieron leer las especialidades de monitores para el catálogo global.", e);
        }

        try {
            actividadRepository.findAll().forEach(actividad -> agregarDeporteAlMapa(deportes, actividad.getDeporte()));
        } catch (Exception e) {
            log.warn("No se pudieron leer los deportes de actividades para el catálogo global.", e);
        }

        // Sincroniza en la tabla global lo que haya aparecido por usuarios/actividades.
        // Si la tabla no existe todavía, no rompe la carga del desplegable.
        deportes.values().forEach(this::registrarDeporteSinRomper);

        return deportes.values().stream()
                .sorted(Comparator.comparing(this::normalizarTexto))
                .toList();
    }

    public void registrarDeportesDesdeTexto(String deportesTexto) {
        limpiarListaDeportes(deportesTexto).forEach(this::registrarDeporteSinRomper);
    }

    public String limpiarDeportesComoTexto(String deportesRaw) {
        return String.join(", ", limpiarListaDeportes(deportesRaw));
    }

    public List<String> limpiarListaDeportes(String deportesRaw) {
        if (deportesRaw == null || deportesRaw.isBlank()) {
            return List.of();
        }

        Map<String, String> valoresUnicos = new LinkedHashMap<>();

        for (String parte : deportesRaw.split("[,;|\\n]")) {
            String limpia = parte == null ? "" : parte.trim().replaceAll("\\s+", " ");
            if (limpia.isBlank()) {
                continue;
            }

            String clave = normalizarTexto(limpia);
            if (!valoresUnicos.containsKey(clave)) {
                valoresUnicos.put(clave, capitalizarTexto(limpia));
            }
        }

        return List.copyOf(valoresUnicos.values());
    }

    public String registrarDeporte(String deporteRaw) {
        String deporte = capitalizarTexto(deporteRaw == null ? "" : deporteRaw.trim().replaceAll("\\s+", " "));
        if (deporte.isBlank()) {
            return "";
        }

        String normalizado = normalizarTexto(deporte);
        try {
            deporteRepository.findByNombreNormalizado(normalizado)
                    .orElseGet(() -> deporteRepository.save(new Deporte(deporte, normalizado)));
        } catch (Exception e) {
            // La actividad/perfil no debe fallar solo porque la tabla global no haya podido escribirse.
            log.warn("No se pudo guardar '{}' en la tabla global de deportes. Se usará desde usuarios/actividades.", deporte, e);
        }
        return deporte;
    }

    public String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase();
    }

    public String capitalizarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }

        String[] partes = texto.trim().replaceAll("\\s+", " ").split(" ");
        StringBuilder resultado = new StringBuilder();

        for (String palabra : partes) {
            if (palabra.isBlank()) {
                continue;
            }

            String palabraFormateada = palabra.substring(0, 1).toUpperCase()
                    + (palabra.length() > 1 ? palabra.substring(1).toLowerCase() : "");

            if (resultado.length() > 0) {
                resultado.append(" ");
            }
            resultado.append(palabraFormateada);
        }

        return resultado.toString();
    }

    private void registrarDeporteSinRomper(String deporte) {
        registrarDeporte(deporte);
    }

    private void agregarListaDeportesAlMapa(Map<String, String> deportes, String deportesTexto) {
        limpiarListaDeportes(deportesTexto).forEach(deporte -> agregarDeporteAlMapa(deportes, deporte));
    }

    private void agregarDeporteAlMapa(Map<String, String> deportes, String deporteRaw) {
        String deporte = capitalizarTexto(deporteRaw == null ? "" : deporteRaw.trim().replaceAll("\\s+", " "));
        if (!deporte.isBlank()) {
            deportes.putIfAbsent(normalizarTexto(deporte), deporte);
        }
    }
}
