package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.servicio.ServicioActivoRequest;
import com.barberiaroyal.barberia.dto.servicio.ServicioDTO;
import com.barberiaroyal.barberia.dto.servicio.ServicioResponse;
import com.barberiaroyal.barberia.entity.Servicios;
import com.barberiaroyal.barberia.exception.ServicioConflictException;
import com.barberiaroyal.barberia.exception.ServicioNotFoundException;
import com.barberiaroyal.barberia.repository.CitasRepository;
import com.barberiaroyal.barberia.repository.ServicioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Sort;
import org.springframework.dao.DataIntegrityViolationException;
import java.sql.SQLException;
import java.util.List;

@Service
public class ServicioService {
    private final ServicioRepository servicios;
    private final CitasRepository citas;

    public ServicioService(ServicioRepository servicios, CitasRepository citas) {
        this.servicios = servicios;
        this.citas = citas;
    }

    @Transactional(readOnly = true)
    public List<ServicioResponse> listar() {
        return servicios.findAll(Sort.by("id")).stream().map(ServicioResponse::de).toList();
    }

    @Transactional
    public ServicioResponse crear(ServicioDTO dto) {
        if (servicios.existsByNombreNormalizado(dto.nombre())) throw duplicado();
        return guardar(new Servicios(dto.nombre(), dto.precio(), dto.duracionMinutos(),
                dto.descripcion(), dto.activo(), dto.icono()));
    }

    @Transactional
    public ServicioResponse editar(Long id, ServicioDTO dto) {
        Servicios s = buscar(id);
        if (servicios.existsByNombreNormalizadoAndIdNot(dto.nombre(), id)) throw duplicado();
        s.setNombre(dto.nombre());
        s.setPrecio(dto.precio());
        s.setDuracionMinutos(dto.duracionMinutos());
        s.setDescripcion(dto.descripcion());
        s.setIcono(dto.icono());
        s.setActivo(dto.activo());
        return guardar(s);
    }

    @Transactional
    public ServicioResponse cambiarActivo(Long id, ServicioActivoRequest dto) {
        Servicios s = buscar(id);
        s.setActivo(dto.activo());
        return guardar(s);
    }

    @Transactional
    public void eliminar(Long id) {
        Servicios s = buscar(id);
        if (citas.existsByServicio_Id(id) || servicios.contarDetallesPorServicio(id) > 0)
            throw referenciado();
        try {
            servicios.delete(s);
            servicios.flush();
        } catch (DataIntegrityViolationException e) {
            if (codigoMysql(e, 1451)) throw referenciado();
            throw e;
        }
    }

    private Servicios buscar(Long id) {
        return servicios.findById(id).orElseThrow(() -> new ServicioNotFoundException("Servicio no encontrado"));
    }

    private ServicioResponse guardar(Servicios s) {
        try {
            return ServicioResponse.de(servicios.saveAndFlush(s));
        } catch (DataIntegrityViolationException e) {
            if (codigoMysql(e, 1062)) throw duplicado();
            throw e;
        }
    }

    private static boolean codigoMysql(Throwable e, int codigo) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql && sql.getErrorCode() == codigo) return true;
        }
        return false;
    }

    private static ServicioConflictException duplicado() {
        return new ServicioConflictException("nombre", "Ya existe un servicio con ese nombre");
    }
    private static ServicioConflictException referenciado() {
        return new ServicioConflictException("id", "Servicio asociado a citas. Puedes desactivarlo.");
    }
}
