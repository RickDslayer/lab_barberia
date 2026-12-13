package com.barberiaroyal.barberia.dto.servicio;
import com.barberiaroyal.barberia.entity.Servicios;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
public record ServicioResponse(Long id, String nombre, BigDecimal precio, Integer duracionMinutos,
                               String descripcion, boolean activo, String icono) {
    // Conserva la representacion decimal del catalogo importado para el editor HTML.
    @JsonProperty("precioExacto")
    public String precioExacto() { return precio.stripTrailingZeros().toPlainString(); }

    public static ServicioResponse de(Servicios s) {
        return new ServicioResponse(s.getId(), s.getNombre(), s.getPrecio(), s.getDuracionMinutos(),
                s.getDescripcion(), s.isActivo(), s.getIcono());
    }
}
