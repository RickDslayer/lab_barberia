package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table (name = "servicios")
public class Servicio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column (nullable = false , length = 60)
    private String nombre ;

    @Column(nullable = false, precision = 10 , scale = 2)
    private BigDecimal precio ;

    @Column(nullable = false, name = "duracion_minutos")
    private int duracionMinutos;

    @Column(nullable = true , length = 255)
    private String descripcion;

    @Column(nullable = false)
    private boolean activo = true;

    @Column (nullable = true, length = 20)
    private String icono;


// CONSTRUCTOR

    public Servicio() {
    }

// GETTERS

    public String getNombre() {
        return nombre;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public int getDuracionMinutos() {
        return duracionMinutos;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public boolean isActivo() {
        return activo;
    }

    public String getIcono() {
        return icono;
    }

    public Long getId() {
        return id;
    }

// SETTERS

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public void setPrecio(BigDecimal precio) {
        this.precio = precio;
    }

    public void setDuracionMinutos(int duracionMinutos) {
        this.duracionMinutos = duracionMinutos;
    }

    public void setDescripcion(String descripcion) {
        this.descripcion = descripcion;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }

    public void setIcono(String icono) {
        this.icono = icono;
    }
}
