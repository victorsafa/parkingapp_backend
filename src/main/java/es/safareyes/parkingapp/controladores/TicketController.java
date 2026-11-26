package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.conversores.PromocionMapper;
import es.safareyes.parkingapp.dtos.AplicarPromocionDTO;
import es.safareyes.parkingapp.dtos.CrearEntradaDTO;
import es.safareyes.parkingapp.dtos.ImporteTicketDTO;
import es.safareyes.parkingapp.dtos.PagarTicketDTO;
import es.safareyes.parkingapp.dtos.PromocionDTO;
import es.safareyes.parkingapp.dtos.TicketDTO;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.servicios.PromocionService;
import es.safareyes.parkingapp.servicios.TicketService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/tickets")
@AllArgsConstructor
public class TicketController {

    private TicketService ticketService;
    private PromocionService promocionService;
    private PromocionMapper promocionMapper;

    @PostMapping("/entrada")
    @ResponseStatus(HttpStatus.CREATED)
    public TicketDTO crearEntrada(@Valid @RequestBody CrearEntradaDTO dto) {
        return ticketService.crearEntrada(dto);
    }

    @GetMapping("/{matricula}/importe")
    public ImporteTicketDTO consultarImporte(@PathVariable @NotBlank(message = "La matrícula es obligatoria") @Size(max = 7, message = "La matrícula admite hasta 7 caracteres") String matricula) {
        return ticketService.consultarImporteActual(matricula);
    }

    @PostMapping("/{id}/descuentos")
    public PromocionDTO aplicarPromocion(@PathVariable @Positive(message = "El identificador debe ser positivo") Long id,
                                        @Valid @RequestBody AplicarPromocionDTO dto) {
        return promocionMapper.toDto(promocionService.asociarATicket(dto.idPromocion(), id));
    }

    @PostMapping("/pagar")
    public TicketDTO pagarTicket(@Valid @RequestBody PagarTicketDTO dto) {
        return ticketService.pagarTicket(dto);
    }

    @GetMapping
    public Page<TicketDTO> listarTickets(
            @RequestParam(required = false) EstadoTicket estado,
            @RequestParam(required = false) String matricula,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta,
            @RequestParam(required = false) @Min(value = -3, message = "La planta debe ser -1, -2 o -3")
            @Max(value = -1, message = "La planta debe ser -1, -2 o -3") Integer planta,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "El tamaño mínimo es 1") @Max(value = 100, message = "El tamaño máximo es 100") int size) {
        PageRequest pagina = PageRequest.of(page, size, Sort.Direction.DESC, "horaEntrada", "idTicket");
        return ticketService.listarTicketsDto(estado, matricula, desde, hasta, planta, pagina);
    }

    @GetMapping("/{id}")
    public TicketDTO obtenerDetalle(@PathVariable @Positive(message = "El identificador debe ser positivo") Long id) {
        return ticketService.obtenerDetalleDto(id);
    }
}
