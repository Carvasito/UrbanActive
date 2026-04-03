package com.alvarocarvajal.urbanactivefront.Controller;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Logger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import com.alvarocarvajal.urbanactivefront.Model.Actividad;
import com.alvarocarvajal.urbanactivefront.Model.Usuario;

@Controller
@RequestMapping("/actividad")
public class ActividadController {

    private static final Logger logger = Logger.getLogger(ActividadController.class.getName());

    public final String usuarioServiceURL;

    public static final String VISTA_INICIO = "inicio";
    public static final String VISTA_CREAR_ACTIVIDAD = "crearActividad";
    public static final String VISTA_MIS_ACTIVIDADES = "misActividades";
    public static final String VISTA_DETALLE_ACTIVIDAD = "detalleActividad";
    public static final String VISTA_EDITAR_ACTIVIDAD = "editarActividad";
    public static final String VISTA_ACTIVIDADES = "actividades";

    private RestTemplate restTemplate = new RestTemplate();

    public ActividadController(@Value("${clientemanager.server}") String clienteManagerURL) {
        this.usuarioServiceURL = clienteManagerURL;
    }

    @GetMapping("/crearActividad")
    public String crearActividad(Model model) {
        logger.info("Accediendo a la vista de crear actividad");
        model.addAttribute("actividad", new Actividad());
        model.addAttribute("currentPage", "crear");
        return VISTA_CREAR_ACTIVIDAD;
    }

    @PostMapping("/guardar")
    public String guardarActividad(
            Actividad actividad,
            BindingResult result,
            @RequestParam("imagen") MultipartFile imagen,
            @RequestParam("monitorID") Long usuarioId,
            Model model) {

        logger.info("Guardando nueva actividad: " + actividad.getDeporte());
        logger.info("Id del usuario que inicia sesión: " + usuarioId);

        if (result.hasErrors()) {
            logger.info("Errores en el formulario: " + result.getAllErrors());
            model.addAttribute("error", "Hay errores en el formulario. Por favor, corrígelos.");
            model.addAttribute("currentPage", "crear");
            return VISTA_CREAR_ACTIVIDAD;
        }

        actividad.setImagenUrl(guardarImagen(imagen));
        actividad.setEstado("Disponible");
        actividad.setPrecio(0);

        try {
            String url = usuarioServiceURL + "/myapi/monitor/" + usuarioId + "/actividades";
            restTemplate.postForObject(url, actividad, String.class);
        } catch (HttpClientErrorException e) {
            String errorMessage = e.getResponseBodyAsString();
            logger.info("Error al guardar la actividad: " + errorMessage);
            model.addAttribute("error", errorMessage);
            model.addAttribute("currentPage", "crear");
            return VISTA_CREAR_ACTIVIDAD;
        }

        List<Actividad> actividades = getActividades();
        model.addAttribute("actividades", actividades);
        model.addAttribute("currentPage", "actividades");
        return VISTA_ACTIVIDADES;
    }

    @GetMapping("/misActividades")
    public String misActividades(@RequestParam("userId") Long userId, Model model) {
        logger.info("Accediendo a la vista de mis actividades con ID: " + userId);

        Usuario usuario = (Usuario) model.getAttribute("usuario");

        if (usuario != null && "monitor".equals(usuario.getRol())) {
            logger.info("Accediendo a la vista de mis actividades del monitor con ID: " + userId);
            String url = usuarioServiceURL + "/myapi/monitor/" + userId + "/actividades";

            ResponseEntity<List<Actividad>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Actividad>>() {
                    });

            List<Actividad> actividades = response.getBody();
            model.addAttribute("actividades", actividades);
            model.addAttribute("currentPage", "perfil");
            return VISTA_MIS_ACTIVIDADES;
        } else if (usuario != null) {
            logger.info("Accediendo a la vista de mis actividades del usuario con ID: " + userId);
            String url = usuarioServiceURL + "/myapi/actividad/misActividades/" + userId;

            ResponseEntity<List<Actividad>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Actividad>>() {
                    });

