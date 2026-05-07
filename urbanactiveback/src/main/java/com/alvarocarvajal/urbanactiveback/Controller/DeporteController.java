package com.alvarocarvajal.urbanactiveback.Controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.alvarocarvajal.urbanactiveback.Service.DeporteCatalogoService;

@CrossOrigin
@RestController
@RequestMapping("/myapi/deportes")
public class DeporteController {

    private final DeporteCatalogoService deporteCatalogoService;

    public DeporteController(DeporteCatalogoService deporteCatalogoService) {
        this.deporteCatalogoService = deporteCatalogoService;
    }

    @GetMapping
    public List<String> obtenerDeportes() {
        return deporteCatalogoService.obtenerTodos();
    }

    @PostMapping
    public ResponseEntity<?> crearDeporte(@RequestBody Map<String, String> datos) {
        String nombre = datos.get("nombre");
        String deporte = deporteCatalogoService.registrarDeporte(nombre);

        if (deporte.isBlank()) {
            return ResponseEntity.badRequest().body("El nombre del deporte es obligatorio.");
        }

        return ResponseEntity.ok(deporte);
    }
}
