package com.alvarocarvajal.urbanactivefront.Controller;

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
import com.alvarocarvajal.urbanactivefront.Service.DeporteCatalogoClient;

@Controller
@RequestMapping
public class ClienteController {

    private static final Logger logger = Logger.getLogger(ClienteController.class.getName());

    public final String ClienteManagerURL;
    public static final String VISTA_LOGIN = "login";
    public static final String VISTA_REGISTRO_CLIENTES = "registroClientes";
    private final RestTemplate restTemplate = new RestTemplate();
    private final DeporteCatalogoClient deporteCatalogoClient;

    public ClienteController(@Value("${clientemanager.server}") String clienteManagerURL,
            DeporteCatalogoClient deporteCatalogoClient) {
        this.ClienteManagerURL = clienteManagerURL;
        this.deporteCatalogoClient = deporteCatalogoClient;
    }

    @GetMapping("/registroClientes")
    public String registroClientes(Model model) {
        logger.info("Accediendo a la vista de registro");
        model.addAttribute("cliente", new Cliente());
        model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportes());
        return VISTA_REGISTRO_CLIENTES;
    }

    @PostMapping("/registroClientes")
    public String registrarCliente(Cliente cliente, BindingResult result, Model model) {
        cliente.setRol("cliente");
        logger.info("Registrando nuevo cliente: " + cliente.getNombre() + " " + cliente.getApellidos());
        deporteCatalogoClient.registrarDeportesDesdeTexto(cliente.getPreferencias());

        try {
            restTemplate.postForObject(ClienteManagerURL + "/myapi/cliente", cliente, Cliente.class);
            deporteCatalogoClient.registrarDeportesDesdeTexto(cliente.getPreferencias());
        } catch (HttpClientErrorException e) {
            String errorMessage = e.getResponseBodyAsString();
            logger.info("Error al registrar cliente: " + errorMessage);
            model.addAttribute("cliente", cliente);
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(cliente.getPreferencias()));
            model.addAttribute("error", errorMessage);
            return VISTA_REGISTRO_CLIENTES;
        } catch (Exception e) {
            logger.info("Error inesperado al registrar cliente: " + e.getMessage());
            model.addAttribute("cliente", cliente);
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(cliente.getPreferencias()));
            model.addAttribute("error", "No se pudo completar el registro.");
            return VISTA_REGISTRO_CLIENTES;
        }

        return VISTA_LOGIN;
    }
}