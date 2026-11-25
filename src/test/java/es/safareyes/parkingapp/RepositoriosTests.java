package es.safareyes.parkingapp;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.EstadoTicket;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.Ticket;
import es.safareyes.parkingapp.dtos.OcupacionActualView;
import es.safareyes.parkingapp.dtos.RecaudacionDiariaView;
import es.safareyes.parkingapp.repositorios.IPlazaRepository;
import es.safareyes.parkingapp.repositorios.IPromocionRepository;
import es.safareyes.parkingapp.repositorios.ITarifaRepository;
import es.safareyes.parkingapp.repositorios.ITicketRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;

@SpringBootTest
public class RepositoriosTests {

    @Autowired
    private IPlazaRepository plazaRepository;

    @Autowired
    private ITarifaRepository tarifaRepository;

    @Autowired
    private ITicketRepository ticketRepository;

    @Autowired
    private IPromocionRepository promocionRepository;


    @Test
    void get1ListadoPlazas() {

        Plaza plazaEjemplo = plazaRepository.findAll().stream()
                .findFirst()
                .orElse(null);

        if (plazaEjemplo == null) {
            System.out.println("No hay plazas en la base de datos");
            return;
        }

        Page<Plaza> plazas = plazaRepository.findByPlantaAndTipoAndEstado(
                plazaEjemplo.getPlanta(),
                plazaEjemplo.getTipo(),
                plazaEjemplo.getEstado(),
                PageRequest.of(0, 10)
        );

        System.out.println("GET 1 - LISTADO DE PLAZAS");

        plazas.forEach(plaza ->
                System.out.println(
                        "ID: " + plaza.getIdPlaza()
                                + " | Planta: " + plaza.getPlanta()
                                + " | Número: " + plaza.getNumero()
                                + " | Tipo: " + plaza.getTipo()
                                + " | Estado: " + plaza.getEstado()
                )
        );
    }


    @Test
    void get2DisponibilidadPlazas() {

        Plaza plazaLibre = plazaRepository.findAll().stream()
                .filter(plaza -> plaza.getEstado() == EstadoPlaza.LIBRE)
                .findFirst()
                .orElse(null);

        if (plazaLibre == null) {
            System.out.println("No hay plazas libres");
            return;
        }

        var plazas = plazaRepository.findByPlantaAndTipoAndEstado(
                plazaLibre.getPlanta(),
                plazaLibre.getTipo(),
                EstadoPlaza.LIBRE
        );

        System.out.println("GET 2 - DISPONIBILIDAD DE PLAZAS");

        plazas.forEach(plaza ->
                System.out.println(
                        "Planta: " + plaza.getPlanta()
                                + " | Número: " + plaza.getNumero()
                                + " | Tipo: " + plaza.getTipo()
                                + " | Estado: " + plaza.getEstado()
                )
        );
    }


    @Test
    void get3TarifaVigente() {

        System.out.println("GET 3 - TARIFA VIGENTE");

        tarifaRepository
                .findFirstByFechaAplicaLessThanEqualOrderByFechaAplicaDesc(LocalDate.now())
                .ifPresentOrElse(
                        tarifa -> System.out.println(
                                "Precio: " + tarifa.getPrecioPorMinuto()
                                        + " €/min"
                                        + " | Cortesía: " + tarifa.getMinCortesia()
                                        + " min"
                                        + " | Tope máximo: " + tarifa.getTopeMaximo()
                                        + " €"
                                        + " | Fecha: " + tarifa.getFechaAplica()
                        ),
                        () -> System.out.println("No hay tarifa vigente")
                );
    }


