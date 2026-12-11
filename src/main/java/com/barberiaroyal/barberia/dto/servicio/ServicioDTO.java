package com.barberiaroyal.barberia.dto.servicio;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record ServicioDTO(
    @NotBlank @Size(min = 3, max = 60) String nombre,
    @NotNull @DecimalMin("0") @DecimalMax("10000000") @Digits(integer = 8, fraction = 2) BigDecimal precio,
    @NotNull @Min(5) @Max(240) Integer duracionMinutos,
    @Size(max = 200) String descripcion,
    @Pattern(regexp = "scissors|comb|razor|mustache|brush|dryer|spray|bottle|drop|face|towel|child|pole|crown|star|cup", message = "Icono no permitido") String icono,
    @NotNull Boolean activo
) {
    public ServicioDTO {
        if (nombre != null) nombre = nombre.replaceAll("[ \t\n\r\f\u000B]+", " ").trim();
        if (descripcion != null && descripcion.isBlank()) descripcion = null;
        if (icono != null && icono.isBlank()) icono = null;
    }
}
