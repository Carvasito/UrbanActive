package com.alvarocarvajal.urbanactivefront.Model;

import java.util.List;

public class Monitor extends Usuario {

    private List<Actividad> actividades; // Lista de actividades que el monitor ha creado

    private String especialidades; // Deportes que puede impartir el monitor

    public Monitor() {
        super();
    }

    public List<Actividad> getActividades() {
        return actividades;
    }

    public void setActividades(List<Actividad> actividades) {
        this.actividades = actividades;
    }

    public String getEspecialidades() {
        return especialidades;
    }

    public void setEspecialidades(String especialidades) {
        this.especialidades = especialidades;
    }

    @Override
    public String toString() {
        return "Monitor [actividades=" + actividades + ", especialidades=" + especialidades + "]";
    }
}
