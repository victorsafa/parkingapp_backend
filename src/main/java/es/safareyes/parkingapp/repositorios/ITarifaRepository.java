package es.safareyes.parkingapp.repositorios;

import es.safareyes.parkingapp.modelos.Tarifa;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface ITarifaRepository extends JpaRepository<Tarifa, Long> {

    Optional<Tarifa> findFirstByFechaAplicaLessThanEqualOrderByFechaAplicaDesc(
            LocalDate fecha
    );

    List<Tarifa> findAllByOrderByFechaAplicaDesc();
}