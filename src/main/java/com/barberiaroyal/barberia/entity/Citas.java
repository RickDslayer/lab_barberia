package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Entity
@Table(name = "citas" )
public class Citas {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(name = "hora_inicio", nullable = false)
    private LocalTime hora_inicio;

    @Column(name = "hora_fin", nullable = false)
    private LocalTime hora_fin;

    @Column(nullable = false, length = 20)
    private String estado;

    @Column(columnDefinition = "TEXT")
    private String observaciones;

    @ManyToOne
    @JoinColumn(name = "servicio_id", nullable = false)
    private Servicios servicio;

    @ManyToOne
    @JoinColumn(name = "cliente_id", nullable = false)
    private Clientes cliente;

    @ManyToOne
    @JoinColumn(name = "barbero_id", nullable = false)
    private Barberos barberos;

    @Column(name = "creado_en")
    private LocalDateTime creado_en;

    protected Citas() {
        // JPA necesita un constructor sin argumentos.
    }

    public Long getId() {
        return id;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalTime getHoraInicio() {
        return hora_inicio;
    }

    public Servicios getServicio() {
        return servicio;
    }

    public LocalTime getHoraFin() {
        return hora_fin;
    }

    public String getEstado() {
        return estado;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public Clientes getCliente() {
        return cliente;
    }

    public Barberos getBarbero() {
        return barberos;
    }

    public LocalDateTime getCreadoEn() {
        return creado_en;
    }
}
