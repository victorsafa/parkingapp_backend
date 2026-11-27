package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.conversores.TicketMapper;
import es.safareyes.parkingapp.seguridad.PermisosTickets;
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
import es.safareyes.parkingapp.validaciones.ValidadorMatricula;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TicketService {

    private static final int MINUTOS_POR_BLOQUE = 24 * 60;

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

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR', 'ABONADO')")
    public Page<TicketDTO> listarTicketsDto(EstadoTicket estado, String matricula, LocalDateTime desde,
                                            LocalDateTime hasta, Integer planta, Pageable pagina) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new IllegalArgumentException("El intervalo de fechas no es válido");
        }
        if (pagina.getOffset() > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("La página solicitada es demasiado alta para ese tamaño");
        }

        Specification<Ticket> filtros = Specification.unrestricted();
        if (PermisosTickets.esAbonado()) {
            Long idUsuario = PermisosTickets.idUsuario();
            filtros = filtros.and((ticket, consulta, cb) ->
                    cb.equal(ticket.get("abonado").get("usuario").get("idUsuario"), idUsuario));
        }
        if (estado != null) {
            filtros = filtros.and((ticket, consulta, cb) -> cb.equal(ticket.get("estado"), estado));
        }
        if (matricula != null) {
            String matriculaMinusculas = matricula.toLowerCase(Locale.ROOT);
            filtros = filtros.and((ticket, consulta, cb) -> cb.equal(cb.lower(ticket.get("matricula")), matriculaMinusculas));
        }
        if (desde != null) {
            filtros = filtros.and((ticket, consulta, cb) -> cb.greaterThanOrEqualTo(ticket.get("horaEntrada"), desde));
        }
        if (hasta != null) {
            filtros = filtros.and((ticket, consulta, cb) -> cb.lessThanOrEqualTo(ticket.get("horaEntrada"), hasta));
        }
        if (planta != null) {
            filtros = filtros.and((ticket, consulta, cb) -> cb.equal(ticket.get("plaza").get("planta"), planta));
        }
        return ticketRepository.findAll(filtros, pagina).map(ticketMapper::toDto);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR') or (hasRole('ABONADO') and @permisosTickets.esPropio(#idTicket))")
    public TicketDTO obtenerDetalleDto(Long idTicket) {
        return ticketMapper.toDto(obtenerDetalle(idTicket));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
    public TicketDTO crearEntrada(CrearEntradaDTO dto) {
        return ticketMapper.toDto(crearEntrada(dto.matricula(), dto.tipo()));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
    public ImporteTicketDTO consultarImporteActual(String matricula) {
        Ticket ticket = buscarActivoPorMatricula(ValidadorMatricula.normalizar(matricula))
                .orElseThrow(() -> new ElementoNoEncontrado("No hay un ticket activo para esa matrícula"));
        return ticketMapper.toImporteDto(ticket, consultarImporteActual(ticket.getIdTicket()));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
    public TicketDTO pagarTicket(PagarTicketDTO dto) {
        String matricula = ValidadorMatricula.normalizar(dto.matricula());
        Ticket ticket = ticketRepository.findByMatriculaAndEstadoParaActualizar(matricula, EstadoTicket.ACTIVO)
                .orElseThrow(() -> new ElementoNoEncontrado("No hay un ticket activo para esa matrícula"));
        return ticketMapper.toDto(pagar(ticket));
    }

    public Optional<Ticket> buscarActivoPorMatricula(String matricula) {
        return ticketRepository.findByMatriculaAndEstado(matricula, EstadoTicket.ACTIVO);
    }

    public boolean tieneTicketActivo(String matricula) {
        return ticketRepository.existsByMatriculaAndEstado(matricula, EstadoTicket.ACTIVO);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
    public Ticket crearEntrada(String matricula, TipoPlaza tipo) {
        String matriculaNormalizada = ValidadorMatricula.normalizar(matricula);
        if (tieneTicketActivo(matriculaNormalizada)) {
            throw new IllegalStateException("La matrícula ya tiene un ticket activo");
        }
        LocalDateTime entrada = LocalDateTime.now();
        Tarifa tarifa = tarifaService.obtenerTarifaVigente(entrada.toLocalDate());
        Abonado abonado = abonadoService.buscarVigentePorMatricula(matriculaNormalizada, entrada.toLocalDate()).orElse(null);
        Plaza plaza = plazaService.buscarPrimeraLibre(tipo)
                .orElseThrow(() -> new ReglaNegocioException("No hay plazas disponibles del tipo solicitado"));
        plaza = plazaService.cambiarEstado(plaza.getIdPlaza(), EstadoPlaza.LIBRE, EstadoPlaza.OCUPADA);

        Ticket ticket = Ticket.builder()
                .matricula(matriculaNormalizada)
                .horaEntrada(entrada)
                .estado(EstadoTicket.ACTIVO)
                .plaza(plaza)
                .tarifa(tarifa)
                .abonado(abonado)
                .descuento(0)
                .build();
        return ticketRepository.save(ticket);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR') or (hasRole('ABONADO') and @permisosTickets.esPropio(#idTicket))")
    public Ticket obtenerDetalle(Long idTicket) {
        return ticketRepository.findDetalleById(idTicket)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe el ticket"));
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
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
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
    public Ticket pagarTicket(Long idTicket) {
        Ticket ticket = ticketRepository.findByIdParaActualizar(idTicket)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe el ticket"));
        return pagar(ticket);
    }

    private Ticket pagar(Ticket ticketBloqueado) {
        if (ticketBloqueado.getEstado() != EstadoTicket.ACTIVO) {
            throw new IllegalStateException("El ticket ya está pagado");
        }
        LocalDateTime salida = LocalDateTime.now();
        int minutos = calcularMinutos(ticketBloqueado.getHoraEntrada(), salida);
        Plaza plaza = plazaService.cambiarEstado(
                ticketBloqueado.getPlaza().getIdPlaza(), EstadoPlaza.OCUPADA, EstadoPlaza.LIBRE);

        Ticket ticket = obtenerDetalle(ticketBloqueado.getIdTicket());
        int descuento = calcularDescuento(ticket);
        BigDecimal importeSinDescuento = calcularImporte(ticket.getTarifa(), minutos, 0);
        BigDecimal importeFinal = calcularImporte(ticket.getTarifa(), minutos, descuento);
        Abonado abonado = abonadoService.buscarVigentePorMatricula(
                ticket.getMatricula(), salida.toLocalDate()).orElse(null);
        if (abonado != null) {
            importeFinal = BigDecimal.ZERO.setScale(2);
        }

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
        if (minutos <= tarifa.getMinCortesia()) {
            return BigDecimal.ZERO.setScale(2);
        }
        int minutosCobrados = Math.max(0, minutos - descuento);
        int bloquesCompletos = minutosCobrados / MINUTOS_POR_BLOQUE;
        int minutosUltimoBloque = minutosCobrados % MINUTOS_POR_BLOQUE;
        BigDecimal precioPorMinuto = tarifa.getPrecioPorMinuto();
        BigDecimal tope = tarifa.getTopeMaximo();
        BigDecimal importeBloquesCompletos = precioPorMinuto.multiply(BigDecimal.valueOf(MINUTOS_POR_BLOQUE))
                .min(tope).multiply(BigDecimal.valueOf(bloquesCompletos));
        BigDecimal importeUltimoBloque = precioPorMinuto.multiply(BigDecimal.valueOf(minutosUltimoBloque)).min(tope);
        return importeBloquesCompletos.add(importeUltimoBloque).setScale(2, RoundingMode.HALF_UP);
    }
}
