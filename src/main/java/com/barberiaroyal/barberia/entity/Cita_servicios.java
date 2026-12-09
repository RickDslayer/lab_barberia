
package com.barberiaroyal.barberia.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.io.Serializable;


@Entity
@Table(name = "cita_servicios")
public class Cita_servicios implements Serializable {

    @Id
    @ManyToOne
    @JoinColumn(name = "cita_id", nullable = false)
    private Citas cita;

    @Id
    @ManyToOne
    @JoinColumn(name = "servicio_id", nullable = false)
    private Servicios servicio;

    @Column(nullable = false)
    private Short orden;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    @Column(name = "duracion_minutos", nullable = false)
    private Integer duracion_minutos;

    protected Cita_servicios() {
    }

    public Citas getCita() {
        return cita;
    }

    public Servicios getServicio() {
        return servicio;
    }

    public Short getOrden() {
        return orden;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public Integer getDuracionMinutos() {
        return duracion_minutos;
    }
}