package com.barberiaroyal.barberia;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ayudas de las pruebas para el inicio de sesión con JWT. */
final class TokensPrueba {
    // Coste 4: rápido en las pruebas. El login comprueba cualquier coste (va dentro del hash).
    private static final BCryptPasswordEncoder BCRYPT = new BCryptPasswordEncoder(4);

    private TokensPrueba() {}

    /** Hash BCrypt para insertar cuentas de prueba directamente en usuarios.contrasena. */
    static String hash(String clave) {
        return BCRYPT.encode(clave);
    }

    /** Inicia sesión por POST /api/sesion y devuelve el JWT emitido. */
    static String iniciar(MockMvc mvc, ObjectMapper json, String correo, String clave, String panel) throws Exception {
        String cuerpo = mvc.perform(post("/api/sesion").contentType("application/json").content(json.writeValueAsString(
                        Map.of("correo", correo, "contrasena", clave, "panel", panel))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(cuerpo).get("accessToken").asText();
    }

    /** Añade la cabecera Authorization: Bearer <token>. */
    static RequestPostProcessor bearer(String token) {
        return peticion -> {
            peticion.addHeader("Authorization", "Bearer " + token);
            return peticion;
        };
    }
}
