package es.safareyes.parkingapp.seguridad;

import es.safareyes.parkingapp.repositorios.ITicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PermisosTickets {
    private final ITicketRepository tickets;

    public static boolean esAbonado() {
        var autenticacion = SecurityContextHolder.getContext().getAuthentication();
        return autenticacion != null && autenticacion.getAuthorities().stream()
                .anyMatch(autoridad -> autoridad.getAuthority().equals("ROLE_ABONADO"));
    }

    public static Long idUsuario() {
        try {
            return Long.valueOf(SecurityContextHolder.getContext().getAuthentication().getName());
        } catch (RuntimeException e) {
            throw new AccessDeniedException("Acceso denegado");
        }
    }

    public boolean esPropio(Long idTicket) {
        return tickets.existsByIdTicketAndAbonadoUsuarioIdUsuario(idTicket, idUsuario());
    }
}
