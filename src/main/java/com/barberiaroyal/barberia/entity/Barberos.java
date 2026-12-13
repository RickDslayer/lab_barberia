package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "barberos")
public class Barberos {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(nullable = false)
    private boolean activo;

    @Column(columnDefinition = "TEXT")
    private String telefono;

    @Column(name = "creado_en", insertable = false, updatable = false)
    private java.time.Instant creadoEn;

    public Barberos(String nombre, String telefono, boolean activo) {
        editar(nombre, telefono, activo);
    }

    public void editar(String nombre, String telefono, boolean activo) {
        this.nombre = nombre;
        this.telefono = telefono;
        this.activo = activo;
    }

    public String getTelefono() { return telefono; }
    public java.time.Instant getCreadoEn() { return creadoEn; }

    protected Barberos() {
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public boolean isActivo() {
        return activo;
    }
}
