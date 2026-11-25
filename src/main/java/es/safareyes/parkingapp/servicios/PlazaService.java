package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.excepciones.ElementoNoEncontrado;
import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.Plaza;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.repositorios.IPlazaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlazaService {

    private final IPlazaRepository plazaRepository;

    public Page<Plaza> listarPlazas(Integer planta, TipoPlaza tipo, EstadoPlaza estado, Pageable pageable) {
        if (planta != null && tipo != null && estado != null) {
            return plazaRepository.findByPlantaAndTipoAndEstado(planta, tipo, estado, pageable);
        }
        Plaza filtro = Plaza.builder().planta(planta).tipo(tipo).estado(estado).build();
        return plazaRepository.findAll(Example.of(filtro), pageable);
    }

    public List<Plaza> consultarDisponibles(Integer planta, TipoPlaza tipo) {
        Plaza filtro = Plaza.builder().planta(planta).tipo(tipo).estado(EstadoPlaza.LIBRE).build();
        Sort orden = Sort.by(Sort.Order.desc("planta"), Sort.Order.asc("numero"));
        return plazaRepository.findAll(Example.of(filtro), orden);
    }

    public Optional<Plaza> buscarPrimeraLibre(TipoPlaza tipo) {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de plaza es obligatorio");
        }
        return plazaRepository.findFirstByTipoAndEstadoOrderByPlantaDescNumeroAsc(tipo, EstadoPlaza.LIBRE);
    }

    @Transactional
    public Plaza cambiarEstado(Long idPlaza, EstadoPlaza nuevoEstado) {
        Plaza plaza = plazaRepository.findById(idPlaza)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe la plaza"));
        return cambiarEstado(idPlaza, plaza.getEstado(), nuevoEstado);
    }

    @Transactional
    public Plaza cambiarEstado(Long idPlaza, EstadoPlaza estadoActual, EstadoPlaza nuevoEstado) {
        if (estadoActual == null || nuevoEstado == null) {
            throw new IllegalArgumentException("Los estados de la plaza son obligatorios");
        }
        if (estadoActual == EstadoPlaza.OCUPADA && nuevoEstado == EstadoPlaza.BLOQUEADA) {
            throw new IllegalStateException("Una plaza ocupada no puede bloquearse");
        }
        if (plazaRepository.cambiarEstadoSiCoincide(idPlaza, estadoActual, nuevoEstado) == 0) {
            throw new IllegalStateException("La plaza no existe o su estado ha cambiado");
        }
        return plazaRepository.findById(idPlaza)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe la plaza"));
    }
}
