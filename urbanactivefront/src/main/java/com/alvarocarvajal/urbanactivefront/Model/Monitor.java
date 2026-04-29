package com.alvarocarvajal.urbanactivefront.Model;

public class Monitor extends Usuario {

    private String preferencias;

    public Monitor() {
        setRol("monitor");
    }

    public String getPreferencias() {
        return preferencias;
    }

    public void setPreferencias(String preferencias) {
        this.preferencias = preferencias;
    }
}