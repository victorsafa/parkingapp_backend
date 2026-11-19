package es.safareyes.parkingapp.repositorios;

import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.TipoPromocion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IPromocionRepository extends JpaRepository<Promocion, Long> {

    List<Promocion> findByActivaTrue();

    List<Promocion> findByTipoAndActivaTrue(
            TipoPromocion tipo
    );

    List<Promocion> findByTicketIdTicket(
            Long idTicket
    );
}