    @Test
    void get4ImporteTicketActivo() {

        Ticket ticketActivo = ticketRepository.findAll().stream()
                .filter(ticket -> ticket.getEstado() == EstadoTicket.ACTIVO)
                .findFirst()
                .orElse(null);

        if (ticketActivo == null) {
            System.out.println("No hay tickets activos");
            return;
        }

        System.out.println("GET 4 - IMPORTE DEL TICKET ACTIVO");

        ticketRepository
                .findByMatriculaAndEstado(
                        ticketActivo.getMatricula(),
                        EstadoTicket.ACTIVO
                )
                .ifPresentOrElse(
                        ticket -> System.out.println(
                                "Matrícula: " + ticket.getMatricula()
                                        + " | Entrada: " + ticket.getHoraEntrada()
                                        + " | Estado: " + ticket.getEstado()
                                        + " | Importe guardado: " + ticket.getImporte()
                        ),
                        () -> System.out.println("No hay ticket activo para esa matrícula")
                );
    }


    @Test
    void get5ListadoTickets() {

        Page<Ticket> tickets =
                ticketRepository.findAllByOrderByHoraEntradaDesc(
                        PageRequest.of(0, 10)
                );

        System.out.println("GET 5 - LISTADO DE TICKETS");

        tickets.forEach(ticket ->
                System.out.println(
                        "ID: " + ticket.getIdTicket()
                                + " | Matrícula: " + ticket.getMatricula()
                                + " | Entrada: " + ticket.getHoraEntrada()
                                + " | Salida: " + ticket.getHoraSalida()
                                + " | Estado: " + ticket.getEstado()
                )
        );
    }


    @Test
    void get6DetalleTicket() {

        Ticket ticketEjemplo = ticketRepository.findAll().stream()
                .findFirst()
                .orElse(null);

        if (ticketEjemplo == null) {
            System.out.println("No hay tickets");
            return;
        }

        System.out.println("GET 6 - DETALLE DE TICKET");

        ticketRepository
                .findByIdTicket(ticketEjemplo.getIdTicket())
                .ifPresentOrElse(
                        ticket -> System.out.println(
                                "ID: " + ticket.getIdTicket()
                                        + " | Matrícula: " + ticket.getMatricula()
                                        + " | Entrada: " + ticket.getHoraEntrada()
                                        + " | Salida: " + ticket.getHoraSalida()
                                        + " | Minutos: " + ticket.getMinutos()
                                        + " | Importe: " + ticket.getImporte()
                                        + " | Descuento: " + ticket.getDescuento()
                                        + " | Importe descuento: " + ticket.getImporteDes()
                                        + " | Estado: " + ticket.getEstado()
                        ),
                        () -> System.out.println("Ticket no encontrado")
                );
    }


    @Test
    void get7Promociones() {

        var promociones = promocionRepository.findByActivaTrue();

        System.out.println("GET 7 - PROMOCIONES ACTIVAS");

        promociones.forEach(promocion ->
                System.out.println(
                        "ID: " + promocion.getIdPromocion()
                                + " | Nombre: " + promocion.getNombre()
                                + " | Tipo: " + promocion.getTipo()
                                + " | Minutos descuento: " + promocion.getMinDescuento()
                                + " | Activa: " + promocion.getActiva()
                )
        );
    }


    @Test
    void get8Recaudacion() {

        LocalDateTime desde =
                LocalDateTime.now().minusYears(5);

        LocalDateTime hasta =
                LocalDateTime.now().plusDays(1);

        var recaudacion =
                ticketRepository.obtenerRecaudacionDiaria(desde, hasta);

        System.out.println("GET 8 - RECAUDACIÓN DIARIA");

        for (RecaudacionDiariaView dato : recaudacion) {
            System.out.println(
                    "Fecha: " + dato.getFecha()
                            + " | Total recaudado: " + dato.getTotal() + " €"
            );
        }
    }


    @Test
    void get9Ocupacion() {

        var ocupacion =
                ticketRepository.obtenerOcupacionActual();

        System.out.println("GET 9 - OCUPACIÓN ACTUAL");

        for (OcupacionActualView dato : ocupacion) {
            System.out.println(
                    "Planta: " + dato.getPlanta()
                            + " | Plazas ocupadas: " + dato.getOcupadas()
                            + " | Estancia media: " + dato.getEstanciaMedia() + " minutos"
            );
        }
    }
}