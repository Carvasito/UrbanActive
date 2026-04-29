package com.alvarocarvajal.urbanactiveback.Controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alvarocarvajal.urbanactiveback.Model.DeporteCatalogo;
import com.alvarocarvajal.urbanactiveback.Service.DeporteCatalogoService;

@RestController
@RequestMapping("/myapi/deportes")
public class DeporteCatalogoController {

    private final DeporteCatalogoService deporteCatalogoService;

    public DeporteCatalogoController(DeporteCatalogoService deporteCatalogoService) {
        this.deporteCatalogoService = deporteCatalogoService;
    }

    @GetMapping
    public ResponseEntity<List<DeporteCatalogo>> listarDeportes() {
        return ResponseEntity.ok(deporteCatalogoService.listarTodos());
    }

    @PostMapping("/registrar")
    public ResponseEntity<?> registrarDeporte(@RequestBody Map<String, String> body) {
        try {
            String nombre = body.get("nombre");
            DeporteCatalogo deporte = deporteCatalogoService.registrarSiNoExiste(nombre);
            return ResponseEntity.ok(deporte);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }
}