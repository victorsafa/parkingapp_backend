package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.conversores.TicketMapper;
import es.safareyes.parkingapp.dtos.CrearEntradaDTO;
import es.safareyes.parkingapp.dtos.ImporteTicketDTO;
import es.safareyes.parkingapp.dtos.PagarTicketDTO;
import es.safareyes.parkingapp.dtos.TicketDTO;
import es.safareyes.parkingapp.excepciones.ElementoNoEncontrado;
import es.safareyes.parkingapp.excepciones.ReglaNegocioException;
import es.safareyes.parkingapp.modelos.Abonado;
import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.Promocion;
import es.safareyes.parkingapp.modelos.Tarifa;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TicketService {

    private final ITicketRepository ticketRepository;
    private final PlazaService plazaService;
    private final TarifaService tarifaService;
    private final AbonadoService abonadoService;
    private TicketMapper ticketMapper;

    @Autowired
    public TicketService(ITicketRepository ticketRepository, PlazaService plazaService,
                         TarifaService tarifaService, AbonadoService abonadoService, TicketMapper ticketMapper) {
        this(ticketRepository, plazaService, tarifaService, abonadoService);
        this.ticketMapper = ticketMapper;
    }

    public Page<TicketDTO> listarTicketsDto(Pageable pageable) {
        return listarTickets(pageable).map(ticketMapper::toDto);
    }

    public TicketDTO obtenerDetalleDto(Long idTicket) {
        return ticketMapper.toDto(obtenerDetalle(idTicket));
    }

    @Transactional
    public TicketDTO crearEntrada(CrearEntradaDTO dto) {
        return ticketMapper.toDto(crearEntrada(dto.matricula(), dto.tipo()));
    }

    public ImporteTicketDTO consultarImporteActual(String matricula) {
        Ticket ticket = buscarActivoPorMatricula(matricula)
                .orElseThrow(() -> new ElementoNoEncontrado("No hay un ticket activo para esa matrícula"));
        return ticketMapper.toImporteDto(ticket, consultarImporteActual(ticket.getIdTicket()));
    }

    @Transactional
    public TicketDTO pagarTicket(PagarTicketDTO dto) {
        Ticket ticket = buscarActivoPorMatricula(dto.matricula())
                .orElseThrow(() -> new ElementoNoEncontrado("No hay un ticket activo para esa matrícula"));
        return ticketMapper.toDto(pagarTicket(ticket.getIdTicket()));
    }

    public Optional<Ticket> buscarActivoPorMatricula(String matricula) {
        return ticketRepository.findByMatriculaAndEstado(matricula, EstadoTicket.ACTIVO);
    }

    public boolean tieneTicketActivo(String matricula) {
        return ticketRepository.existsByMatriculaAndEstado(matricula, EstadoTicket.ACTIVO);
    }

    @Transactional
    public Ticket crearEntrada(String matricula, TipoPlaza tipo) {
        if (matricula == null || matricula.isBlank() || matricula.length() > 7) {
            throw new IllegalArgumentException("La matrícula es obligatoria y admite hasta 7 caracteres");
        }
        if (tieneTicketActivo(matricula)) {
            throw new IllegalStateException("La matrícula ya tiene un ticket activo");
        }
        LocalDateTime entrada = LocalDateTime.now();
        Tarifa tarifa = tarifaService.obtenerTarifaVigente(entrada.toLocalDate());
        Abonado abonado = abonadoService.buscarVigentePorMatricula(matricula, entrada.toLocalDate()).orElse(null);
        Plaza plaza = plazaService.buscarPrimeraLibre(tipo)
                .orElseThrow(() -> new IllegalStateException("No hay plazas libres del tipo solicitado"));
        plaza = plazaService.cambiarEstado(plaza.getIdPlaza(), EstadoPlaza.LIBRE, EstadoPlaza.OCUPADA);

        Ticket ticket = Ticket.builder()
                .matricula(matricula)
                .horaEntrada(entrada)
                .estado(EstadoTicket.ACTIVO)
                .plaza(plaza)
                .tarifa(tarifa)
                .abonado(abonado)
                .descuento(0)
                .build();
        return ticketRepository.save(ticket);
    }

    public Page<Ticket> listarTickets(Pageable pageable) {
        return ticketRepository.findAllByOrderByHoraEntradaDesc(pageable);
    }

    public Ticket obtenerDetalle(Long idTicket) {
        return ticketRepository.findDetalleById(idTicket)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe el ticket"));
    }

    public BigDecimal consultarImporteActual(Long idTicket) {
        Ticket ticket = obtenerDetalle(idTicket);
        if (ticket.getEstado() == EstadoTicket.PAGADO) {
            return ticket.getImporte();
        }
        LocalDateTime ahora = LocalDateTime.now();
        if (abonadoService.estaVigente(ticket.getMatricula(), ahora.toLocalDate())) {
            return BigDecimal.ZERO.setScale(2);
        }
        int minutos = calcularMinutos(ticket.getHoraEntrada(), ahora);
        return calcularImporte(ticket.getTarifa(), minutos, calcularDescuento(ticket));
    }

    @Transactional
    public Ticket pagarTicket(Long idTicket) {
        Ticket ticket = obtenerDetalle(idTicket);
        if (ticket.getEstado() != EstadoTicket.ACTIVO) {
            throw new IllegalStateException("El ticket ya está pagado");
        }
        LocalDateTime salida = LocalDateTime.now();
        int minutos = calcularMinutos(ticket.getHoraEntrada(), salida);
        int descuento = calcularDescuento(ticket);
        BigDecimal importeSinDescuento = calcularImporte(ticket.getTarifa(), minutos, 0);
        BigDecimal importeFinal = calcularImporte(ticket.getTarifa(), minutos, descuento);
        Abonado abonado = abonadoService.buscarVigentePorMatricula(
                ticket.getMatricula(), salida.toLocalDate()).orElse(null);
        if (abonado != null) {
            importeFinal = BigDecimal.ZERO.setScale(2);
        }

        Plaza plaza = plazaService.cambiarEstado(
                ticket.getPlaza().getIdPlaza(), EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE);
        ticket.setPlaza(plaza);
        ticket.setHoraSalida(salida);
        ticket.setMinutos(minutos);
        ticket.setDescuento(descuento);
        ticket.setImporteDes(importeSinDescuento.subtract(importeFinal));
        ticket.setImporte(importeFinal);
        ticket.setEstado(EstadoTicket.PAGADO);
        if (abonado != null) {
            ticket.setAbonado(abonado);
        }
        return ticketRepository.save(ticket);
    }

    private int calcularMinutos(LocalDateTime entrada, LocalDateTime salida) {
        if (salida.isBefore(entrada)) {
            throw new IllegalStateException("La hora de salida no puede ser anterior a la entrada");
        }
        Duration duracion = Duration.between(entrada, salida);
        long minutos = duracion.toMinutes();
        if (!duracion.equals(Duration.ofMinutes(minutos))) {
            minutos++;
        }
        return Math.toIntExact(minutos);
    }

    private int calcularDescuento(Ticket ticket) {
        long minutos = 0;
        for (Promocion promocion : ticket.getPromociones()) {
            if (Boolean.TRUE.equals(promocion.getActiva())) {
                if (promocion.getMinDescuento() == null || promocion.getMinDescuento() < 0) {
                    throw new ReglaNegocioException("Los minutos de descuento no pueden ser nulos ni negativos");
                }
                minutos += promocion.getMinDescuento();
            }
        }
        return (int) Math.min(minutos, 180);
    }

    private BigDecimal calcularImporte(Tarifa tarifa, int minutos, int descuento) {
        long minutosCobrados = Math.max(0L, (long) minutos - tarifa.getMinCortesia() - descuento);
        BigDecimal importe = tarifa.getPrecioPorMinuto().multiply(BigDecimal.valueOf(minutosCobrados));
        return importe.min(tarifa.getTopeMaximo()).setScale(2, RoundingMode.HALF_UP);
    }
}
