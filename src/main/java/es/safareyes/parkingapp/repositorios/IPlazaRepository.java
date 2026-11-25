package es.safareyes.parkingapp.repositorios;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface IPlazaRepository extends JpaRepository<Plaza, Long> {

    boolean existsByNumeroAndPlanta(Integer numero, Integer planta);

    Page<Plaza> findByPlantaAndTipoAndEstado(
            Integer planta,
            TipoPlaza tipo,
            EstadoPlaza estado,
            Pageable pageable
    );

    List<Plaza> findByPlantaAndTipoAndEstado(
            Integer planta,
            TipoPlaza tipo,
            EstadoPlaza estado
    );

    Optional<Plaza> findFirstByTipoAndEstadoOrderByPlantaDescNumeroAsc(
            TipoPlaza tipo,
            EstadoPlaza estado
    );

    long countByPlantaAndEstado(
            Integer planta,
            EstadoPlaza estado
    );

    @Transactional
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE Plaza p
            SET p.estado = :nuevoEstado
            WHERE p.idPlaza = :id
            AND p.estado = :estadoActual
            """)
    int cambiarEstadoSiCoincide(
            @Param("id") Long id,
            @Param("estadoActual") EstadoPlaza estadoActual,
            @Param("nuevoEstado") EstadoPlaza nuevoEstado
    );
}
