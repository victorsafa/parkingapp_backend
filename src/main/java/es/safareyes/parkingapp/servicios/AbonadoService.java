package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.modelos.Abonado;
import es.safareyes.parkingapp.repositorios.IAbonadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AbonadoService {

    private final IAbonadoRepository abonadoRepository;

    public Optional<Abonado> buscarPorMatricula(String matricula) {
        return abonadoRepository.findByMatricula(matricula);
    }

    public boolean estaVigente(String matricula, LocalDate fecha) {
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha es obligatoria");
        }
        return abonadoRepository.existsByMatriculaAndFechaIniLessThanEqualAndFechaFinGreaterThanEqual(
                matricula, fecha, fecha);
    }

    public boolean estaVigente(Abonado abonado, LocalDate fecha) {
        if (fecha == null) {
            throw new IllegalArgumentException("La fecha es obligatoria");
        }
        return abonado != null && !fecha.isBefore(abonado.getFechaIni()) && !fecha.isAfter(abonado.getFechaFin());
    }

    public Optional<Abonado> buscarVigentePorMatricula(String matricula, LocalDate fecha) {
        return buscarPorMatricula(matricula).filter(abonado -> estaVigente(abonado, fecha));
    }

    @Transactional
    public Abonado crearAbonado(Abonado abonado) {
        if (abonado == null || abonado.getIdAbonado() != null) {
            throw new IllegalArgumentException("Debe indicarse un abonado nuevo sin identificador");
        }
        if (abonado.getNombre() == null || abonado.getNombre().isBlank()
                || abonado.getEmail() == null || abonado.getEmail().isBlank()
                || abonado.getMatricula() == null || abonado.getMatricula().isBlank()
                || abonado.getMatricula().length() > 7
                || abonado.getFechaIni() == null || abonado.getFechaFin() == null) {
            throw new IllegalArgumentException("Los datos del abonado son obligatorios y la matrícula admite hasta 7 caracteres");
        }
        if (abonado.getFechaFin().isBefore(abonado.getFechaIni())) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la inicial");
        }
        if (abonadoRepository.existsByMatricula(abonado.getMatricula())) {
            throw new IllegalStateException("Ya existe un abonado con esa matrícula");
        }
        return abonadoRepository.save(abonado);
    }
}
