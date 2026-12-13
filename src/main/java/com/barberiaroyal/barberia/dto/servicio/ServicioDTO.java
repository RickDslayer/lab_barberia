package com.barberiaroyal.barberia.dto.servicio;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.regex.Pattern;

public record ServicioDTO(
    @NotBlank @Size(min = 3, max = 60) String nombre,
    @NotNull @DecimalMin("0") @DecimalMax("10000000") @Digits(integer = 8, fraction = 2) BigDecimal precio,
    @NotNull @Min(5) @Max(240) Integer duracionMinutos,
    @Size(max = 200) String descripcion,
    @jakarta.validation.constraints.Pattern(regexp = "scissors|comb|razor|mustache|brush|dryer|spray|bottle|drop|face|towel|child|pole|crown|star|cup", message = "Icono no permitido") String icono,
    @NotNull Boolean activo
) {
    private static final Pattern ESPACIOS = Pattern.compile("\\p{IsWhite_Space}+");

    public ServicioDTO {
        if (nombre != null) nombre = ESPACIOS.matcher(nombre).replaceAll(" ").replaceAll("^ | $", "");
        if (descripcion != null && ESPACIOS.matcher(descripcion).replaceAll("").isEmpty()) descripcion = null;
        if (icono != null && ESPACIOS.matcher(icono).replaceAll("").isEmpty()) icono = null;
    }
}
