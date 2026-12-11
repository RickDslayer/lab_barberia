package com.barberiaroyal.barberia.dto.servicio;
import com.barberiaroyal.barberia.entity.Servicios;
import java.math.BigDecimal;
public record ServicioResponse(Long id, String nombre, BigDecimal precio, Integer duracionMinutos,
                               String descripcion, boolean activo, String icono) {
    public static ServicioResponse de(Servicios s) {
        return new ServicioResponse(s.getId(), s.getNombre(), s.getPrecio(), s.getDuracionMinutos(),
                s.getDescripcion(), s.isActivo(), s.getIcono());
    }
}
