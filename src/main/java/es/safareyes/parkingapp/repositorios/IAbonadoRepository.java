package es.safareyes.parkingapp.repositorios;

import es.safareyes.parkingapp.modelos.Abonado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface IAbonadoRepository extends JpaRepository<Abonado, Long> {

    Optional<Abonado> findByMatricula(String matricula);

    boolean existsByMatricula(String matricula);

    boolean existsByMatriculaAndFechaIniLessThanEqualAndFechaFinGreaterThanEqual(
            String matricula,
            LocalDate fechaInicio,
            LocalDate fechaFin
    );

    Optional<Abonado> findByUsuarioIdUsuario(Long idUsuario);
}