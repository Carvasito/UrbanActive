package com.alvarocarvajal.urbanactivefront.Controller;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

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
import com.alvarocarvajal.urbanactivefront.Model.Cliente;
import com.alvarocarvajal.urbanactivefront.Model.Usuario;
import com.alvarocarvajal.urbanactivefront.Service.DeporteCatalogoClient;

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

    private final RestTemplate restTemplate = new RestTemplate();
    private final DeporteCatalogoClient deporteCatalogoClient;

    public ActividadController(@Value("${clientemanager.server}") String clienteManagerURL,
            DeporteCatalogoClient deporteCatalogoClient) {
        this.usuarioServiceURL = clienteManagerURL;
        this.deporteCatalogoClient = deporteCatalogoClient;
    }

    @GetMapping("/crearActividad")
    public String crearActividad(Model model) {
        logger.info("Accediendo a la vista de crear actividad");
        model.addAttribute("actividad", new Actividad());
        model.addAttribute("currentPage", "crear");
        model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportes());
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
            model.addAttribute("actividad", actividad);
            model.addAttribute("error", "Hay errores en el formulario. Por favor, corrígelos.");
            model.addAttribute("currentPage", "crear");
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(actividad.getDeporte()));
            return VISTA_CREAR_ACTIVIDAD;
        }

        actividad.setImagenUrl(guardarImagen(imagen));
        actividad.setEstado("Disponible");

        try {
            String url = usuarioServiceURL + "/myapi/monitor/" + usuarioId + "/actividades";
            restTemplate.postForObject(url, actividad, String.class);
            deporteCatalogoClient.registrarDeporte(actividad.getDeporte());
        } catch (HttpClientErrorException e) {
            String errorMessage = e.getResponseBodyAsString();
            logger.info("Error al guardar la actividad: " + errorMessage);
            model.addAttribute("actividad", actividad);
            model.addAttribute("error", errorMessage);
            model.addAttribute("currentPage", "crear");
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(actividad.getDeporte()));
            return VISTA_CREAR_ACTIVIDAD;
        }

        return listarActividades(null, null, null, null, null, null, model);
    }

    @GetMapping("/misActividades")
    public String misActividades(@RequestParam("userId") Long userId, Model model) {
        logger.info("Accediendo a la vista de mis actividades con ID: " + userId);

        Usuario usuario = (Usuario) model.getAttribute("usuario");

        if (usuario == null) {
            model.addAttribute("currentPage", "inicio");
            return VISTA_INICIO;
        }

        List<Actividad> actividades;

        if ("monitor".equals(usuario.getRol())) {
            String url = usuarioServiceURL + "/myapi/monitor/" + userId + "/actividades";

            ResponseEntity<List<Actividad>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Actividad>>() {
                    });

            actividades = response.getBody();
        } else {
            String url = usuarioServiceURL + "/myapi/actividad/misActividades/" + userId;

            ResponseEntity<List<Actividad>> response = restTemplate.exchange(
                    url,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Actividad>>() {
                    });

            actividades = response.getBody();
        }

        if (actividades == null) {
            actividades = List.of();
        }

        LocalDateTime ahora = LocalDateTime.now();

        actividades = actividades.stream()
                .filter(a -> a.getFecha() != null)
                .sorted(Comparator.comparing(Actividad::getFecha))
                .toList();

        List<Actividad> actividadesCanceladas = actividades.stream()
                .filter(a -> "Cancelada".equalsIgnoreCase(a.getEstado()))
                .sorted(Comparator.comparing(Actividad::getFecha).reversed())
                .toList();

        List<Actividad> actividadesPasadas = actividades.stream()
                .filter(a -> !"Cancelada".equalsIgnoreCase(a.getEstado()))
                .filter(a -> a.getFecha().isBefore(ahora))
                .sorted(Comparator.comparing(Actividad::getFecha).reversed())
                .toList();

        List<Actividad> actividadesProximas = actividades.stream()
                .filter(a -> !"Cancelada".equalsIgnoreCase(a.getEstado()))
                .filter(a -> !a.getFecha().isBefore(ahora))
                .sorted(Comparator.comparing(Actividad::getFecha))
                .toList();

        model.addAttribute("actividades", actividades);
        model.addAttribute("actividadesProximas", actividadesProximas);
        model.addAttribute("actividadesPasadas", actividadesPasadas);
        model.addAttribute("actividadesCanceladas", actividadesCanceladas);
        model.addAttribute("currentPage", "misactividades");

        return VISTA_MIS_ACTIVIDADES;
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
        model.addAttribute("currentPage", "misactividades");
        model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(actividad != null ? actividad.getDeporte() : null));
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
            actividad.setId(id);
            model.addAttribute("actividad", actividad);
            model.addAttribute("error", "Hay errores en el formulario. Por favor, corrígelos.");
            model.addAttribute("currentPage", "misactividades");
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(actividad.getDeporte()));
            return VISTA_EDITAR_ACTIVIDAD;
        }

        try {
            String detalleUrl = usuarioServiceURL + "/myapi/actividad/" + id;
            Actividad actividadActual = restTemplate.getForObject(detalleUrl, Actividad.class);

            if (actividadActual != null && (imagen == null || imagen.isEmpty())) {
                actividad.setImagenUrl(actividadActual.getImagenUrl());
            } else {
                actividad.setImagenUrl(guardarImagen(imagen));
            }

            actividad.setId(id);

            String url = usuarioServiceURL + "/myapi/actividad/" + id + "/editar";
            restTemplate.put(url, actividad);
            deporteCatalogoClient.registrarDeporte(actividad.getDeporte());

        } catch (HttpClientErrorException e) {
            logger.info("Error al editar la actividad: " + e.getResponseBodyAsString());
            actividad.setId(id);
            model.addAttribute("actividad", actividad);
            model.addAttribute("error", e.getResponseBodyAsString());
            model.addAttribute("currentPage", "misactividades");
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(actividad.getDeporte()));
            return VISTA_EDITAR_ACTIVIDAD;
        } catch (Exception e) {
            logger.info("Error al editar la actividad: " + e.getMessage());
            actividad.setId(id);
            model.addAttribute("actividad", actividad);
            model.addAttribute("error", "No se pudo editar la actividad. Inténtalo de nuevo.");
            model.addAttribute("currentPage", "misactividades");
            model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportesCombinados(actividad.getDeporte()));
            return VISTA_EDITAR_ACTIVIDAD;
        }

        verificaciones(model, id);
        model.addAttribute("success", "Actividad actualizada correctamente.");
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

        Usuario usuario = (Usuario) model.getAttribute("usuario");
        if (usuario != null) {
            return misActividades(usuario.getId(), model);
        }

        return listarActividades(null, null, null, null, null, null, model);
    }

    @GetMapping("/actividades")
    public String listarActividades(
            @RequestParam(required = false) String horario,
            @RequestParam(required = false) String ubicacion,
            @RequestParam(required = false) String deporte,
            @RequestParam(required = false) String nivel,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) String fechas,
            Model model) {

        LocalDateTime fechaActual = LocalDateTime.now();
        LocalDateTime limitePasadasListado = fechaActual.minusDays(1);

        List<Actividad> actividades = getActividades();

        List<Actividad> actividadesBase = actividades.stream()
                .filter(a -> a.getFecha() != null)
                .filter(a -> !a.getFecha().isBefore(limitePasadasListado))
                .filter(a -> coincideHorario(a.getFecha(), horario))
                .filter(a -> ubicacion == null || ubicacion.isEmpty() || ubicacion.equalsIgnoreCase(a.getUbicacion()))
                .filter(a -> deporte == null || deporte.isEmpty() || coincideTextoPlano(a.getDeporte(), deporte))
                .filter(a -> nivel == null || nivel.isEmpty() || nivel.equalsIgnoreCase(a.getNivel()))
                .filter(a -> coincideBusqueda(a, busqueda))
                .sorted(Comparator.comparing(Actividad::getFecha))
                .toList();

        Set<LocalDate> fechasSeleccionadas = parseFechasSeleccionadas(fechas);

        List<Actividad> actividadesFiltradas = actividadesBase.stream()
                .filter(a -> fechasSeleccionadas.isEmpty() || fechasSeleccionadas.contains(a.getFecha().toLocalDate()))
                .sorted(Comparator.comparing(Actividad::getFecha))
                .toList();

        String fechasSeleccionadasTexto = convertirFechasACadena(fechasSeleccionadas);
        String diasConActividadesTexto = actividadesBase.stream()
                .map(a -> a.getFecha().toLocalDate().toString())
                .distinct()
                .sorted()
                .collect(Collectors.joining(","));

        model.addAttribute("actividades", actividadesFiltradas);
        model.addAttribute("horario", horario);
        model.addAttribute("ubicacion", ubicacion);
        model.addAttribute("deporte", deporte);
        model.addAttribute("nivel", nivel);
        model.addAttribute("busqueda", busqueda);
        model.addAttribute("sugerenciasBusqueda", construirSugerenciasBusqueda(actividades));
        model.addAttribute("fechaActual", fechaActual);
        model.addAttribute("fechasSeleccionadasTexto", fechasSeleccionadasTexto);
        model.addAttribute("diasConActividadesTexto", diasConActividadesTexto);
        model.addAttribute("hayFiltroFecha", !fechasSeleccionadas.isEmpty());
        model.addAttribute("numeroFechasSeleccionadas", fechasSeleccionadas.size());
        model.addAttribute("currentPage", "actividades");
        model.addAttribute("calendarAction", "/actividad/actividades");

        cargarTextosVistaActividades(model);

        return VISTA_ACTIVIDADES;
    }

    @GetMapping("/favoritos")
    public String listarFavoritos(
            @RequestParam(required = false) String horario,
            @RequestParam(required = false) String ubicacion,
            @RequestParam(required = false) String nivel,
            @RequestParam(required = false) String busqueda,
            @RequestParam(required = false) String fechas,
            Model model) {

        Usuario usuario = (Usuario) model.getAttribute("usuario");

        boolean esCliente = usuario != null && "cliente".equalsIgnoreCase(usuario.getRol());

        String preferenciaFavorita = null;

        if (esCliente) {
            try {
                String urlCliente = usuarioServiceURL + "/myapi/cliente/" + usuario.getId();
                Cliente cliente = restTemplate.getForObject(urlCliente, Cliente.class);
                if (cliente != null) {
                    preferenciaFavorita = cliente.getPreferencias();
                }
            } catch (Exception e) {
                logger.info("No se pudo obtener la preferencia del cliente: " + e.getMessage());
            }
        }

        List<String> preferenciasLista = extraerPreferencias(preferenciaFavorita);

        Set<LocalDate> fechasSeleccionadas = parseFechasSeleccionadas(fechas);
        List<Actividad> actividadesBase = List.of();
        List<Actividad> actividadesFiltradas = List.of();

        LocalDateTime fechaActual = LocalDateTime.now();
        LocalDateTime limitePasadasListado = fechaActual.minusDays(1);

        if (esCliente && preferenciaFavorita != null && !preferenciaFavorita.isBlank()) {
            List<Actividad> actividades = getActividades();
            final String preferenciaFinal = preferenciaFavorita;

            actividadesBase = actividades.stream()
                    .filter(a -> a.getFecha() != null)
                    .filter(a -> !a.getFecha().isBefore(limitePasadasListado))
                    .filter(a -> coincideConPreferencias(a.getDeporte(), preferenciaFinal))
                    .filter(a -> coincideHorario(a.getFecha(), horario))
                    .filter(a -> ubicacion == null || ubicacion.isEmpty() || ubicacion.equalsIgnoreCase(a.getUbicacion()))
                    .filter(a -> nivel == null || nivel.isEmpty() || nivel.equalsIgnoreCase(a.getNivel()))
                    .filter(a -> coincideBusqueda(a, busqueda))
                    .sorted(Comparator.comparing(Actividad::getFecha))
                    .toList();

            actividadesFiltradas = actividadesBase.stream()
                    .filter(a -> fechasSeleccionadas.isEmpty() || fechasSeleccionadas.contains(a.getFecha().toLocalDate()))
                    .sorted(Comparator.comparing(Actividad::getFecha))
                    .toList();
        }

        String fechasSeleccionadasTexto = convertirFechasACadena(fechasSeleccionadas);
        String diasConActividadesTexto = actividadesBase.stream()
                .map(a -> a.getFecha().toLocalDate().toString())
                .distinct()
                .sorted()
                .collect(Collectors.joining(","));

        model.addAttribute("actividades", actividadesFiltradas);
        model.addAttribute("horario", horario);
        model.addAttribute("ubicacion", ubicacion);
        model.addAttribute("deporte", preferenciaFavorita);
        model.addAttribute("nivel", nivel);
        model.addAttribute("busqueda", busqueda);
        model.addAttribute("sugerenciasBusqueda", construirSugerenciasBusqueda(getActividades()));
        model.addAttribute("fechaActual", fechaActual);
        model.addAttribute("fechasSeleccionadasTexto", fechasSeleccionadasTexto);
        model.addAttribute("diasConActividadesTexto", diasConActividadesTexto);
        model.addAttribute("hayFiltroFecha", !fechasSeleccionadas.isEmpty());
        model.addAttribute("numeroFechasSeleccionadas", fechasSeleccionadas.size());
        model.addAttribute("currentPage", "favoritos");
        model.addAttribute("calendarAction", "/actividad/favoritos");

        model.addAttribute("tituloPagina", "Actividades favoritas");
        model.addAttribute("subtituloPagina", "Aquí solo aparecen las actividades relacionadas con tus deportes favoritos.");
        model.addAttribute("mostrarFiltroDeporte", false);
        model.addAttribute("preferenciaFavorita", preferenciaFavorita);
        model.addAttribute("preferenciasLista", preferenciasLista);

        if (!esCliente) {
            model.addAttribute("mensajeInfoFavoritos", "La vista de favoritos está disponible solo para clientes.");
        } else if (preferenciasLista.isEmpty()) {
            model.addAttribute("mensajeInfoFavoritos", "No has seleccionado deportes favoritos todavía.");
        } else if (actividadesFiltradas.isEmpty()) {
            model.addAttribute("mensajeInfoFavoritos", "No hay actividades disponibles para tus deportes favoritos con esos filtros.");
        }

        model.addAttribute("mensajeVacioTitulo", "No hay actividades favoritas");
        model.addAttribute("mensajeVacioTexto", "No hay resultados para tus deportes favoritos con los filtros actuales.");
        model.addAttribute("urlResetFiltros", "/actividad/favoritos");
        model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportes());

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
        if (imagen == null || imagen.isEmpty()) {
            return "/Images/default.jpg";
        }

        String uploadsDir = "uploads/";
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
            logger.info("Error guardando imagen: " + e.getMessage());
            return "/Images/default.jpg";
        }
    }

    public String verificaciones(Model model, Long id) {
        String detalleUrl = usuarioServiceURL + "/myapi/actividad/" + id;
        Actividad actividad = restTemplate.getForObject(detalleUrl, Actividad.class);
        model.addAttribute("actividad", actividad);

        Usuario usuario = (Usuario) model.getAttribute("usuario");
        boolean reservado = false;
        boolean enMisActividades = false;

        if (usuario != null) {
            if ("monitor".equals(usuario.getRol())
                    && actividad.getMonitor() != null
                    && actividad.getMonitor().getId().equals(usuario.getId())) {
                enMisActividades = true;
            }

            if ("cliente".equals(usuario.getRol())) {
                String url2 = usuarioServiceURL + "/myapi/actividad/" + id + "/reservado/" + usuario.getId();
                try {
                    reservado = Boolean.TRUE.equals(restTemplate.getForObject(url2, Boolean.class));
                    model.addAttribute("reservado", reservado);
                    if (reservado) {
                        enMisActividades = true;
                    }
                } catch (HttpClientErrorException e) {
                    model.addAttribute("error", "No se pudo verificar el estado de la reserva.");
                }
            }
        }

        model.addAttribute("currentPage", enMisActividades ? "misactividades" : "actividades");

        LocalDateTime fechaActual = LocalDateTime.now();
        Boolean actividadPasada = actividad != null && actividad.getFecha() != null && actividad.getFecha().isBefore(fechaActual);
        model.addAttribute("actividadPasada", actividadPasada);

        Boolean actividadCancelada = actividad != null && "Cancelada".equalsIgnoreCase(actividad.getEstado());
        model.addAttribute("actividadCancelada", actividadCancelada);

        return null;
    }

    private Set<LocalDate> parseFechasSeleccionadas(String fechas) {
        Set<LocalDate> resultado = new LinkedHashSet<>();

        if (fechas == null || fechas.isBlank()) {
            return resultado;
        }

        Arrays.stream(fechas.split(","))
                .map(String::trim)
                .filter(texto -> !texto.isBlank())
                .forEach(texto -> {
                    try {
                        resultado.add(LocalDate.parse(texto));
                    } catch (DateTimeParseException e) {
                        logger.info("Fecha ignorada por formato inválido: " + texto);
                    }
                });

        return resultado;
    }

    private String convertirFechasACadena(Set<LocalDate> fechasSeleccionadas) {
        return fechasSeleccionadas.stream()
                .sorted()
                .map(LocalDate::toString)
                .collect(Collectors.joining(","));
    }

    private boolean coincideConPreferencias(String deporteActividad, String preferenciasCliente) {
        if (deporteActividad == null || preferenciasCliente == null
                || deporteActividad.isBlank() || preferenciasCliente.isBlank()) {
            return false;
        }

        String deporteNormalizado = normalizarTexto(deporteActividad);

        return Arrays.stream(preferenciasCliente.split("[,;|\\n]"))
                .map(String::trim)
                .filter(texto -> !texto.isBlank())
                .map(this::normalizarTexto)
                .anyMatch(preferencia -> preferencia.equals(deporteNormalizado));
    }

    private boolean coincideHorario(LocalDateTime fechaActividad, String horario) {
        if (fechaActividad == null || horario == null || horario.isBlank()) {
            return true;
        }

        int hora = fechaActividad.getHour();

        return switch (horario.toLowerCase()) {
            case "manana" -> hora >= 8 && hora < 12;
            case "mediodia" -> hora >= 12 && hora < 18;
            case "tarde" -> hora >= 18 && hora < 22;
            default -> true;
        };
    }

    private boolean coincideBusqueda(Actividad actividad, String busqueda) {
        if (busqueda == null || busqueda.isBlank()) {
            return true;
        }

        String termino = normalizarTexto(busqueda);

        return contieneTexto(actividad.getDeporte(), termino)
                || contieneTexto(actividad.getUbicacion(), termino)
                || contieneTexto(actividad.getDireccion(), termino)
                || contieneTexto(actividad.getNivel(), termino)
                || contieneTexto(actividad.getDescripcion(), termino)
                || (actividad.getMonitor() != null && (contieneTexto(actividad.getMonitor().getNombre(), termino)
                || contieneTexto(actividad.getMonitor().getApellidos(), termino)));
    }

    private boolean contieneTexto(String texto, String terminoNormalizado) {
        if (texto == null || texto.isBlank()) {
            return false;
        }
        return normalizarTexto(texto).contains(terminoNormalizado);
    }

    private boolean coincideTextoPlano(String texto1, String texto2) {
        if (texto1 == null || texto2 == null || texto1.isBlank() || texto2.isBlank()) {
            return false;
        }
        return normalizarTexto(texto1).equals(normalizarTexto(texto2));
    }

    private String normalizarTexto(String texto) {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase();
    }

    private List<String> extraerPreferencias(String preferencias) {
        if (preferencias == null || preferencias.isBlank()) {
            return List.of();
        }

        return Arrays.stream(preferencias.split("[,;|\\n]"))
                .map(String::trim)
                .filter(texto -> !texto.isBlank())
                .distinct()
                .toList();
    }

    private List<String> construirSugerenciasBusqueda(List<Actividad> actividades) {
        Set<String> sugerencias = new LinkedHashSet<>();

        deporteCatalogoClient.obtenerDeportes().forEach(valor -> agregarSugerencia(sugerencias, valor));

        if (actividades != null) {
            actividades.forEach(actividad -> {
                agregarSugerencia(sugerencias, actividad.getDeporte());
                agregarSugerencia(sugerencias, actividad.getUbicacion());
                agregarSugerencia(sugerencias, actividad.getDireccion());
                agregarSugerencia(sugerencias, actividad.getNivel());
                if (actividad.getMonitor() != null) {
                    agregarSugerencia(sugerencias, actividad.getMonitor().getNombre());
                    agregarSugerencia(sugerencias, actividad.getMonitor().getApellidos());
                }
            });
        }

        return sugerencias.stream()
                .filter(valor -> valor != null && !valor.isBlank())
                .sorted(Comparator.comparing(this::normalizarTexto))
                .toList();
    }

    private void agregarSugerencia(Set<String> sugerencias, String valor) {
        if (valor == null || valor.isBlank()) {
            return;
        }
        String limpio = valor.trim().replaceAll("\\s+", " ");
        boolean existe = sugerencias.stream().anyMatch(actual -> normalizarTexto(actual).equals(normalizarTexto(limpio)));
        if (!existe) {
            sugerencias.add(limpio);
        }
    }

    private void cargarTextosVistaActividades(Model model) {
        model.addAttribute("tituloPagina", "Actividades disponibles");
        model.addAttribute("subtituloPagina", "Explora, filtra por horario desde el calendario y consulta las actividades en orden cronológico.");
        model.addAttribute("mostrarFiltroDeporte", true);
        model.addAttribute("mensajeVacioTitulo", "No hay actividades para esos filtros");
        model.addAttribute("mensajeVacioTexto", "Cambia el mes, selecciona otros días en el calendario o restablece los filtros para ver más opciones.");
        model.addAttribute("urlResetFiltros", "/actividad/actividades");
        model.addAttribute("preferenciasLista", List.of());
        model.addAttribute("deportesDisponibles", deporteCatalogoClient.obtenerDeportes());
        if (!model.containsAttribute("sugerenciasBusqueda")) {
            model.addAttribute("sugerenciasBusqueda", construirSugerenciasBusqueda(getActividades()));
        }
    }
}