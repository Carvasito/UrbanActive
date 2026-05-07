package com.alvarocarvajal.urbanactiveback.Model;

import jakarta.persistence.*;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import java.util.List;

@Entity
public class Monitor extends Usuario {

    @JsonIgnore
    @OneToMany(mappedBy = "monitor")
    @JsonManagedReference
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
