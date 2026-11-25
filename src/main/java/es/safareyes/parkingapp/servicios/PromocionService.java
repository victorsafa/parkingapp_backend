package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.excepciones.ElementoNoEncontrado;
import es.safareyes.parkingapp.excepciones.RelacionNoEncontrada;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.modelos.TipoPromocion;
import es.safareyes.parkingapp.repositorios.IPromocionRepository;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PromocionService {

    private final IPromocionRepository promocionRepository;
    private final ITicketRepository ticketRepository;

    public List<Promocion> listarActivas() {
        return promocionRepository.findByActivaTrue();
    }

    public List<Promocion> obtenerPorTipo(TipoPromocion tipo) {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de promoción es obligatorio");
        }
        return promocionRepository.findByTipoAndActivaTrue(tipo);
    }

    public List<Promocion> obtenerPorTicket(Long idTicket) {
        return promocionRepository.findByTicketIdTicket(idTicket);
    }

    @Transactional
    public Promocion asociarATicket(Long idPromocion, Long idTicket) {
        Promocion promocion = promocionRepository.findById(idPromocion)
                .orElseThrow(() -> new RelacionNoEncontrada("No existe la promoción"));
        Ticket ticket = ticketRepository.findDetalleById(idTicket)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe el ticket"));
        if (!Boolean.TRUE.equals(promocion.getActiva())) {
            throw new IllegalStateException("La promoción no está activa");
        }
        if (ticket.getEstado() != EstadoTicket.ACTIVO) {
            throw new IllegalStateException("Solo se pueden aplicar promociones a tickets activos");
        }
        if (promocion.getTicket() != null) {
            if (!promocion.getTicket().getIdTicket().equals(idTicket)) {
                throw new IllegalStateException("La promoción ya pertenece a otro ticket");
            }
            return promocion;
        }
        promocion.setTicket(ticket);
        ticket.getPromociones().add(promocion);
        return promocionRepository.save(promocion);
    }
}
