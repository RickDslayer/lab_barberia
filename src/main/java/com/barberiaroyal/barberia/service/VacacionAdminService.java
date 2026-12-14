package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.vacacion.*;
import com.barberiaroyal.barberia.exception.VacacionInvalidaException;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import com.barberiaroyal.barberia.repository.VacacionRepository;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VacacionAdminService {
    private final BarberoRepository barberos;
    private final VacacionRepository vacaciones;
    private final ImpactoVacacionesService impacto;
    public VacacionAdminService(BarberoRepository barberos, VacacionRepository vacaciones,
                                ImpactoVacacionesService impacto) {
        this.barberos = barberos; this.vacaciones = vacaciones; this.impacto = impacto;
    }

    // Solo desde escrituras administrativas, mientras sigue tomado el bloqueo del padre.
    private VacacionAdminResponse conImpacto(VacacionAdminResponse definitiva) {
        if (!"aprobado".equals(definitiva.estado())) return definitiva;
        return definitiva.conCitasAfectadas(impacto.contar(definitiva.barberoId(),
                definitiva.fechaInicio(), definitiva.fechaFin()));
    }

    @Transactional(readOnly = true)
    public List<VacacionAdminResponse> listar() { return vacaciones.listarAdmin(); }

    @Transactional(readOnly = true)
    public long pendientes() { return vacaciones.contarPendientes(); }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public VacacionAdminResponse guardar(Long id, VacacionAdminRequest datos) {
        var validos = validar(datos);
        if (id == null) {
            bloquear(validos.barberoId());
            comprobarCruce(validos, null);
            return conImpacto(vacaciones.insertarAdmin(validos));
        }
        var antes = buscar(id);
        // Orden global de padres, incluso si se mueve una solicitud.
        long anterior = antes.barberoId(), nuevo = validos.barberoId();
        bloquear(Math.min(anterior, nuevo));
        if (anterior != nuevo) bloquear(Math.max(anterior, nuevo));
        var actual = releer(antes, validos.original());
        if (actual.barberoId() == nuevo && Objects.equals(actual.fechaInicio(), validos.fechaInicio())
                && Objects.equals(actual.fechaFin(), validos.fechaFin()) && Objects.equals(actual.motivo(), validos.motivo())
                && actual.estado().equals(validos.estado())) return conImpacto(actual);
        comprobarCruce(validos, id);
        if (vacaciones.editarAdmin(id, actual.barberoId(), validos) != 1) throw conflicto();
        return conImpacto(buscar(id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public VacacionAdminResponse resolver(long id, VacacionEstadoRequest datos) {
        var errores = new LinkedHashMap<String,String>();
        if (datos == null || !estadoValido(datos.estadoEsperado())) errores.put("estadoEsperado", "Indica un estado válido.");
        if (datos == null || !estadoValido(datos.estado())) errores.put("estado", "Indica un estado válido.");
        if (!errores.isEmpty()) throw new VacacionInvalidaException(errores);
        var antes = buscar(id);
        bloquear(antes.barberoId());
        var actual = releer(antes, datos.original());
        if (!actual.estado().equals(datos.estadoEsperado())) throw conflicto();
        if (actual.estado().equals(datos.estado())) return conImpacto(actual);
        comprobarCruce(new VacacionAdminRequest(actual.barberoId(), actual.fechaInicio(), actual.fechaFin(),
            actual.motivo(), datos.estado(), null), id);
        if (vacaciones.resolverAdmin(id, actual.barberoId(), datos.estadoEsperado(), datos.estado()) != 1)
            throw conflicto();
        return conImpacto(buscar(id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void eliminar(long id, String estadoEsperado, String versionEsperada) {
        if (estadoEsperado != null && !estadoValido(estadoEsperado))
            throw new VacacionInvalidaException(Map.of("estadoEsperado", "Indica un estado válido."));
        var antes = buscar(id);
        bloquear(antes.barberoId());
        var actual = releer(antes, null);
        if (estadoEsperado != null && !estadoEsperado.equals(actual.estado())) throw conflicto();
        if (versionEsperada != null && !("\"" + actual.version() + "\"").equals(versionEsperada)) throw conflicto();
        if (vacaciones.eliminarAdmin(id, actual.barberoId(), actual.estado()) != 1) throw conflicto();
    }

    private VacacionAdminResponse buscar(long id) {
        return vacaciones.buscarAdmin(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "La solicitud no existe."));
    }

    private VacacionAdminResponse releer(VacacionAdminResponse antes, VacacionAdminResponse original) {
        var actual = buscar(antes.id());
        if (!mismaVacacion(antes, actual) || (original != null && !mismaVacacion(original, actual))) throw conflicto();
        return actual;
    }

    private static boolean mismaVacacion(VacacionAdminResponse a, VacacionAdminResponse b) {
        return a.id() == b.id() && a.barberoId() == b.barberoId()
            && Objects.equals(a.fechaInicio(), b.fechaInicio()) && Objects.equals(a.fechaFin(), b.fechaFin())
            && Objects.equals(a.motivo(), b.motivo()) && Objects.equals(a.estado(), b.estado())
            && Objects.equals(a.creadoEn(), b.creadoEn());
    }

    private void bloquear(long id) {
        barberos.bloquear(id).orElseThrow(() ->
            new VacacionInvalidaException(Map.of("barberoId", "El barbero no existe.")));
    }

    private void comprobarCruce(VacacionAdminRequest datos, Long excepto) {
        if (!"rechazado".equals(datos.estado()) && vacaciones.hayCruceAdmin(datos.barberoId(),
                datos.fechaInicio(), datos.fechaFin(), excepto))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existen vacaciones pendientes o aprobadas en esas fechas.");
    }

    private static boolean estadoValido(String estado) {
        return "pendiente".equals(estado) || "aprobado".equals(estado) || "rechazado".equals(estado);
    }

    static VacacionAdminRequest validar(VacacionAdminRequest datos) {
        var errores = new LinkedHashMap<String,String>();
        if (datos == null) throw new VacacionInvalidaException(Map.of("barberoId", "Indica el barbero."));
        if (datos.barberoId() == null || datos.barberoId() <= 0) errores.put("barberoId", "Indica el barbero.");
        if (datos.fechaInicio() == null || datos.fechaInicio().getYear() < 1000 || datos.fechaInicio().getYear() > 9999)
            errores.put("fechaInicio", "Indica una fecha inicial válida para MySQL.");
        if (datos.fechaFin() == null || datos.fechaFin().getYear() < 1000 || datos.fechaFin().getYear() > 9999 || (datos.fechaInicio() != null && datos.fechaFin().isBefore(datos.fechaInicio())))
            errores.put("fechaFin", "La fecha final debe ser igual o posterior a la inicial.");
        if (!estadoValido(datos.estado())) errores.put("estado", "Indica un estado válido.");
        String motivo = ValidacionVacaciones.normalizarMotivo(datos.motivo());
        if (motivo != null && motivo.codePointCount(0, motivo.length()) > 120)
            errores.put("motivo", "El motivo no puede superar 120 caracteres.");
        if (!errores.isEmpty()) throw new VacacionInvalidaException(errores);
        return new VacacionAdminRequest(datos.barberoId(), datos.fechaInicio(), datos.fechaFin(), motivo, datos.estado(), datos.original());
    }

    private static ResponseStatusException conflicto() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "La solicitud cambió en otra sesión. Recarga los datos.");
    }
}
