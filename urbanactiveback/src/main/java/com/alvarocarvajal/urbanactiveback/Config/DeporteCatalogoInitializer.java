package com.alvarocarvajal.urbanactiveback.Config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import com.alvarocarvajal.urbanactiveback.Service.DeporteCatalogoService;

@Component
public class DeporteCatalogoInitializer implements CommandLineRunner {

    private final DeporteCatalogoService deporteCatalogoService;

    public DeporteCatalogoInitializer(DeporteCatalogoService deporteCatalogoService) {
        this.deporteCatalogoService = deporteCatalogoService;
    }

    @Override
    public void run(String... args) {
        // Fuerza la sincronización inicial: deportes base + deportes ya guardados
        // en clientes, monitores y actividades pasan al catálogo global.
        deporteCatalogoService.obtenerTodos();
    }
}
