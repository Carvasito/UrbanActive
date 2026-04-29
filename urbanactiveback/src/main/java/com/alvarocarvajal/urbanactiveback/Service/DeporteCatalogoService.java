package com.alvarocarvajal.urbanactiveback.Service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alvarocarvajal.urbanactiveback.Model.DeporteCatalogo;
import com.alvarocarvajal.urbanactiveback.Repository.DeporteCatalogoRepository;

import jakarta.annotation.PostConstruct;

@Service
public class DeporteCatalogoService {

    private static final Pattern PATRON_VALIDO = Pattern.compile("^[A-Za-zÁÉÍÓÚáéíóúÜüÑñÇç][A-Za-zÁÉÍÓÚáéíóúÜüÑñÇç\\s\\-]{1,38}[A-Za-zÁÉÍÓÚáéíóúÜüÑñÇç]$");

    private static final List<String> DEPORTES_BASE = Arrays.asList(
            "Atletismo",
            "Baloncesto",
            "Balonmano",
            "Boxeo",
            "Ciclismo",
            "Crossfit",
            "Escalada",
            "Fitness",
            "Fútbol",
            "Fútbol sala",
            "Golf",
            "Gimnasio",
            "Halterofilia",
            "Hockey",
            "Natación",
            "Pádel",
            "Pilates",
            "Running",
            "Senderismo",
            "Surf",
            "Tenis",
            "Tenis de mesa",
            "Triatlón",
            "Voleibol",
            "Yoga",
            "Zumba",
            "Kickboxing",
            "Patinaje",
            "Rugby",
            "Skate"
    );

    private final DeporteCatalogoRepository deporteCatalogoRepository;

    public DeporteCatalogoService(DeporteCatalogoRepository deporteCatalogoRepository) {
        this.deporteCatalogoRepository = deporteCatalogoRepository;
    }

    @PostConstruct
    @Transactional
    public void inicializarDeportesBase() {
        for (String deporte : DEPORTES_BASE) {
            registrarSiNoExiste(deporte);
        }
    }

    @Transactional(readOnly = true)
    public List<DeporteCatalogo> listarTodos() {
        return deporteCatalogoRepository.findAllByOrderByNombreAsc();
    }

    @Transactional
    public DeporteCatalogo registrarSiNoExiste(String nombreDeporte) {
        String nombreLimpio = limpiarNombre(nombreDeporte);
        validarNombre(nombreLimpio);

        String nombreNormalizado = normalizar(nombreLimpio);

        return deporteCatalogoRepository.findByNombreNormalizado(nombreNormalizado)
                .orElseGet(() -> deporteCatalogoRepository.save(
                        new DeporteCatalogo(formatear(nombreLimpio), nombreNormalizado)
                ));
    }

    public String limpiarNombre(String texto) {
        if (texto == null) {
            return "";
        }
        return texto.trim().replaceAll("\\s+", " ");
    }

    public void validarNombre(String nombre) {
        if (nombre.isBlank()) {
            throw new IllegalArgumentException("El deporte no puede estar vacío.");
        }

        if (!PATRON_VALIDO.matcher(nombre).matches()) {
            throw new IllegalArgumentException("Escribe un deporte válido, sin números ni símbolos raros.");
        }
    }

    public String formatear(String texto) {
        String limpio = limpiarNombre(texto);

        String[] palabras = limpio.split(" ");
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < palabras.length; i++) {
            String palabra = palabras[i];
            if (palabra.isBlank()) {
                continue;
            }

            if (palabra.contains("-")) {
                String[] trozos = palabra.split("-");
                for (int j = 0; j < trozos.length; j++) {
                    trozos[j] = capitalizar(trozos[j]);
                }
                palabra = String.join("-", trozos);
            } else {
                palabra = capitalizar(palabra);
            }

            if (i > 0) {
                sb.append(" ");
            }
            sb.append(palabra);
        }

        return sb.toString();
    }

    private String capitalizar(String texto) {
        if (texto == null || texto.isBlank()) {
            return "";
        }
        return texto.substring(0, 1).toUpperCase(Locale.ROOT) + texto.substring(1).toLowerCase(Locale.ROOT);
    }

    public String normalizar(String texto) {
        String limpio = limpiarNombre(texto).toLowerCase(Locale.ROOT);
        String sinTildes = Normalizer.normalize(limpio, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return sinTildes;
    }
}