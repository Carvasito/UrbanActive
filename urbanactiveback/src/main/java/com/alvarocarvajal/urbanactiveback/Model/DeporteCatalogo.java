package com.alvarocarvajal.urbanactiveback.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "deporte_catalogo", uniqueConstraints = {
        @UniqueConstraint(columnNames = "nombre_normalizado")
})
public class DeporteCatalogo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "nombre", nullable = false, length = 60)
    private String nombre;

    @Column(name = "nombre_normalizado", nullable = false, length = 60)
    private String nombreNormalizado;

    public DeporteCatalogo() {
    }

    public DeporteCatalogo(String nombre, String nombreNormalizado) {
        this.nombre = nombre;
        this.nombreNormalizado = nombreNormalizado;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getNombreNormalizado() {
        return nombreNormalizado;
    }

    public void setNombreNormalizado(String nombreNormalizado) {
        this.nombreNormalizado = nombreNormalizado;
    }
}
