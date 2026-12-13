package com.barberiaroyal.barberia.entity;


import jakarta.persistence.*;

import java.math.BigDecimal;


@Entity
@Table(name = "servicios")
public class Servicios {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String nombre;

    // Clave calculada por MySQL: no se modifica el nombre original de las importaciones.
    @Column(name = "nombre_normalizado", length = 60, insertable = false, updatable = false)
    private String nombreNormalizado;

    @Column(nullable = false, precision = 30, scale = 12)
    private BigDecimal precio;

    @Column(name = "duracion_minutos", nullable = false)
    private Integer duracionMinutos;

    @Column(columnDefinition = "TEXT")
    private String descripcion;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(length = 20)
    private String icono;

    public Servicios() {
        // JPA necesita un constructor sin argumentos.
    }

    public Servicios(String nombre, BigDecimal precio, int duracionMinutos,
                     String descripcion, boolean activo, String icono) {
        this.nombre = nombre;
        this.precio = precio;
        this.duracionMinutos = duracionMinutos;
        this.descripcion = descripcion;
        this.activo = activo;
        this.icono = icono;
    }

    public void setNombre(String nombre) { this.nombre = nombre; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
    public void setDuracionMinutos(int minutos) { this.duracionMinutos = minutos; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public void setIcono(String icono) { this.icono = icono; }

    public boolean isActivo() {
        return activo;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public Integer getDuracionMinutos() {
        return duracionMinutos;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public String getIcono() {
        return icono;
    }

}
