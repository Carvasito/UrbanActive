package com.alvarocarvajal.urbanactivefront;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.alvarocarvajal.urbanactivefront.Service.DeporteCatalogoClient;

class UrbanActiveFrontRegressionTests {

    @Test
    @DisplayName("La vista de actividades conserva la barra de búsqueda con sugerencias")
    void actividadesTieneBarraBusquedaYSugerencias() throws Exception {
        String html = Files.readString(Path.of("src/main/resources/templates/actividades.html"));

        assertThat(html).contains("id=\"busqueda\"");
        assertThat(html).contains("name=\"busqueda\"");
        assertThat(html).contains("list=\"sugerenciasBusqueda\"");
        assertThat(html).contains("datalist id=\"sugerenciasBusqueda\"");
        assertThat(html).contains("th:each=\"sugerencia : ${sugerenciasBusqueda}\"");
        assertThat(html).contains("placeholder=\"Busca por deporte, ciudad, nivel, dirección o monitor. Ej: Ajedrez\"");
    }

    @Test
    @DisplayName("La vista de favoritos también mantiene la búsqueda para no perder funcionalidad común")
    void favoritosTieneBusquedaYSugerencias() throws Exception {
        String html = Files.readString(Path.of("src/main/resources/templates/actividades.html"));

        assertThat(html).contains("id=\"busquedaFav\"");
        assertThat(html).contains("name=\"busqueda\"");
        assertThat(html).contains("list=\"sugerenciasBusquedaFav\"");
        assertThat(html).contains("datalist id=\"sugerenciasBusquedaFav\"");
    }

    @Test
    @DisplayName("El cliente de catálogo limpia deportes escritos con comas, punto y coma, barras o saltos")
    void clienteCatalogoExtraeDeportesSinDuplicados() {
        DeporteCatalogoClient client = new DeporteCatalogoClient("http://localhost:9999");

        List<String> deportes = client.extraerDeportes("  ajedrez, AJEDREZ; pádel | parkour\nPARKOUR ");

        assertThat(deportes).containsExactly("Ajedrez", "Pádel", "Parkour");
    }

    @Test
    @DisplayName("El CSS contiene estilos de la barra de búsqueda para que sea visible en la pantalla")
    void cssIncluyeEstilosDeBusqueda() throws Exception {
        String css = Files.readString(Path.of("src/main/resources/static/css/cssActividades.css"));

        assertThat(css).contains("search-filter-wide");
        assertThat(css).contains("search-input-row");
        assertThat(css).contains("search-submit-btn");
        assertThat(css).contains("search-help");
    }

    @Test
    @DisplayName("El listado público solo conserva actividades pasadas de menos de 24 horas")
    void listadoPublicoLimitaActividadesPasadasAUltimas24Horas() throws Exception {
        String controller = Files.readString(Path.of("src/main/java/com/alvarocarvajal/urbanactivefront/Controller/ActividadController.java"));

        assertThat(controller).contains("limitePasadasListado = fechaActual.minusDays(1)");
        assertThat(controller).doesNotContain("haceSieteDias");
    }

    @Test
    @DisplayName("Las actividades pasadas quedan separadas visualmente en Mis actividades")
    void misActividadesTieneHistoricoPasadoSeparado() throws Exception {
        String html = Files.readString(Path.of("src/main/resources/templates/misActividades.html"));
        String css = Files.readString(Path.of("src/main/resources/static/css/cssMisactividades.css"));

        assertThat(html).contains("activity-card past-card");
        assertThat(html).contains("status-badge status-pasada");
        assertThat(html).contains("Actividad finalizada");
        assertThat(css).contains(".past-card");
        assertThat(css).contains(".status-pasada");
    }

    @Test
    @DisplayName("El detalle de una actividad pasada muestra aviso y aspecto en blanco y negro")
    void detalleActividadPasadaTieneAvisoYEstiloHistorico() throws Exception {
        String html = Files.readString(Path.of("src/main/resources/templates/detalleActividad.html"));
        String css = Files.readString(Path.of("src/main/resources/static/css/cssDetalleActividad.css"));

        assertThat(html).contains("detalle-pasado");
        assertThat(html).contains("alert-past-detail");
        assertThat(html).contains("chip-pasada");
        assertThat(css).contains(".detalle-pasado");
        assertThat(css).contains("filter: grayscale(1)");
    }

    @Test
    @DisplayName("El listado general marca visualmente las actividades pasadas recientes")
    void actividadesMarcaPasadasRecientes() throws Exception {
        String html = Files.readString(Path.of("src/main/resources/templates/actividades.html"));
        String css = Files.readString(Path.of("src/main/resources/static/css/cssActividades.css"));

        assertThat(html).contains("actividad-pasada");
        assertThat(html).contains("past-tag");
        assertThat(html).contains("Actividad ya pasada");
        assertThat(css).contains(".actividad-pasada");
        assertThat(css).contains(".past-tag");
    }

}
