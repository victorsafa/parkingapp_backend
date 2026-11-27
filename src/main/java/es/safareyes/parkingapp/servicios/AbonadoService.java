package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.excepciones.RelacionNoEncontrada;
import es.safareyes.parkingapp.modelos.Abonado;
import es.safareyes.parkingapp.repositorios.IAbonadoRepository;
import es.safareyes.parkingapp.repositorios.IUsuarioRepository;
import es.safareyes.parkingapp.validaciones.ValidadorMatricula;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AbonadoService {

    private final IAbonadoRepository abonadoRepository;
    private final IUsuarioRepository usuarioRepository;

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
    @PreAuthorize("hasRole('ADMIN')")
    public Abonado crearAbonado(Abonado abonado) {
        return crearAbonado(abonado, null);
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public Abonado crearAbonado(Abonado abonado, Long idUsuario) {
        if (abonado == null || abonado.getIdAbonado() != null) {
            throw new IllegalArgumentException("Debe indicarse un abonado nuevo sin identificador");
        }
        if (abonado.getNombre() == null || abonado.getNombre().isBlank()
                || abonado.getEmail() == null || abonado.getEmail().isBlank()
                || abonado.getFechaIni() == null || abonado.getFechaFin() == null) {
            throw new IllegalArgumentException("Los datos del abonado son obligatorios");
        }
        if (abonado.getFechaFin().isBefore(abonado.getFechaIni())) {
            throw new IllegalArgumentException("La fecha final no puede ser anterior a la inicial");
        }
        String matriculaNormalizada = ValidadorMatricula.normalizar(abonado.getMatricula());
        if (abonadoRepository.existsByMatricula(matriculaNormalizada)) {
            throw new IllegalStateException("Ya existe un abonado con esa matrícula");
        }
        if (idUsuario != null) {
            abonado.setUsuario(usuarioRepository.findById(idUsuario)
                    .orElseThrow(() -> new RelacionNoEncontrada("No existe el usuario indicado")));
        }
        abonado.setMatricula(matriculaNormalizada);
        return abonadoRepository.save(abonado);
    }
}
