package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.excepciones.ElementoNoEncontrado;
import es.safareyes.parkingapp.excepciones.ElementoDuplicado;
import es.safareyes.parkingapp.excepciones.ReglaNegocioException;
import es.safareyes.parkingapp.excepciones.RelacionNoEncontrada;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.modelos.TipoPromocion;
import es.safareyes.parkingapp.repositorios.IPromocionRepository;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PromocionService {

    private final IPromocionRepository promocionRepository;
    private final ITicketRepository ticketRepository;

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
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
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
    public Promocion asociarATicket(Long idPromocion, Long idTicket) {
        Promocion promocion = promocionRepository.findByIdParaActualizar(idPromocion)
                .orElseThrow(() -> new RelacionNoEncontrada("No existe la promoción"));
        Ticket ticket = ticketRepository.findByIdParaActualizar(idTicket)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe el ticket"));
        if (promocion.getTicket() != null) {
            if (promocion.getTicket().getIdTicket().equals(idTicket)) {
                throw new ElementoDuplicado("La promoción ya está aplicada a este ticket");
            }
            throw new IllegalStateException("La promoción ya pertenece a otro ticket");
        }
        if (!Boolean.TRUE.equals(promocion.getActiva())) {
            throw new ReglaNegocioException("La promoción no está activa");
        }
        if (ticket.getEstado() != EstadoTicket.ACTIVO) {
            throw new ReglaNegocioException("Solo se pueden aplicar promociones a tickets activos");
        }
        if (promocion.getMinDescuento() == null || promocion.getMinDescuento() < 0) {
            throw new ReglaNegocioException("Los minutos de descuento no pueden ser nulos ni negativos");
        }
        long minutos = promocion.getMinDescuento();
        for (Promocion aplicada : ticket.getPromociones()) {
            if (Boolean.TRUE.equals(aplicada.getActiva())) {
                if (aplicada.getMinDescuento() == null || aplicada.getMinDescuento() < 0) {
                    throw new ReglaNegocioException("Los minutos de descuento no pueden ser nulos ni negativos");
                }
                minutos += aplicada.getMinDescuento();
            }
        }
        if (minutos > 180) {
            throw new ReglaNegocioException("Un ticket no puede acumular más de 180 minutos de promoción");
        }
        promocion.setTicket(ticket);
        ticket.getPromociones().add(promocion);
        ticket.setDescuento((int) minutos);
        return promocionRepository.save(promocion);
    }
}
