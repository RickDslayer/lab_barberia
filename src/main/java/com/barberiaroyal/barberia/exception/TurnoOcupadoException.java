package com.barberiaroyal.barberia.exception;

public class TurnoOcupadoException extends RuntimeException {
    public TurnoOcupadoException() {
        super("Ese turno ya está ocupado. Elige otra hora.");
    }
}
