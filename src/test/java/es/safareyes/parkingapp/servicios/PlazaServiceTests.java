package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.repositorios.IPlazaRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.PageRequest;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PlazaServiceTests {

    private final IPlazaRepository repository = mock(IPlazaRepository.class);
    private final PlazaService service = new PlazaService(repository);

    @Test
    void noPermiteBloquearPlazaOcupada() {
        when(repository.findById(1L)).thenReturn(Optional.of(
                Plaza.builder().idPlaza(1L).estado(EstadoPlaza.OCUPADA).build()));

        assertThrows(IllegalStateException.class, () -> service.cambiarEstado(1L, EstadoPlaza.BLOQUEADA));

        verify(repository, never()).cambiarEstadoSiCoincide(anyLong(), any(), any());
    }

    @Test
    void detectaCambioDeEstadoDuranteAsignacion() {
        when(repository.cambiarEstadoSiCoincide(1L, EstadoPlaza.LIBRE, EstadoPlaza.OCUPADA)).thenReturn(0);

        assertThrows(IllegalStateException.class,
                () -> service.cambiarEstado(1L, EstadoPlaza.LIBRE, EstadoPlaza.OCUPADA));
    }

    @Test
    void filtroParcialOmiteCamposNoIndicados() {
        PageRequest pagina = PageRequest.of(0, 10);

        service.listarPlazas(null, TipoPlaza.ELECTRICA, null, pagina);

        ArgumentCaptor<Example<Plaza>> filtro = ArgumentCaptor.captor();
        verify(repository).findAll(filtro.capture(), eq(pagina));
        assertEquals(TipoPlaza.ELECTRICA, filtro.getValue().getProbe().getTipo());
        assertNull(filtro.getValue().getProbe().getPlanta());
        assertNull(filtro.getValue().getProbe().getEstado());
        assertEquals(Example.of(new Plaza()).getMatcher().getNullHandler(),
                filtro.getValue().getMatcher().getNullHandler());
    }
}
