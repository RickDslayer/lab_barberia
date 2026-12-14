package com.barberiaroyal.barberia.exception;

import java.util.Map;

public class VacacionInvalidaException extends RuntimeException {
    private final Map<String, String> errores;

    public VacacionInvalidaException(Map<String, String> errores) {
        super("Revisa los datos enviados.");
        this.errores = Map.copyOf(errores);
    }

    public Map<String, String> errores() { return errores; }
}