            List<Actividad> actividades = response.getBody();
            model.addAttribute("actividades", actividades);
            model.addAttribute("currentPage", "perfil");
            return VISTA_MIS_ACTIVIDADES;
        }

        model.addAttribute("currentPage", "inicio");
        return VISTA_INICIO;
    }

    @GetMapping("/{id}")
    public String verActividad(@PathVariable Long id, Model model) {
        verificaciones(model, id);
        return VISTA_DETALLE_ACTIVIDAD;
    }

    @PostMapping("/{id}/reservar")
    public String reservarActividad(
            @PathVariable Long id,
            @RequestParam("usuarioId") Long usuarioId,
            Model model) {

        logger.info("Reservando actividad con ID: " + id + " para el usuario con ID: " + usuarioId);

        try {
            String url = usuarioServiceURL + "/myapi/actividad/" + id + "/reservar/" + usuarioId;
            String response = restTemplate.postForObject(url, null, String.class);
            logger.info("Respuesta del servicio: " + response);
            model.addAttribute("success", "Te has apuntado correctamente a la actividad.");
        } catch (HttpClientErrorException e) {
            String errorMessage = e.getResponseBodyAsString();
            logger.info("Error al reservar la actividad: " + errorMessage);
            model.addAttribute("error", errorMessage);
        }

        verificaciones(model, id);
        return VISTA_DETALLE_ACTIVIDAD;
    }

    @PostMapping("/{id}/cancelar")
    public String cancelarReserva(
            @PathVariable Long id,
            @RequestParam("usuarioId") Long usuarioId,
            Model model) {

        logger.info("Cancelando reserva de actividad con ID: " + id + " para el usuario con ID: " + usuarioId);

        try {
            String url = usuarioServiceURL + "/myapi/actividad/" + id + "/cancelar/" + usuarioId;
            String response = restTemplate.postForObject(url, null, String.class);
            logger.info("Respuesta del servicio: " + response);
            model.addAttribute("success", "Has cancelado correctamente la reserva.");
        } catch (HttpClientErrorException e) {
            String errorMessage = e.getResponseBodyAsString();
            logger.info("Error al cancelar la reserva: " + errorMessage);
            model.addAttribute("error", errorMessage);
        }

        verificaciones(model, id);
        return VISTA_DETALLE_ACTIVIDAD;
    }

    @GetMapping("{id}/editar")
    public String editarActividad(@PathVariable Long id, Model model) {
        logger.info("Accediendo a la vista de editar actividad con ID: " + id);
        String url = usuarioServiceURL + "/myapi/actividad/" + id;
        Actividad actividad = restTemplate.getForObject(url, Actividad.class);
        model.addAttribute("actividad", actividad);
        model.addAttribute("currentPage", "actividades");
        return VISTA_EDITAR_ACTIVIDAD;
    }

    @PostMapping("{id}/editar")
    public String editarActividad(
            @PathVariable Long id,
            Actividad actividad,
            BindingResult result,
            @RequestParam("imagen") MultipartFile imagen,
            Model model) {

        logger.info("Editando actividad con ID: " + id);

        if (result.hasErrors()) {
            logger.info("Errores en el formulario: " + result.getAllErrors());
            model.addAttribute("error", "Hay errores en el formulario. Por favor, corrígelos.");
            model.addAttribute("currentPage", "actividades");
            return VISTA_CREAR_ACTIVIDAD;
        }

        if (imagen != null && !imagen.isEmpty()) {
            actividad.setImagenUrl(guardarImagen(imagen));
        }

        actividad.setPrecio(0);

        try {
            String url = usuarioServiceURL + "/myapi/actividad/" + id + "/editar";
            restTemplate.put(url, actividad);
        } catch (Exception e) {
            logger.info("Error al editar la actividad: " + e.getMessage());
            model.addAttribute("error", "No se pudo editar la actividad. Inténtalo de nuevo.");
            model.addAttribute("currentPage", "actividades");
            return VISTA_CREAR_ACTIVIDAD;
        }

        verificaciones(model, id);
        return VISTA_DETALLE_ACTIVIDAD;
    }

    @PostMapping("{id}/cancelarActividad")
    public String cancelarActividad(@PathVariable Long id, Model model) {
        logger.info("Cancelando actividad con ID: " + id);

        try {
            String url = usuarioServiceURL + "/myapi/actividad/" + id + "/cancelarActividad";
            restTemplate.postForObject(url, null, String.class);
            logger.info("Actividad cancelada con éxito.");
            model.addAttribute("success", "Actividad cancelada correctamente.");
        } catch (HttpClientErrorException e) {
            String errorMessage = e.getResponseBodyAsString();
            model.addAttribute("error", errorMessage);
        }

        verificaciones(model, id);
        return VISTA_DETALLE_ACTIVIDAD;
    }

    @PostMapping("{id}/reabrir")
    public String reabrirActividad(@PathVariable Long id, Model model) {
        logger.info("Reabriendo actividad con ID: " + id);

        try {
            String url = usuarioServiceURL + "/myapi/actividad/" + id + "/reabrirActividad";
            restTemplate.postForObject(url, null, String.class);
            logger.info("Actividad reabierta con éxito.");
            model.addAttribute("success", "Actividad reabierta correctamente.");
        } catch (HttpClientErrorException e) {
            String errorMessage = e.getResponseBodyAsString();
            model.addAttribute("error", errorMessage);
        }

        verificaciones(model, id);
        return VISTA_DETALLE_ACTIVIDAD;
    }

    @PostMapping("{id}/eliminar")
    public String eliminarActividad(@PathVariable Long id, Model model) {
        logger.info("Eliminando actividad con ID: " + id);

        try {
            String url = usuarioServiceURL + "/myapi/actividad/" + id + "/eliminar";
            restTemplate.delete(url);
            logger.info("Actividad eliminada con éxito.");
            model.addAttribute("success", "Actividad eliminada correctamente.");
        } catch (Exception e) {
            logger.info("Error al eliminar la actividad: " + e.getMessage());
            model.addAttribute("error", "No se pudo eliminar la actividad. Inténtalo de nuevo.");
        }

        List<Actividad> actividades = getActividades();
        model.addAttribute("actividades", actividades);
        model.addAttribute("currentPage", "actividades");
        return VISTA_ACTIVIDADES;
    }

    @GetMapping("/actividades")
    public String listarActividades(
            @RequestParam(required = false) String mostrar,
            @RequestParam(required = false) String ubicacion,
            @RequestParam(required = false) String deporte,
            @RequestParam(required = false) String nivel,
            Model model) {

        LocalDateTime fechaActual = LocalDateTime.now();

        List<Actividad> actividades = getActividades();

        List<Actividad> actividadesFiltradas = actividades.stream()
                .filter(a -> {
                    if ("futuras".equalsIgnoreCase(mostrar)) {
                        return a.getFecha().isAfter(fechaActual);
                    } else if ("pasadas".equalsIgnoreCase(mostrar)) {
                        return a.getFecha().isBefore(fechaActual);
                    }
                    return true;
                })
                .filter(a -> ubicacion == null || ubicacion.isEmpty() || ubicacion.equalsIgnoreCase(a.getUbicacion()))
                .filter(a -> deporte == null || deporte.isEmpty() || deporte.equalsIgnoreCase(a.getDeporte()))
                .filter(a -> nivel == null || nivel.isEmpty() || nivel.equalsIgnoreCase(a.getNivel()))
                .toList();

        model.addAttribute("actividades", actividadesFiltradas);
        model.addAttribute("mostrar", mostrar);
        model.addAttribute("ubicacion", ubicacion);
        model.addAttribute("deporte", deporte);
        model.addAttribute("nivel", nivel);
        model.addAttribute("fechaActual", fechaActual);

        Usuario usuario = (Usuario) model.getAttribute("usuario");
        model.addAttribute("usuario", usuario);
        model.addAttribute("currentPage", "actividades");

        return VISTA_ACTIVIDADES;
    }

    public List<Actividad> getActividades() {
        String url = usuarioServiceURL + "/myapi/actividad";

        ResponseEntity<List<Actividad>> response = restTemplate.exchange(
                url,
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<Actividad>>() {
                });

        return response.getBody();
    }

    private String guardarImagen(MultipartFile imagen) {
        logger.info("Guardando imagen: " + imagen.getOriginalFilename());

        if (imagen.isEmpty()) {
            return "/Images/default.jpg";
        }

        logger.info("Guardando imagen en la carpeta uploads/");
        String uploadsDir = "src/main/resources/static/uploads/";
        File uploadsFolder = new File(uploadsDir);

        if (!uploadsFolder.exists()) {
            uploadsFolder.mkdirs();
        }

        String filename = System.currentTimeMillis() + "_" + imagen.getOriginalFilename();
        String path = uploadsDir + filename;

        try {
            Files.copy(imagen.getInputStream(), Paths.get(path), StandardCopyOption.REPLACE_EXISTING);
            return "/uploads/" + filename;
        } catch (IOException e) {
            e.printStackTrace();
            return "/Images/default.jpg";
        }
    }

    public String verificaciones(Model model, Long id) {
        String detalleUrl = usuarioServiceURL + "/myapi/actividad/" + id;
        Actividad actividad = restTemplate.getForObject(detalleUrl, Actividad.class);
        model.addAttribute("actividad", actividad);
        model.addAttribute("currentPage", "actividades");

        logger.info("Detalles de la actividad recuperados: " + actividad);

        Usuario usuario = (Usuario) model.getAttribute("usuario");
        String url2 = usuarioServiceURL + "/myapi/actividad/" + id + "/reservado/" + usuario.getId();
        logger.info("El usuario tiene el rol: " + usuario.getRol());

        try {
            if (usuario.getRol().equals("cliente")) {
                logger.info("Verificando el estado de la reserva para la actividad con ID: " + id);
                Boolean reservado = restTemplate.getForObject(url2, Boolean.class);
                logger.info("Estado de reserva: " + reservado);
                model.addAttribute("reservado", reservado);
            }
        } catch (HttpClientErrorException e) {
            logger.info("Error al verificar la reserva: " + e.getMessage());
            model.addAttribute("error", "No se pudo verificar el estado de la reserva.");
        }

        LocalDateTime fechaActual = LocalDateTime.now();
        Boolean actividadPasada = actividad.getFecha().isBefore(fechaActual);
        model.addAttribute("actividadPasada", actividadPasada);

        Boolean actividadCancelada = actividad.getEstado().equals("Cancelada");
        model.addAttribute("actividadCancelada", actividadCancelada);

        return null;
    }
}