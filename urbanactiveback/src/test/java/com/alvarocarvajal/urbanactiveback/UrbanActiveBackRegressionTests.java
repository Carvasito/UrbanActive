package com.alvarocarvajal.urbanactiveback;

import static org.assertj.core.api.Assertions.assertThat;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import com.alvarocarvajal.urbanactiveback.Config.GeocodingService;
import com.alvarocarvajal.urbanactiveback.Model.Actividad;
import com.alvarocarvajal.urbanactiveback.Model.ChatMensaje;
import com.alvarocarvajal.urbanactiveback.Model.Cliente;
import com.alvarocarvajal.urbanactiveback.Model.Monitor;
import com.alvarocarvajal.urbanactiveback.Model.Pago;
import com.alvarocarvajal.urbanactiveback.Model.Reserva;
import com.alvarocarvajal.urbanactiveback.Repository.ActividadRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ChatMensajeRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ClienteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.DeporteRepository;
import com.alvarocarvajal.urbanactiveback.Repository.MonitorRepository;
import com.alvarocarvajal.urbanactiveback.Repository.PagoRepository;
import com.alvarocarvajal.urbanactiveback.Repository.ReservaRepository;
import com.alvarocarvajal.urbanactiveback.Repository.UsuarioRepository;
import com.alvarocarvajal.urbanactiveback.Service.DeporteCatalogoService;
import com.alvarocarvajal.urbanactiveback.Tasks.LimpiezaActividadesProgramada;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class UrbanActiveBackRegressionTests {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private DeporteCatalogoService deporteCatalogoService;

    @Autowired
    private DeporteRepository deporteRepository;

    @Autowired
    private ClienteRepository clienteRepository;

    @Autowired
    private MonitorRepository monitorRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ActividadRepository actividadRepository;

    @Autowired
    private ReservaRepository reservaRepository;

    @Autowired
    private PagoRepository pagoRepository;

    @Autowired
    private ChatMensajeRepository chatMensajeRepository;

    @Autowired
    private LimpiezaActividadesProgramada limpiezaActividadesProgramada;

    /**
     * Sustituye el servicio real de geocodificación solo durante los tests.
     * Así evitamos llamadas externas a OpenStreetMap y también evitamos Mockito,
     * que puede fallar con Java 25 por la versión de Byte Buddy usada por Spring Boot 3.4.4.
     */
    @TestConfiguration
    static class GeocodingTestConfig {
        @Bean
        @Primary
        GeocodingService geocodingService() {
            return new GeocodingService() {
                @Override
                public Coordenadas obtenerCoordenadas(String direccion) {
                    Coordenadas coords = new Coordenadas();
                    coords.setLat("40.4168");
                    coords.setLon("-3.7038");
                    return coords;
                }
            };
        }
    }

    @BeforeEach
    void limpiarBaseDeDatos() {
        chatMensajeRepository.deleteAll();
        reservaRepository.deleteAll();
        pagoRepository.deleteAll();
        actividadRepository.deleteAll();
        clienteRepository.deleteAll();
        monitorRepository.deleteAll();
        usuarioRepository.deleteAll();
        deporteRepository.deleteAll();
    }

    @Test
    @DisplayName("El catálogo global normaliza, capitaliza y evita duplicados aunque el usuario escriba raro")
    void catalogoGlobalNormalizaYEvitaDuplicados() {
        deporteCatalogoService.registrarDeportesDesdeTexto("  ajedrez  , AJEDREZ; pádel | parkour\nPARKOUR ");

        List<String> deportes = deporteCatalogoService.obtenerTodos();

        assertThat(deportes).contains("Ajedrez", "Pádel", "Parkour");
        assertThat(deportes.stream().filter("Ajedrez"::equals).count()).isEqualTo(1);
        assertThat(deportes.stream().filter("Parkour"::equals).count()).isEqualTo(1);
        assertThat(deporteRepository.findByNombreNormalizado("ajedrez")).isPresent();
        assertThat(deporteRepository.findByNombreNormalizado("padel")).isPresent();
    }

    @Test
    @DisplayName("Registrar un cliente con deportes nuevos los publica en el catálogo común")
    void registroClientePublicaDeportesNuevosEnCatalogoGlobal() {
        Cliente cliente = clienteValido("cliente01", "cliente01@urbanactive.test");
        cliente.setPreferencias(" ajedrez | parkour , AJEDREZ ");

        ResponseEntity<Cliente> response = restTemplate.postForEntity(url("/myapi/cliente"), cliente, Cliente.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getPreferencias()).isEqualTo("Ajedrez, Parkour");
        assertThat(clienteRepository.findByUsername("cliente01").getPreferencias()).isEqualTo("Ajedrez, Parkour");
        assertThat(obtenerDeportesPorHttp()).contains("Ajedrez", "Parkour");
    }

    @Test
    @DisplayName("Registrar un monitor con especialidades nuevas también alimenta el catálogo común")
    void registroMonitorPublicaEspecialidadesNuevasEnCatalogoGlobal() {
        Monitor monitor = monitorValido("monitor01", "monitor01@urbanactive.test");
        monitor.setEspecialidades("calistenia, skate; CALISTENIA");

        ResponseEntity<Monitor> response = restTemplate.postForEntity(url("/myapi/monitor"), monitor, Monitor.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getEspecialidades()).isEqualTo("Calistenia, Skate");
        assertThat(monitorRepository.findByUsername("monitor01").getEspecialidades()).isEqualTo("Calistenia, Skate");
        assertThat(obtenerDeportesPorHttp()).contains("Calistenia", "Skate");
    }

    @Test
    @DisplayName("Actualizar el perfil de un cliente conserva datos obligatorios y añade nuevos deportes al catálogo")
    void actualizarPerfilClienteMantieneDatosYActualizaCatalogo() {
        Cliente cliente = clienteRepository.save(clienteValido("cliente02", "cliente02@urbanactive.test"));

        Map<String, String> payload = Map.of(
                "nombre", "Juan",
                "apellidos", "Muñoz Castilla",
                "email", "cliente02-nuevo@urbanactive.test",
                "telefono", "600111222",
                "genero", "Masculino",
                "preferencias", "bádminton, ajedrez, BADMINTON");

        ResponseEntity<Cliente> response = restTemplate.exchange(
                url("/myapi/perfil/" + cliente.getId()),
                HttpMethod.PUT,
                new HttpEntity<>(payload),
                Cliente.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        Cliente guardado = clienteRepository.findById(cliente.getId()).orElseThrow();
        assertThat(guardado.getEmail()).isEqualTo("cliente02-nuevo@urbanactive.test");
        assertThat(guardado.getTelefono()).isEqualTo("600111222");
        assertThat(guardado.getPreferencias()).isEqualTo("Bádminton, Ajedrez");
        assertThat(obtenerDeportesPorHttp()).contains("Bádminton", "Ajedrez");
    }

    @Test
    @DisplayName("Crear y editar actividad con deporte nuevo actualiza el catálogo y mantiene estado/validaciones")
    void crearYEditarActividadActualizaCatalogo() {
        Monitor monitor = monitorRepository.save(monitorValido("monitor02", "monitor02@urbanactive.test"));
        Actividad actividad = actividadValida("kayak polo", 0, 3, LocalDateTime.now().plusDays(10));

        ResponseEntity<Actividad> creada = restTemplate.postForEntity(
                url("/myapi/monitor/" + monitor.getId() + "/actividades"),
                actividad,
                Actividad.class);

        assertThat(creada.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(creada.getBody()).isNotNull();
        assertThat(creada.getBody().getDeporte()).isEqualTo("Kayak Polo");
        assertThat(creada.getBody().getEstado()).isEqualTo("Disponible");
        assertThat(creada.getBody().getLatitud()).isEqualTo("40.4168");
        assertThat(obtenerDeportesPorHttp()).contains("Kayak Polo");

        Actividad cambios = new Actividad();
        cambios.setDeporte("orientación");
        cambios.setUbicacion("Madrid");
        cambios.setNivel("Avanzado");
        cambios.setDescripcion("Ruta urbana de orientación actualizada");
        cambios.setDireccion("Plaza Mayor, Madrid");
        cambios.setMaxParticipantes(5);
        cambios.setFecha(LocalDateTime.now().plusDays(12));
        cambios.setPrecio(4.5);

        ResponseEntity<String> editada = restTemplate.exchange(
                url("/myapi/actividad/" + creada.getBody().getId() + "/editar"),
                HttpMethod.PUT,
                new HttpEntity<>(cambios),
                String.class);

        assertThat(editada.getStatusCode()).isEqualTo(HttpStatus.OK);
        Actividad actividadEditada = actividadRepository.findById(creada.getBody().getId()).orElseThrow();
        assertThat(actividadEditada.getDeporte()).isEqualTo("Orientación");
        assertThat(actividadEditada.getEstado()).isEqualTo("Disponible");
        assertThat(obtenerDeportesPorHttp()).contains("Kayak Polo", "Orientación");
    }

    @Test
    @DisplayName("Reserva gratuita: exige anuncio, crea reserva, crea pago a cero y completa actividad si se llena")
    void reservaGratisConAnuncioCreaReservaEImpideDuplicado() {
        Cliente cliente = clienteRepository.save(clienteValido("cliente03", "cliente03@urbanactive.test"));
        Monitor monitor = monitorRepository.save(monitorValido("monitor03", "monitor03@urbanactive.test"));
        Actividad actividad = actividadRepository.save(actividadConMonitor("Ajedrez", 0, 1, LocalDateTime.now().plusDays(3), monitor));

        ResponseEntity<String> accesoDirecto = restTemplate.postForEntity(
                url("/myapi/actividad/" + actividad.getId() + "/reservar/" + cliente.getId()),
                null,
                String.class);
        assertThat(accesoDirecto.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(accesoDirecto.getBody()).contains("anuncio");

        ResponseEntity<String> anuncio = restTemplate.postForEntity(
                url("/myapi/pago-simulado/anuncio/" + actividad.getId() + "/completar/" + cliente.getId()),
                null,
                String.class);
        assertThat(anuncio.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reservaRepository.countByActividad(actividadRepository.findById(actividad.getId()).orElseThrow())).isEqualTo(1);
        assertThat(pagoRepository.findAll()).extracting(Pago::getMetodoPago).containsExactly("anuncio_simulado");
        assertThat(actividadRepository.findById(actividad.getId()).orElseThrow().getEstado()).isEqualTo("Completa");

        ResponseEntity<String> duplicado = restTemplate.postForEntity(
                url("/myapi/pago-simulado/anuncio/" + actividad.getId() + "/completar/" + cliente.getId()),
                null,
                String.class);
        assertThat(duplicado.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(duplicado.getBody()).contains("Ya te encuentras apuntado");
    }

    @Test
    @DisplayName("Pago simulado: rechaza tarjeta incorrecta, acepta tarjeta demo y no rompe aforo")
    void pagoTarjetaAceptaSoloTarjetaDemo() {
        Cliente cliente = clienteRepository.save(clienteValido("cliente04", "cliente04@urbanactive.test"));
        Monitor monitor = monitorRepository.save(monitorValido("monitor04", "monitor04@urbanactive.test"));
        Actividad actividad = actividadRepository.save(actividadConMonitor("Pádel", 12.5, 2, LocalDateTime.now().plusDays(5), monitor));

        ResponseEntity<String> accesoDirecto = restTemplate.postForEntity(
                url("/myapi/actividad/" + actividad.getId() + "/reservar/" + cliente.getId()),
                null,
                String.class);
        assertThat(accesoDirecto.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(accesoDirecto.getBody()).contains("pago simulado");

        ResponseEntity<String> rechazada = restTemplate.postForEntity(
                url("/myapi/pago-simulado/tarjeta/" + actividad.getId() + "/procesar/" + cliente.getId()),
                Map.of("titular", "Cliente Prueba", "numeroTarjeta", "1111 1111 1111 1111", "caducidad", "12/30", "cvv", "123"),
                String.class);
        assertThat(rechazada.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(rechazada.getBody()).contains("Pago simulado rechazado");
        assertThat(reservaRepository.countByActividad(actividad)).isZero();

        ResponseEntity<String> aceptada = restTemplate.postForEntity(
                url("/myapi/pago-simulado/tarjeta/" + actividad.getId() + "/procesar/" + cliente.getId()),
                Map.of("titular", "Cliente Prueba", "numeroTarjeta", "4242 4242 4242 4242", "caducidad", "12/30", "cvv", "123"),
                String.class);
        assertThat(aceptada.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reservaRepository.countByActividad(actividadRepository.findById(actividad.getId()).orElseThrow())).isEqualTo(1);
        assertThat(pagoRepository.findAll()).extracting(Pago::getMetodoPago).containsExactly("tarjeta_simulada");
        assertThat(actividadRepository.findById(actividad.getId()).orElseThrow().getEstado()).isEqualTo("Disponible");
    }

    @Test
    @DisplayName("Cancelar una reserva libera plaza y deja la actividad disponible")
    void cancelarReservaLiberaPlaza() {
        Cliente cliente = clienteRepository.save(clienteValido("cliente05", "cliente05@urbanactive.test"));
        Monitor monitor = monitorRepository.save(monitorValido("monitor05", "monitor05@urbanactive.test"));
        Actividad actividad = actividadRepository.save(actividadConMonitor("Running", 0, 1, LocalDateTime.now().plusDays(2), monitor));

        restTemplate.postForEntity(
                url("/myapi/pago-simulado/anuncio/" + actividad.getId() + "/completar/" + cliente.getId()),
                null,
                String.class);
        assertThat(actividadRepository.findById(actividad.getId()).orElseThrow().getEstado()).isEqualTo("Completa");

        ResponseEntity<String> cancelada = restTemplate.postForEntity(
                url("/myapi/actividad/" + actividad.getId() + "/cancelar/" + cliente.getId()),
                null,
                String.class);

        assertThat(cancelada.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reservaRepository.countByActividad(actividadRepository.findById(actividad.getId()).orElseThrow())).isZero();
        assertThat(actividadRepository.findById(actividad.getId()).orElseThrow().getEstado()).isEqualTo("Disponible");
    }

    @Test
    @DisplayName("Chat por actividad: solo acceden monitor y participantes, no usuarios ajenos")
    void chatSoloPermiteMonitorYParticipantes() {
        Cliente participante = clienteRepository.save(clienteValido("cliente06", "cliente06@urbanactive.test"));
        Cliente ajeno = clienteRepository.save(clienteValido("cliente07", "cliente07@urbanactive.test"));
        Monitor monitor = monitorRepository.save(monitorValido("monitor06", "monitor06@urbanactive.test"));
        Actividad actividad = actividadRepository.save(actividadConMonitor("Yoga", 0, 4, LocalDateTime.now().plusDays(4), monitor));

        restTemplate.postForEntity(
                url("/myapi/pago-simulado/anuncio/" + actividad.getId() + "/completar/" + participante.getId()),
                null,
                String.class);

        ResponseEntity<String> ajenoResponse = restTemplate.postForEntity(
                url("/myapi/chat/actividad/" + actividad.getId() + "/mensajes?usuarioId=" + ajeno.getId()),
                mensaje("No debería poder entrar"),
                String.class);
        assertThat(ajenoResponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        ResponseEntity<ChatMensaje> mensajeCliente = restTemplate.postForEntity(
                url("/myapi/chat/actividad/" + actividad.getId() + "/mensajes?usuarioId=" + participante.getId()),
                mensaje("Hola, estoy apuntado"),
                ChatMensaje.class);
        ResponseEntity<ChatMensaje> mensajeMonitor = restTemplate.postForEntity(
                url("/myapi/chat/actividad/" + actividad.getId() + "/mensajes?usuarioId=" + monitor.getId()),
                mensaje("Nos vemos allí"),
                ChatMensaje.class);

        assertThat(mensajeCliente.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mensajeMonitor.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mensajeCliente.getBody().getEmisorNombre()).isEqualTo("Juan Muñoz");
        assertThat(mensajeMonitor.getBody().getEmisorRol()).isEqualTo("monitor");

        ResponseEntity<List<ChatMensaje>> mensajes = restTemplate.exchange(
                url("/myapi/chat/actividad/" + actividad.getId() + "/mensajes?usuarioId=" + participante.getId()),
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<ChatMensaje>>() {
                });

        assertThat(mensajes.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(mensajes.getBody()).extracting(ChatMensaje::getContenido)
                .containsExactly("Hola, estoy apuntado", "Nos vemos allí");
    }

    @Test
    @DisplayName("La limpieza programada borra actividades antiguas junto a reservas, pagos y mensajes")
    void limpiezaProgramadaBorraActividadAntiguaConDependencias() {
        Cliente cliente = clienteRepository.save(clienteValido("cliente08", "cliente08@urbanactive.test"));
        Monitor monitor = monitorRepository.save(monitorValido("monitor08", "monitor08@urbanactive.test"));
        Actividad antigua = actividadRepository.save(actividadConMonitor("Senderismo", 0, 2, LocalDateTime.now().minusDays(10), monitor));

        Pago pago = new Pago();
        pago.setCantidad(0);
        pago.setEstado("completado");
        pago.setMetodoPago("anuncio_simulado");
        pago = pagoRepository.save(pago);

        Reserva reserva = new Reserva();
        reserva.setCliente(cliente);
        reserva.setActividad(antigua);
        reserva.setPago(pago);
        reservaRepository.save(reserva);

        ChatMensaje chat = new ChatMensaje();
        chat.setActividadId(antigua.getId());
        chat.setActividadDeporte(antigua.getDeporte());
        chat.setEmisorId(cliente.getId());
        chat.setEmisorNombre("Juan Muñoz");
        chat.setEmisorUsername(cliente.getUsername());
        chat.setEmisorRol("cliente");
        chat.setContenido("Mensaje de actividad antigua");
        chat.setFechaEnvio(LocalDateTime.now().minusDays(9));
        chatMensajeRepository.save(chat);

        limpiezaActividadesProgramada.borrarActividadesPasadasConMasDeUnaSemana();

        assertThat(actividadRepository.findById(antigua.getId())).isEmpty();
        assertThat(reservaRepository.findAll()).isEmpty();
        assertThat(pagoRepository.findAll()).isEmpty();
        assertThat(chatMensajeRepository.findAll()).isEmpty();
        assertThat(clienteRepository.findById(cliente.getId())).isPresent();
        assertThat(monitorRepository.findById(monitor.getId())).isPresent();
    }

    private List<String> obtenerDeportesPorHttp() {
        ResponseEntity<List<String>> response = restTemplate.exchange(
                url("/myapi/deportes"),
                HttpMethod.GET,
                null,
                new ParameterizedTypeReference<List<String>>() {
                });
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private Cliente clienteValido(String username, String email) {
        Cliente cliente = new Cliente();
        cliente.setNombre("Juan");
        cliente.setApellidos("Muñoz");
        cliente.setEmail(email);
        cliente.setTelefono("600000000");
        cliente.setGenero("Masculino");
        cliente.setUsername(username);
        cliente.setPassword("password123");
        cliente.setRol("cliente");
        return cliente;
    }

    private Monitor monitorValido(String username, String email) {
        Monitor monitor = new Monitor();
        monitor.setNombre("Laura");
        monitor.setApellidos("García");
        monitor.setEmail(email);
        monitor.setTelefono("611111111");
        monitor.setGenero("Femenino");
        monitor.setUsername(username);
        monitor.setPassword("password123");
        monitor.setRol("monitor");
        monitor.setEspecialidades("Fitness");
        return monitor;
    }

    private Actividad actividadValida(String deporte, double precio, int maxParticipantes, LocalDateTime fecha) {
        Actividad actividad = new Actividad();
        actividad.setDeporte(deporte);
        actividad.setUbicacion("Madrid");
        actividad.setDireccion("Calle Mayor 1, Madrid");
        actividad.setNivel("Intermedio");
        actividad.setDescripcion("Actividad de prueba para regresión");
        actividad.setImagenUrl("/Images/default.jpg");
        actividad.setMaxParticipantes(maxParticipantes);
        actividad.setFecha(fecha);
        actividad.setPrecio(precio);
        actividad.setEstado("Disponible");
        return actividad;
    }

    private Actividad actividadConMonitor(String deporte, double precio, int maxParticipantes, LocalDateTime fecha, Monitor monitor) {
        Actividad actividad = actividadValida(deporte, precio, maxParticipantes, fecha);
        actividad.setMonitor(monitor);
        return actividad;
    }

    private ChatMensaje mensaje(String contenido) {
        ChatMensaje mensaje = new ChatMensaje();
        mensaje.setContenido(contenido);
        return mensaje;
    }
}
