package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.proyecciones.OcupacionActualView;
import es.safareyes.parkingapp.proyecciones.RecaudacionDiariaView;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InformeService {

    private final ITicketRepository ticketRepository;

    public List<RecaudacionDiariaView> obtenerRecaudacionDiaria(LocalDateTime desde, LocalDateTime hasta) {
        if (desde == null || hasta == null || hasta.isBefore(desde)) {
            throw new IllegalArgumentException("El intervalo de fechas no es válido");
        }
        return ticketRepository.obtenerRecaudacionDiaria(desde, hasta);
    }

    public List<OcupacionActualView> obtenerOcupacionActual() {
        return ticketRepository.obtenerOcupacionActual();
    }
}
