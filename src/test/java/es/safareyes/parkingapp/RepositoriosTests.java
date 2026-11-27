package es.safareyes.parkingapp;

import es.safareyes.parkingapp.modelos.*;
import es.safareyes.parkingapp.repositorios.*;
import es.safareyes.parkingapp.soporte.PruebaIntegracion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

@PruebaIntegracion
@Transactional
class RepositoriosTests {
    @Autowired IPlazaRepository plazas;
    @Autowired ITarifaRepository tarifas;
    @Autowired ITicketRepository tickets;
    @Autowired IPromocionRepository promociones;
    Plaza libre, ocupada;
    Tarifa tarifa;
    Ticket activo, pagado;
    Promocion promocion;
    final LocalDate dia = LocalDate.of(2020, 1, 2);

    @BeforeEach
    void datos() {
        libre = plazas.saveAndFlush(Plaza.builder().numero(1).planta(-1)
                .tipo(TipoPlaza.NORMAL).estado(EstadoPlaza.LIBRE).build());
        ocupada = plazas.saveAndFlush(Plaza.builder().numero(2).planta(-1)
                .tipo(TipoPlaza.NORMAL).estado(EstadoPlaza.OCUPADA).build());
        tarifa = tarifas.saveAndFlush(Tarifa.builder().fechaAplica(dia).minCortesia(5)
                .precioPorMinuto(new BigDecimal("0.10")).topeMaximo(new BigDecimal("20.00")).build());
        activo = tickets.saveAndFlush(Ticket.builder().matricula("1234BCD").plaza(ocupada).tarifa(tarifa)
                .horaEntrada(LocalDateTime.now().minusMinutes(30)).estado(EstadoTicket.ACTIVO).build());
        pagado = tickets.saveAndFlush(Ticket.builder().matricula("5678FGH").plaza(libre).tarifa(tarifa)
                .horaEntrada(dia.atTime(10, 0)).horaSalida(dia.atTime(11, 0))
                .importe(new BigDecimal("6.00")).estado(EstadoTicket.PAGADO).build());
        promocion = promociones.saveAndFlush(Promocion.builder().nombre("Prueba").tipo(TipoPromocion.MANUAL)
                .minDescuento(10).activa(true).build());
        promociones.saveAndFlush(Promocion.builder().nombre("Inactiva").tipo(TipoPromocion.MANUAL)
                .minDescuento(5).activa(false).build());
    }

    @Test void get1ListadoPlazas() {
        var pagina = plazas.findByPlantaAndTipoAndEstado(-1, TipoPlaza.NORMAL, EstadoPlaza.LIBRE, PageRequest.of(0, 10));
        assertEquals(1, pagina.getTotalElements());
        assertEquals(libre.getIdPlaza(), pagina.getContent().getFirst().getIdPlaza());
    }
    @Test void get2DisponibilidadPlazas() {
        var resultado = plazas.findByPlantaAndTipoAndEstado(-1, TipoPlaza.NORMAL, EstadoPlaza.LIBRE);
        assertEquals(1, resultado.size());
        assertEquals(libre.getIdPlaza(), resultado.getFirst().getIdPlaza());
    }
    @Test void get3TarifaVigente() {
        assertEquals(tarifa.getIdTarifa(), tarifas.findFirstByFechaAplicaLessThanEqualOrderByFechaAplicaDesc(dia)
                .orElseThrow().getIdTarifa());
        assertTrue(tarifas.findFirstByFechaAplicaLessThanEqualOrderByFechaAplicaDesc(dia.minusDays(1)).isEmpty());
    }
    @Test void get4ImporteTicketActivo() {
        assertEquals(activo.getIdTicket(), tickets.findByMatriculaAndEstado(activo.getMatricula(), EstadoTicket.ACTIVO)
                .orElseThrow().getIdTicket());
        assertTrue(tickets.findByMatriculaAndEstado(pagado.getMatricula(), EstadoTicket.ACTIVO).isEmpty());
    }
    @Test void get5ListadoTickets() {
        var pagina = tickets.findAllByOrderByHoraEntradaDesc(PageRequest.of(0, 1));
        assertEquals(2, pagina.getTotalElements());
        assertEquals(activo.getIdTicket(), pagina.getContent().getFirst().getIdTicket());
    }
    @Test void get6DetalleTicket() {
        var detalle = tickets.findByIdTicket(pagado.getIdTicket()).orElseThrow();
        assertEquals(pagado.getMatricula(), detalle.getMatricula());
        assertEquals(libre.getIdPlaza(), detalle.getPlaza().getIdPlaza());
        assertEquals(tarifa.getIdTarifa(), detalle.getTarifa().getIdTarifa());
    }
    @Test void get7Promociones() {
        var resultado = promociones.findByActivaTrue();
        assertEquals(1, resultado.size());
        assertEquals(promocion.getIdPromocion(), resultado.getFirst().getIdPromocion());
    }
    @Test void get8Recaudacion() {
        var resultado = tickets.obtenerRecaudacionDiaria(dia.atStartOfDay(), dia.plusDays(1).atStartOfDay());
        assertEquals(1, resultado.size());
        assertEquals(dia, resultado.getFirst().getFecha());
        assertEquals(0, new BigDecimal("6.00").compareTo(resultado.getFirst().getTotal()));
    }
    @Test void get9Ocupacion() {
        var resultado = tickets.obtenerOcupacionActual();
        assertEquals(1, resultado.size());
        assertEquals(-1, resultado.getFirst().getPlanta());
        assertEquals(1L, resultado.getFirst().getOcupadas());
        assertTrue(resultado.getFirst().getEstanciaMedia() > 0);
    }
}
