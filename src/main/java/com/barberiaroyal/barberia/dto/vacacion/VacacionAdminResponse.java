package com.barberiaroyal.barberia.dto.vacacion;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.time.LocalDate;

public record VacacionAdminResponse(long id, long barberoId, String nombreBarbero,
    LocalDate fechaInicio, LocalDate fechaFin, String motivo, String estado, Instant creadoEn, Long citasAfectadas) {
    // Las lecturas y operaciones no aprobadas no calculan impacto (null, no cero).
    public VacacionAdminResponse(long id, long barberoId, String nombreBarbero,
            LocalDate fechaInicio, LocalDate fechaFin, String motivo, String estado, Instant creadoEn) {
        this(id, barberoId, nombreBarbero, fechaInicio, fechaFin, motivo, estado, creadoEn, null);
    }

    public VacacionAdminResponse conCitasAfectadas(long cantidad) {
        return new VacacionAdminResponse(id, barberoId, nombreBarbero, fechaInicio, fechaFin,
                motivo, estado, creadoEn, cantidad);
    }

    /** Huella de los valores persistidos, sin incluir el nombre editable del barbero. */
    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    public String version() {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            for (Object valor : new Object[]{id,barberoId,fechaInicio,fechaFin,motivo,estado,creadoEn}) {
                if (valor == null) { digest.update("-1:".getBytes(StandardCharsets.UTF_8)); continue; }
                byte[] bytes = valor.toString().getBytes(StandardCharsets.UTF_8);
                digest.update((bytes.length + ":").getBytes(StandardCharsets.UTF_8));
                digest.update(bytes);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
