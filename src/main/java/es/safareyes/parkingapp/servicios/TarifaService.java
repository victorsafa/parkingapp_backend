package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.excepciones.ElementoNoEncontrado;
import es.safareyes.parkingapp.modelos.Tarifa;
import es.safareyes.parkingapp.repositorios.ITarifaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TarifaService {

    private final ITarifaRepository tarifaRepository;

    public Tarifa obtenerTarifaVigente(LocalDate fecha) {
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha es obligatoria");
        }
        return tarifaRepository.findFirstByFechaAplicaLessThanEqualOrderByFechaAplicaDesc(fecha)
                .orElseThrow(() -> new ElementoNoEncontrado("No hay una tarifa vigente para la fecha indicada"));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public Tarifa crearTarifa(Tarifa tarifa) {
        if (tarifa == null || tarifa.getIdTarifa() != null) {
            throw new IllegalArgumentException("Debe indicarse una tarifa nueva sin identificador");
        }
        if (tarifa.getFechaAplica() == null || tarifa.getPrecioPorMinuto() == null
                || tarifa.getMinCortesia() == null || tarifa.getTopeMaximo() == null) {
            throw new IllegalArgumentException("Todos los datos de la tarifa son obligatorios");
        }
        if (tarifa.getPrecioPorMinuto().signum() < 0 || tarifa.getMinCortesia() < 0
                || tarifa.getTopeMaximo().signum() < 0) {
            throw new IllegalArgumentException("Los importes y los minutos no pueden ser negativos");
        }
        return tarifaRepository.save(tarifa);
    }
}
