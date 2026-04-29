package com.alvarocarvajal.urbanactivefront.Controller;

import java.util.List;
import java.util.logging.Logger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.alvarocarvajal.urbanactivefront.Model.Cliente;

@Controller
@RequestMapping
public class ClienteController {

    private static final Logger logger = Logger.getLogger(ClienteController.class.getName());

    private static final List<String> DEPORTES_DISPONIBLES = List.of(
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

    public final String ClienteManagerURL;
    public static final String VISTA_LOGIN = "login";
    public static final String VISTA_REGISTRO_CLIENTES = "registroClientes";
    private final RestTemplate restTemplate = new RestTemplate();

    public ClienteController(@Value("${clientemanager.server}") String clienteManagerURL) {
        this.ClienteManagerURL = clienteManagerURL;
    }

    @GetMapping("/registroClientes")
    public String registroClientes(Model model) {
        logger.info("Accediendo a la vista de registro");
        model.addAttribute("cliente", new Cliente());
        model.addAttribute("deportesDisponibles", DEPORTES_DISPONIBLES);
        return VISTA_REGISTRO_CLIENTES;
    }

    @PostMapping("/registroClientes")
    public String registrarCliente(Cliente cliente, BindingResult result, Model model) {
        cliente.setRol("cliente");
        logger.info("Registrando nuevo cliente: " + cliente.getNombre() + " " + cliente.getApellidos());

        try {
            restTemplate.postForObject(ClienteManagerURL + "/myapi/cliente", cliente, Cliente.class);
        } catch (HttpClientErrorException e) {
            String errorMessage = e.getResponseBodyAsString();
            logger.info("Error al registrar cliente: " + errorMessage);
            model.addAttribute("cliente", cliente);
            model.addAttribute("deportesDisponibles", DEPORTES_DISPONIBLES);
            model.addAttribute("error", errorMessage);
            return VISTA_REGISTRO_CLIENTES;
        } catch (Exception e) {
            logger.info("Error inesperado al registrar cliente: " + e.getMessage());
            model.addAttribute("cliente", cliente);
            model.addAttribute("deportesDisponibles", DEPORTES_DISPONIBLES);
            model.addAttribute("error", "No se pudo completar el registro.");
            return VISTA_REGISTRO_CLIENTES;
        }

        return VISTA_LOGIN;
    }
}