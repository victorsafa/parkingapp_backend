package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.modelos.Abonado;
import es.safareyes.parkingapp.repositorios.IAbonadoRepository;
import es.safareyes.parkingapp.repositorios.IUsuarioRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AbonadoServiceTests {

    private final IAbonadoRepository repository = mock(IAbonadoRepository.class);
    private final AbonadoService service = new AbonadoService(repository, mock(IUsuarioRepository.class));

    @Test
    void vigenciaIncluyeAmbosExtremosYExcluyeFechasFueraDelIntervalo() {
        LocalDate inicio = LocalDate.of(2026, 11, 1);
        LocalDate fin = LocalDate.of(2026, 11, 30);
        Abonado abonado = Abonado.builder().fechaIni(inicio).fechaFin(fin).build();

        assertTrue(service.estaVigente(abonado, inicio));
        assertTrue(service.estaVigente(abonado, fin));
        assertFalse(service.estaVigente(abonado, inicio.minusDays(1)));
        assertFalse(service.estaVigente(abonado, fin.plusDays(1)));
    }

    @Test
    void noCreaAbonoConFechasInvertidas() {
        Abonado abonado = Abonado.builder()
                .nombre("Prueba")
                .email("prueba@example.com")
                .matricula("1234BCD")
                .fechaIni(LocalDate.of(2026, 11, 30))
                .fechaFin(LocalDate.of(2026, 11, 1))
                .build();

        assertThrows(IllegalArgumentException.class, () -> service.crearAbonado(abonado));

        verify(repository, never()).save(any());
    }
}
