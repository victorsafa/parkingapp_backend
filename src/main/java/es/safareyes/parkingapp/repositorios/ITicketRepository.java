package es.safareyes.parkingapp.repositorios;

import es.safareyes.parkingapp.dtos.RecaudacionPorEstadoDto;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.dtos.OcupacionActualView;
import es.safareyes.parkingapp.dtos.RecaudacionDiariaView;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ITicketRepository
        extends JpaRepository<Ticket, Long>,
        JpaSpecificationExecutor<Ticket> {

    boolean existsByIdTicketAndAbonadoUsuarioIdUsuario(Long idTicket, Long idUsuario);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Ticket t WHERE t.idTicket = :id")
    Optional<Ticket> findByIdParaActualizar(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Ticket t WHERE t.matricula = :matricula AND t.estado = :estado")
    Optional<Ticket> findByMatriculaAndEstadoParaActualizar(
            @Param("matricula") String matricula,
            @Param("estado") EstadoTicket estado
    );

    Optional<Ticket> findByMatriculaAndEstado(
            String matricula,
            EstadoTicket estado
    );

    boolean existsByMatriculaAndEstado(
            String matricula,
            EstadoTicket estado
    );

    Page<Ticket> findAllByOrderByHoraEntradaDesc(
            Pageable pageable
    );

    @Override
    @EntityGraph(attributePaths = {"plaza", "tarifa", "abonado"})
    Page<Ticket> findAll(Specification<Ticket> filtros, Pageable pagina);

    Optional<Ticket> findByIdTicket(
            Long idTicket
    );

    Page<Ticket> findByAbonadoIdAbonado(
            Long idAbonado,
            Pageable pageable
    );

    List<Ticket> findByHoraEntradaBetween(
            LocalDateTime desde,
            LocalDateTime hasta
    );

    @Query("""
            SELECT t
            FROM Ticket t
            WHERE t.estado = :estado
            AND t.horaSalida BETWEEN :desde AND :hasta
            ORDER BY t.horaSalida ASC
            """)
    List<Ticket> findTicketsEntreFechas(
            @Param("estado") EstadoTicket estado,
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta
    );

    @Query("""
            SELECT t
            FROM Ticket t
            JOIN t.plaza p
            WHERE p.planta = :planta
            AND t.estado = :estado
            ORDER BY t.horaEntrada DESC
            """)
    List<Ticket> findTicketsPorPlantaYEstado(
            @Param("planta") Integer planta,
            @Param("estado") EstadoTicket estado
    );

    @Query("""
            SELECT new es.safareyes.parkingapp.dtos.RecaudacionPorEstadoDto(
                t.estado,
                SUM(t.importe)
            )
            FROM Ticket t
            WHERE t.importe IS NOT NULL
            GROUP BY t.estado
            """)
    List<RecaudacionPorEstadoDto> obtenerRecaudacionPorEstado();

    @Query(
            value = """
                    SELECT
                        DATE_TRUNC('day', t.hora_salida)::date AS fecha,
                        COALESCE(SUM(t.importe), 0) AS total
                    FROM tickets t
                    WHERE t.estado = 'PAGADO'
                    AND t.hora_salida BETWEEN :desde AND :hasta
                    GROUP BY DATE_TRUNC('day', t.hora_salida)
                    ORDER BY fecha
                    """,
            nativeQuery = true
    )
    List<RecaudacionDiariaView> obtenerRecaudacionDiaria(
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta
    );

    @Query(
            value = """
                    SELECT
                        p.planta AS planta,
                        COUNT(t.id_ticket) AS ocupadas,
                        COALESCE(
                            AVG(
                                EXTRACT(
                                    EPOCH FROM (CURRENT_TIMESTAMP - t.hora_entrada)
                                ) / 60.0
                            ),
                            0
                        ) AS "estanciaMedia"
                    FROM plazas p
                    LEFT JOIN tickets t
                        ON t.id_plaza = p.id_plaza
                        AND t.estado = 'ACTIVO'
                    GROUP BY p.planta
                    ORDER BY p.planta DESC
                    """,
            nativeQuery = true
    )
    List<OcupacionActualView> obtenerOcupacionActual();

    @EntityGraph(
            attributePaths = {
                    "plaza",
                    "tarifa",
                    "abonado",
                    "promociones"
            }
    )
    @Query("""
            SELECT t
            FROM Ticket t
            WHERE t.idTicket = :id
            """)
    Optional<Ticket> findDetalleById(
            @Param("id") Long id
    );
}
