package com.alvarocarvajal.urbanactivefront.Service;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import com.alvarocarvajal.urbanactivefront.Model.Actividad;
import com.alvarocarvajal.urbanactivefront.Model.Cliente;
import com.alvarocarvajal.urbanactivefront.Model.Monitor;

@Service
public class DeporteCatalogoClient {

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

    private final String backendUrl;
    private final RestTemplate restTemplate = new RestTemplate();

    public DeporteCatalogoClient(@Value("${clientemanager.server}") String backendUrl) {
        this.backendUrl = backendUrl;
    }

    public List<String> obtenerDeportes() {
        Map<String, String> valores = new LinkedHashMap<>();
        DEPORTES_BASE.forEach(deporte -> agregarDeporte(valores, deporte));

        // Fuente principal: endpoint global del backend.
        try {
            ResponseEntity<List<String>> response = restTemplate.exchange(
                    backendUrl + "/myapi/deportes",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<String>>() {
                    });

            List<String> deportes = response.getBody();
            if (deportes != null) {
                deportes.forEach(deporte -> agregarDeporte(valores, deporte));
            }
        } catch (Exception ignored) {
            // Si el endpoint global falla, abajo se intenta rescatar desde clientes/monitores/actividades.
        }

        // Respaldo importante: aunque la tabla global falle, el desplegable seguirá enseñando
        // deportes añadidos por cualquier usuario o por cualquier actividad existente.
        obtenerDeportesDesdeUsuariosYActividades().forEach(deporte -> agregarDeporte(valores, deporte));

        return ordenarValores(valores);
    }

    public List<String> obtenerDeportesCombinados(String deportesUsuario) {
        Map<String, String> valores = new LinkedHashMap<>();
        obtenerDeportes().forEach(deporte -> agregarDeporte(valores, deporte));
        extraerDeportes(deportesUsuario).forEach(deporte -> agregarDeporte(valores, deporte));
        return ordenarValores(valores);
    }

    public List<String> extraerDeportes(String deportesTexto) {
        if (deportesTexto == null || deportesTexto.isBlank()) {
            return List.of();
        }

        Map<String, String> valores = new LinkedHashMap<>();
        for (String parte : deportesTexto.split("[,;|\\n]")) {
            agregarDeporte(valores, parte);
        }

        return List.copyOf(valores.values());
    }

    public String capitalizarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }

        String[] palabras = texto.trim().replaceAll("\\s+", " ").split(" ");
        StringBuilder resultado = new StringBuilder();

        for (String palabra : palabras) {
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

    public void registrarDeporte(String deporteRaw) {
        String deporte = capitalizarTexto(deporteRaw == null ? "" : deporteRaw.trim().replaceAll("\\s+", " "));
        if (deporte.isBlank()) {
            return;
        }

        try {
            Map<String, String> payload = new HashMap<>();
            payload.put("nombre", deporte);
            restTemplate.postForObject(backendUrl + "/myapi/deportes", new HttpEntity<>(payload), String.class);
        } catch (Exception ignored) {
            // No rompemos registro/perfil si el catálogo global no responde.
            // El backend también rescata deportes desde preferencias, especialidades y actividades.
        }
    }

    public void registrarDeportesDesdeTexto(String deportesTexto) {
        extraerDeportes(deportesTexto).forEach(this::registrarDeporte);
    }

    private List<String> obtenerDeportesDesdeUsuariosYActividades() {
        Map<String, String> valores = new LinkedHashMap<>();

        try {
            ResponseEntity<List<Cliente>> response = restTemplate.exchange(
                    backendUrl + "/myapi/cliente",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Cliente>>() {
                    });
            if (response.getBody() != null) {
                response.getBody().forEach(cliente -> extraerDeportes(cliente.getPreferencias())
                        .forEach(deporte -> agregarDeporte(valores, deporte)));
            }
        } catch (Exception ignored) {
        }

        try {
            ResponseEntity<List<Monitor>> response = restTemplate.exchange(
                    backendUrl + "/myapi/monitor",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Monitor>>() {
                    });
            if (response.getBody() != null) {
                response.getBody().forEach(monitor -> extraerDeportes(monitor.getEspecialidades())
                        .forEach(deporte -> agregarDeporte(valores, deporte)));
            }
        } catch (Exception ignored) {
        }

        try {
            ResponseEntity<List<Actividad>> response = restTemplate.exchange(
                    backendUrl + "/myapi/actividad",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Actividad>>() {
                    });
            if (response.getBody() != null) {
                response.getBody().forEach(actividad -> agregarDeporte(valores, actividad.getDeporte()));
            }
        } catch (Exception ignored) {
        }

        return List.copyOf(valores.values());
    }

    private void agregarDeporte(Map<String, String> valores, String deporteRaw) {
        String deporte = capitalizarTexto(deporteRaw == null ? "" : deporteRaw.trim().replaceAll("\\s+", " "));
        if (!deporte.isBlank()) {
            valores.putIfAbsent(normalizarTexto(deporte), deporte);
        }
    }

    private List<String> ordenarValores(Map<String, String> valores) {
        return valores.values().stream()
                .sorted(Comparator.comparing(this::normalizarTexto))
                .toList();
    }

    private String normalizarTexto(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase();
    }
}
