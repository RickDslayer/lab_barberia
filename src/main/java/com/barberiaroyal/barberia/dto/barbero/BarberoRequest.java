package com.barberiaroyal.barberia.dto.barbero;

import jakarta.validation.constraints.*;

public record BarberoRequest(
        @NotBlank @Size(min=3,max=60) String nombre,
        @Pattern(regexp="[0-9+\\-\\s()]{7,20}", message="Teléfono inválido.") String telefono,
        @NotNull Boolean activo) {
    public BarberoRequest {
        nombre = nombre == null ? null : nombre.replaceAll("(?U)\\s+", " ").strip();
        telefono = telefono == null || telefono.isBlank() ? null : telefono.strip();
    }
}
