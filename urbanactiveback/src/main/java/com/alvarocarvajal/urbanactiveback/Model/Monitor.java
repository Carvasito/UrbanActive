package com.alvarocarvajal.urbanactiveback.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "monitor")
@PrimaryKeyJoinColumn(name = "id")
public class Monitor extends Usuario {

    @Column(name = "preferencias", length = 1000)
    private String preferencias;

    public Monitor() {
        this.setRol("monitor");
    }

    public String getPreferencias() {
        return preferencias;
    }

    public void setPreferencias(String preferencias) {
        this.preferencias = preferencias;
    }
}