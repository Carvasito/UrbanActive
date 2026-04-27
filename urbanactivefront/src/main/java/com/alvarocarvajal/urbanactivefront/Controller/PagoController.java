package com.alvarocarvajal.urbanactivefront.Controller;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.alvarocarvajal.urbanactivefront.Model.Actividad;
import com.alvarocarvajal.urbanactivefront.Model.Usuario;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/pago")
public class PagoController {

    private static final Logger logger = Logger.getLogger(PagoController.class.getName());

    private final String usuarioServiceURL;
    private final RestTemplate restTemplate = new RestTemplate();

    public PagoController(@Value("${clientemanager.server}") String clienteManagerURL) {
        this.usuarioServiceURL = clienteManagerURL;
    }

    @GetMapping("/anuncio/{actividadId}")
    public String verAnuncio(@PathVariable Long actividadId, Model model, HttpSession session) {
        Usuario usuario = obtenerUsuario(session, model);
        if (usuario == null) {
            return "redirect:/login";
        }

        Actividad actividad = obtenerActividad(actividadId);
        if (actividad == null) {
            return "redirect:/actividad/actividades";
        }

        if (actividad.getPrecio() > 0) {
            return "redirect:/pago/actividad/" + actividadId;
        }

        cargarModeloBase(model, usuario, actividad, "actividades");
        return "anuncioReserva";
    }

    @PostMapping("/anuncio/{actividadId}/completar")
    public String completarReservaConAnuncio(@PathVariable Long actividadId, Model model, HttpSession session) {
        Usuario usuario = obtenerUsuario(session, model);
        if (usuario == null) {
            return "redirect:/login";
        }

        Actividad actividad = obtenerActividad(actividadId);
        if (actividad == null) {
            return "redirect:/actividad/actividades";
        }

        try {
            String url = usuarioServiceURL + "/myapi/pago-simulado/anuncio/" + actividadId + "/completar/" + usuario.getId();
            restTemplate.postForEntity(url, null, String.class);
            return "redirect:/actividad/" + actividadId;
        } catch (HttpClientErrorException e) {
            cargarModeloBase(model, usuario, actividad, "actividades");
            model.addAttribute("error", e.getResponseBodyAsString());
            return "anuncioReserva";
        } catch (Exception e) {
            logger.info("Error completando reserva con anuncio: " + e.getMessage());
            cargarModeloBase(model, usuario, actividad, "actividades");
            model.addAttribute("error", "No se pudo completar la reserva con anuncio.");
            return "anuncioReserva";
        }
    }

    @GetMapping("/actividad/{actividadId}")
    public String verPagoSimulado(@PathVariable Long actividadId, Model model, HttpSession session) {
        Usuario usuario = obtenerUsuario(session, model);
        if (usuario == null) {
            return "redirect:/login";
        }

        Actividad actividad = obtenerActividad(actividadId);
        if (actividad == null) {
            return "redirect:/actividad/actividades";
        }

        if (actividad.getPrecio() <= 0) {
            return "redirect:/pago/anuncio/" + actividadId;
        }

        cargarModeloBase(model, usuario, actividad, "actividades");
        model.addAttribute("tarjetaDemo", "4242 4242 4242 4242");
        model.addAttribute("caducidadDemo", "12/30");
        model.addAttribute("cvvDemo", "123");
        return "pagoSimulado";
    }

    @PostMapping("/actividad/{actividadId}/procesar")
    public String procesarPagoSimulado(
            @PathVariable Long actividadId,
            @RequestParam String numeroTarjeta,
            @RequestParam String titular,
            @RequestParam String caducidad,
            @RequestParam String cvv,
            Model model,
            HttpSession session) {

        Usuario usuario = obtenerUsuario(session, model);
        if (usuario == null) {
            return "redirect:/login";
        }

        Actividad actividad = obtenerActividad(actividadId);
        if (actividad == null) {
            return "redirect:/actividad/actividades";
        }

        Map<String, String> payload = new HashMap<>();
        payload.put("numeroTarjeta", numeroTarjeta);
        payload.put("titular", titular);
        payload.put("caducidad", caducidad);
        payload.put("cvv", cvv);

        try {
            String url = usuarioServiceURL + "/myapi/pago-simulado/tarjeta/" + actividadId + "/procesar/" + usuario.getId();
            HttpEntity<Map<String, String>> entity = new HttpEntity<>(payload);

            restTemplate.exchange(url, HttpMethod.POST, entity, String.class);

            return "redirect:/actividad/" + actividadId;
        } catch (HttpClientErrorException e) {
            cargarModeloBase(model, usuario, actividad, "actividades");
            model.addAttribute("tarjetaDemo", "4242 4242 4242 4242");
            model.addAttribute("caducidadDemo", "12/30");
            model.addAttribute("cvvDemo", "123");
            model.addAttribute("error", e.getResponseBodyAsString());
            model.addAttribute("numeroTarjeta", numeroTarjeta);
            model.addAttribute("titular", titular);
            model.addAttribute("caducidad", caducidad);
            model.addAttribute("cvv", cvv);
            return "pagoSimulado";
        } catch (Exception e) {
            logger.info("Error procesando pago simulado: " + e.getMessage());
            cargarModeloBase(model, usuario, actividad, "actividades");
            model.addAttribute("tarjetaDemo", "4242 4242 4242 4242");
            model.addAttribute("caducidadDemo", "12/30");
            model.addAttribute("cvvDemo", "123");
            model.addAttribute("error", "No se pudo completar el pago simulado.");
            model.addAttribute("numeroTarjeta", numeroTarjeta);
            model.addAttribute("titular", titular);
            model.addAttribute("caducidad", caducidad);
            model.addAttribute("cvv", cvv);
            return "pagoSimulado";
        }
    }

    private Usuario obtenerUsuario(HttpSession session, Model model) {
        Usuario usuario = (Usuario) session.getAttribute("usuario");
        if (usuario == null) {
            usuario = (Usuario) model.getAttribute("usuario");
        }
        if (usuario != null) {
            model.addAttribute("usuario", usuario);
        }
        return usuario;
    }

    private Actividad obtenerActividad(Long actividadId) {
        try {
            String url = usuarioServiceURL + "/myapi/actividad/" + actividadId;
            return restTemplate.getForObject(url, Actividad.class);
        } catch (Exception e) {
            logger.info("Error obteniendo actividad para pago: " + e.getMessage());
            return null;
        }
    }

    private void cargarModeloBase(Model model, Usuario usuario, Actividad actividad, String currentPage) {
        model.addAttribute("usuario", usuario);
        model.addAttribute("actividad", actividad);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("calendarAction", "/actividad/actividades");

        if (actividad != null && actividad.getFecha() != null) {
            model.addAttribute("diasConActividadesTexto", actividad.getFecha().toLocalDate().toString());
        } else {
            model.addAttribute("diasConActividadesTexto", "");
        }
    }
}