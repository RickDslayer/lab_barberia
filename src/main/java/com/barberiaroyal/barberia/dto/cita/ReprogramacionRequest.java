package com.barberiaroyal.barberia.dto.cita;

import java.time.LocalDate;

public class ReprogramacionRequest {

    private LocalDate fecha;
    private String hora;
    private HorarioOriginal original;

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public String getHora() {
        return hora;
    }

    public void setHora(String hora) {
        this.hora = hora;
    }

    public HorarioOriginal getOriginal() {
        return original;
    }

    public void setOriginal(HorarioOriginal original) {
        this.original = original;
    }
}