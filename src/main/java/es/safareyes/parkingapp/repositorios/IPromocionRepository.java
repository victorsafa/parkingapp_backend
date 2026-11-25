package es.safareyes.parkingapp.repositorios;

import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.TipoPromocion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IPromocionRepository extends JpaRepository<Promocion, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Promocion p WHERE p.idPromocion = :id")
    Optional<Promocion> findByIdParaActualizar(@Param("id") Long id);

    List<Promocion> findByActivaTrue();

    List<Promocion> findByTipoAndActivaTrue(
            TipoPromocion tipo
    );

    List<Promocion> findByTicketIdTicket(
            Long idTicket
    );
}
