package com.alvarocarvajal.urbanactivefront.Model;

import java.time.LocalDateTime;

public class ChatMensaje {

    private Long id;

    private Long actividadId;
    private String actividadDeporte;

    private Long emisorId;
    private String emisorNombre;
    private String emisorUsername;
    private String emisorRol;

    private String contenido;

    private LocalDateTime fechaEnvio;

    public ChatMensaje() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getActividadId() {
        return actividadId;
    }

    public void setActividadId(Long actividadId) {
        this.actividadId = actividadId;
    }

    public String getActividadDeporte() {
        return actividadDeporte;
    }

    public void setActividadDeporte(String actividadDeporte) {
        this.actividadDeporte = actividadDeporte;
    }

    public Long getEmisorId() {
        return emisorId;
    }

    public void setEmisorId(Long emisorId) {
        this.emisorId = emisorId;
    }

    public String getEmisorNombre() {
        return emisorNombre;
    }

    public void setEmisorNombre(String emisorNombre) {
        this.emisorNombre = emisorNombre;
    }

    public String getEmisorUsername() {
        return emisorUsername;
    }

    public void setEmisorUsername(String emisorUsername) {
        this.emisorUsername = emisorUsername;
    }

    public String getEmisorRol() {
        return emisorRol;
    }

    public void setEmisorRol(String emisorRol) {
        this.emisorRol = emisorRol;
    }

    public String getContenido() {
        return contenido;
    }

    public void setContenido(String contenido) {
        this.contenido = contenido;
    }

    public LocalDateTime getFechaEnvio() {
        return fechaEnvio;
    }

    public void setFechaEnvio(LocalDateTime fechaEnvio) {
        this.fechaEnvio = fechaEnvio;
    }
}