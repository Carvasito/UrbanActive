package com.alvarocarvajal.urbanactivefront.Model;

public class Cliente extends Usuario {

    private String preferencias;

    public Cliente() {
        setRol("cliente");
    }

    public String getPreferencias() {
        return preferencias;
    }

    public void setPreferencias(String preferencias) {
        this.preferencias = preferencias;
    }
}