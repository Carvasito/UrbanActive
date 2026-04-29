package com.alvarocarvajal.urbanactivefront.Model;

public class Usuario {

    private Long id;
    private String nombre;
    private String apellidos;
    private String email;
    private String telefono;
    private String genero;
    private String direccion;
    private Double latitud;
    private Double longitud;
    private String username;
    private String password;
    private String rol;
    private Boolean ocultarNombreReal;

    public Usuario() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getApellidos() {
        return apellidos;
    }

    public void setApellidos(String apellidos) {
        this.apellidos = apellidos;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTelefono() {
        return telefono;
    }

    public void setTelefono(String telefono) {
        this.telefono = telefono;
    }

    public String getGenero() {
        return genero;
    }

    public void setGenero(String genero) {
        this.genero = genero;
    }

    public String getDireccion() {
        return direccion;
    }

    public void setDireccion(String direccion) {
        this.direccion = direccion;
    }

    public Double getLatitud() {
        return latitud;
    }

    public void setLatitud(Double latitud) {
        this.latitud = latitud;
    }

    public Double getLongitud() {
        return longitud;
    }

    public void setLongitud(Double longitud) {
        this.longitud = longitud;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRol() {
        return rol;
    }

    public void setRol(String rol) {
        this.rol = rol;
    }

    public Boolean getOcultarNombreReal() {
        return ocultarNombreReal;
    }

    public void setOcultarNombreReal(Boolean ocultarNombreReal) {
        this.ocultarNombreReal = ocultarNombreReal;
    }

    public boolean isOcultarNombreReal() {
        return ocultarNombreReal != null && ocultarNombreReal;
    }
}