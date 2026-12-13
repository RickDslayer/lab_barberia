package com.barberiaroyal.barberia.controller;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CsrfController {

    // Obtener el token de seguridad para las peticiones POST.
    @GetMapping("/api/barbero/csrf")
    public CsrfToken obtenerToken(CsrfToken token) {
        return token;
    }
}