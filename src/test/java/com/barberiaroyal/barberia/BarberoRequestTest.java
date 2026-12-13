package com.barberiaroyal.barberia;

import com.barberiaroyal.barberia.dto.barbero.BarberoRequest;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BarberoRequestTest {
    @Test void normalizaNombreYTelefonoVacio() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var datos = new BarberoRequest("  Carlos   Pérez  ", " ", true);
            assertEquals("Carlos Pérez", datos.nombre());
            assertNull(datos.telefono());
            assertTrue(factory.getValidator().validate(datos).isEmpty());
        }
    }
    @Test void rechazaDatosInvalidos() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var datos = new BarberoRequest(" A ", "abc", null);
            assertEquals(3, factory.getValidator().validate(datos).size());
        }
    }
}
