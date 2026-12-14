package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

// Solicitud o registro de vacaciones. Rango de fechas inclusivo.
@Entity
@Table(name = "vacaciones_barberos")
public class VacacionesBarberos {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "barbero_id", nullable = false)
    private Long barberoId;

    @Column(name = "fecha_inicio", nullable = false)
    private LocalDate fechaInicio;

    @Column(name = "fecha_fin", nullable = false)
    private LocalDate fechaFin;

    @Column(length = 120)
    private String motivo;

    @Column(nullable = false, columnDefinition = "enum('pendiente','aprobado','rechazado')")
    private String estado;

    // Lo asigna MySQL (DEFAULT CURRENT_TIMESTAMP(6)) en UTC.
    @Column(name = "creado_en", insertable = false, updatable = false)
    private Instant creadoEn;

    public VacacionesBarberos(long barberoId, LocalDate fechaInicio, LocalDate fechaFin, String motivo, String estado) {
        this.barberoId = barberoId;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.motivo = motivo;
        this.estado = estado;
    }

    protected VacacionesBarberos() {
    }

    public Long getId() {
        return id;
    }
}
