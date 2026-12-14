package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;

// Un bloque de la jornada semanal. dia_semana: 0 = domingo … 6 = sábado.
// Las horas se guardan como texto "HH:mm:ss": java.time.LocalTime no admite el 24:00 de fin de día.
@Entity
@Table(name = "horarios_barberos")
public class HorariosBarberos {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "barbero_id", nullable = false)
    private Long barberoId;

    @Column(name = "dia_semana", nullable = false, columnDefinition = "smallint")
    private int diaSemana;

    @Column(name = "hora_inicio", nullable = false, columnDefinition = "time")
    private String horaInicio;

    @Column(name = "hora_fin", nullable = false, columnDefinition = "time")
    private String horaFin;

    @Column(nullable = false)
    private boolean activo;

    public HorariosBarberos(long barberoId, int diaSemana, String horaInicio, String horaFin, boolean activo) {
        this.barberoId = barberoId;
        this.diaSemana = diaSemana;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
        this.activo = activo;
    }

    protected HorariosBarberos() {
    }

    public Long getId() {
        return id;
    }

    public Long getBarberoId() {
        return barberoId;
    }

    public int getDiaSemana() {
        return diaSemana;
    }

    public String getHoraInicio() {
        return horaInicio;
    }

    public String getHoraFin() {
        return horaFin;
    }

    public boolean isActivo() {
        return activo;
    }
}
