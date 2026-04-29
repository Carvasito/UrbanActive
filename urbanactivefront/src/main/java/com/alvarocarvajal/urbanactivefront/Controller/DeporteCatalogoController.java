package com.alvarocarvajal.urbanactivefront.Controller;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

@Controller
public class DeporteCatalogoController {

    private final RestTemplate restTemplate = new RestTemplate();
    private final String backendUrl;

    public DeporteCatalogoController(@Value("${clientemanager.server}") String backendUrl) {
        this.backendUrl = backendUrl;
    }

    @GetMapping("/deportes-catalogo")
    @ResponseBody
    public ResponseEntity<?> listarDeportes() {
        try {
            ResponseEntity<List<Map<String, Object>>> response = restTemplate.exchange(
                    backendUrl + "/myapi/deportes",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<List<Map<String, Object>>>() {
                    });

            return ResponseEntity.ok(response.getBody());
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "error", "No se pudo cargar el catálogo de deportes."
            ));
        }
    }

    @PostMapping("/deportes-catalogo/registrar")
    @ResponseBody
    public ResponseEntity<?> registrarDeporte(@RequestBody Map<String, String> body) {
        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(
                    backendUrl + "/myapi/deportes/registrar",
                    body,
                    Map.class
            );

            return ResponseEntity.ok(response.getBody());
        } catch (HttpClientErrorException e) {
            return ResponseEntity.status(e.getStatusCode()).body(e.getResponseBodyAsString());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body(Map.of(
                    "error", "No se pudo registrar el deporte."
            ));
        }
    }
}