package com.alvarocarvajal.urbanactivefront.Controller;

import java.util.logging.Logger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import com.alvarocarvajal.urbanactivefront.Model.Monitor;
import com.alvarocarvajal.urbanactivefront.Service.DeporteCatalogoClient;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

@Controller
@RequestMapping
public class MonitorController {

    private static final Logger logger = Logger.getLogger(ClienteController.class.getName());
    public final String ClienteManagerURL;
    public static final String VISTA_LOGIN = "login";
    public static final String VISTA_REGISTRO_MONITORES = "registroMonitores";
    private final RestTemplate restTemplate = new RestTemplate();
    private final DeporteCatalogoClient deporteCatalogoClient;

    public MonitorController(@Value("${clientemanager.server}") String clienteManagerURL,
            DeporteCatalogoClient deporteCatalogoClient) {
        this.ClienteManagerURL = clienteManagerURL;
        this.deporteCatalogoClient = deporteCatalogoClient;
    }

    @GetMapping("/registroMonitores")
    public String registroMonitores(Model model) {
        logger.info("Accediendo a la vista de registro");
        model.addAttribute("monitor", new Monitor());
        model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportes());
        return VISTA_REGISTRO_MONITORES;
    }

    @PostMapping("/registroMonitores")
    public String registrarMonitor(@Validated Monitor monitor, BindingResult result, Model model) {
        monitor.setRol("monitor"); // Asignar el rol de monitor por defecto
        logger.info("Registrando nuevo monitor: " + monitor.getNombre() + " " + monitor.getApellidos());
        deporteCatalogoClient.registrarDeportesDesdeTexto(monitor.getEspecialidades());
        try {
            restTemplate.postForObject(ClienteManagerURL + "/myapi/monitor", monitor, Monitor.class);
            deporteCatalogoClient.registrarDeportesDesdeTexto(monitor.getEspecialidades());
        } catch (HttpClientErrorException e) {
            logger.info("Error al registrar el monitor: " + e.getMessage());
            String errorMesage = e.getResponseBodyAsString();
            if (errorMesage.contains("email")) {
                result.rejectValue("email", "error.monitor", "El email ya está en uso. Por favor, elige otro.");
            } else if (errorMesage.contains("El nombre de usuario ya está en uso.")) {
                result.rejectValue("username", "error.monitor",
                        "El nombre de usuario ya está en uso. Por favor, elige otro.");
            } else if (errorMesage.contains("contraseña")) {
                result.rejectValue("password", "error.monitor",
                        "La contraseña es demasiado corta. Debe tener al menos 8 caracteres.");
            } else if (errorMesage.contains("El nombre de usuario debe tener al menos 5 caracteres")) {
                result.rejectValue("username", "error.monitor",
                        "El nombre de usuario debe tener al menos 5 caracteres.");
            } else {
                result.rejectValue("email", "error.monitor", "Error al registrar el monitor: " + errorMesage);
            }
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(monitor.getEspecialidades()));
            return VISTA_REGISTRO_MONITORES;
        }
        return VISTA_LOGIN; // Redirige a la vista de login después del registro
    }
}
