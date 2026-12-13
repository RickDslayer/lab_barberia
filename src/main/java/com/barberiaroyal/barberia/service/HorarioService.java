package com.barberiaroyal.barberia.service;

import com.barberiaroyal.barberia.dto.barbero.DiaHorarioRequest;
import com.barberiaroyal.barberia.dto.barbero.BarberoResponse.Jornada;
import com.barberiaroyal.barberia.repository.BarberoRepository;
import com.barberiaroyal.barberia.repository.HorarioRepository;
import com.barberiaroyal.barberia.repository.HorarioRepository.Fila;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service
public class HorarioService {
    private final BarberoRepository barberos;
    private final HorarioRepository horarios;
    public HorarioService(BarberoRepository barberos, HorarioRepository horarios) {
        this.barberos = barberos;
        this.horarios = horarios;
    }

    private record Bloque(int inicio, int fin) {
        String inicioSql() { return hora(inicio); }
        String finSql() { return hora(fin); }
    }
    private record Dia(boolean activo, List<Bloque> bloques) {}

    @Transactional
    public List<Jornada> actualizar(long barberoId, List<DiaHorarioRequest> diasEditados) {
        // Validar todos los días de entrada antes de cualquier escritura.
        validarEstructura(diasEditados);
        barberos.bloquear(barberoId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "El barbero no existe."));
        List<Fila> anteriores = horarios.bloquearYLeer(barberoId);
        Map<Integer, Dia> cambios = validar(diasEditados, anteriores);

        boolean activo = cambios.values().stream().anyMatch(Dia::activo)
                || anteriores.stream().anyMatch(f -> f.dia() >= 1 && f.dia() <= 6
                && !cambios.containsKey(f.dia()) && f.activo());
        if (!activo) throw invalido("Debe existir al menos un día activo de lunes a sábado.");

        // Solo se escriben días enviados. Los datos históricos omitidos no se normalizan.
        for (var entrada : cambios.entrySet()) {
            int dia = entrada.getKey();
            Dia cambio = entrada.getValue();
            Map<String, Fila> previas = new HashMap<>();
            for (Fila fila : anteriores) if (fila.dia() == dia) previas.put(fila.inicio(), fila);
            for (Bloque bloque : cambio.bloques()) {
                Fila fila = previas.remove(bloque.inicioSql());
                if (fila == null) {
                    horarios.insertar(barberoId, dia, bloque.inicioSql(), bloque.finSql(), cambio.activo());
                } else if (!fila.fin().equals(bloque.finSql()) || fila.activo() != cambio.activo()) {
                    horarios.actualizar(fila.id(), barberoId, bloque.finSql(), cambio.activo());
                }
            }
            for (Fila fila : previas.values()) horarios.retirar(fila.id(), barberoId);
        }
        return horarios.bloquearYLeer(barberoId).stream().map(Fila::respuesta).toList();
    }

    private static void validarEstructura(List<DiaHorarioRequest> dias) {
        if (dias == null || dias.size() > 6) throw invalido("Envía hasta seis días editables.");
        Set<Integer> vistos = new HashSet<>();
        for (DiaHorarioRequest dia : dias) {
            if (dia == null || dia.dia() == null || dia.dia() < 1 || dia.dia() > 6
                    || dia.activo() == null || dia.bloques() == null || dia.bloques().isEmpty()
                    || dia.bloques().size() > 48)
                throw invalido("Cada día de lunes a sábado necesita estado y uno a 48 bloques.");
            if (!vistos.add(dia.dia())) throw invalido("No se puede repetir un día.");
            for (var bloque : dia.bloques()) {
                if (bloque == null || bloque.inicio() == null || bloque.fin() == null)
                    throw invalido("Bloque inválido.");
            }
        }
    }

    private static Map<Integer, Dia> validar(List<DiaHorarioRequest> dias, List<Fila> anteriores) {
        Map<Integer, Dia> resultado = new TreeMap<>();
        for (DiaHorarioRequest dia : dias) {
            List<Bloque> bloques = new ArrayList<>();
            for (var bloque : dia.bloques()) {
                int inicio = minutos(bloque.inicio()), fin = minutos(bloque.fin());
                if (inicio >= fin) throw invalido("La salida debe ser posterior a la entrada.");
                // La importación admite minutos distintos de 00/30. Solo se tolera un bloque
                // fuera de cuadrícula si coincide exactamente con uno ya almacenado.
                if (inicio % 30 != 0 || fin % 30 != 0) {
                    boolean historico = anteriores.stream().anyMatch(f -> f.dia() == dia.dia()
                            && f.inicio().equals(hora(inicio)) && f.fin().equals(hora(fin)));
                    if (!historico) throw invalido("Los bloques nuevos o modificados deben respetar la media hora.");
                }
                bloques.add(new Bloque(inicio, fin));
            }
            bloques.sort(Comparator.comparingInt(Bloque::inicio));
            for (int i = 1; i < bloques.size(); i++) {
                if (bloques.get(i).inicio() < bloques.get(i - 1).fin())
                    throw invalido("Los bloques del día " + dia.dia() + " se superponen.");
            }
            resultado.put(dia.dia(), new Dia(dia.activo(), bloques));
        }
        return resultado;
    }

    private static int minutos(String valor) {
        if (valor == null || !valor.matches("(?:[01]\\d|2[0-3]):[0-5]\\d|24:00"))
            throw invalido("Usa horas HH:mm, de 00:00 a 24:00.");
        return Integer.parseInt(valor.substring(0, 2)) * 60 + Integer.parseInt(valor.substring(3));
    }
    private static String hora(int minutos) {
        return String.format(Locale.ROOT, "%02d:%02d:00", minutos / 60, minutos % 60);
    }
    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}
