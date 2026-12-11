package com.barberiaroyal.barberia.exception;
public class ServicioConflictException extends RuntimeException {
    private final String campo;
    public ServicioConflictException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }
    public String getCampo() { return campo; }
}
