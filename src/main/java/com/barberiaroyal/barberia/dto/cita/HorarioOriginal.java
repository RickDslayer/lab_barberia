package com.barberiaroyal.barberia.dto.cita;

import java.time.LocalDate;

public class HorarioOriginal {

    private LocalDate fecha;
    private String inicio;
    private String fin;

    public LocalDate getFecha() {
        return fecha;
    }

    public void setFecha(LocalDate fecha) {
        this.fecha = fecha;
    }

    public String getInicio() {
        return inicio;
    }

    public void setInicio(String inicio) {
        this.inicio = inicio;
    }

    public String getFin() {
        return fin;
    }

    public void setFin(String fin) {
        this.fin = fin;
    }
}