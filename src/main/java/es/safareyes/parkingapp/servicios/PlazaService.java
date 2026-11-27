package es.safareyes.parkingapp.servicios;

import es.safareyes.parkingapp.excepciones.ElementoNoEncontrado;
import es.safareyes.parkingapp.excepciones.ElementoDuplicado;
import es.safareyes.parkingapp.excepciones.ReglaNegocioException;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlazaService {

    private final IPlazaRepository plazaRepository;

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public Plaza crearPlaza(Plaza plaza) {
        if (plaza == null || plaza.getIdPlaza() != null) {
            throw new ReglaNegocioException("Debe indicarse una plaza nueva sin identificador");
        }
        if (plaza.getNumero() == null || plaza.getNumero() <= 0) {
            throw new ReglaNegocioException("El número de plaza debe ser positivo");
        }
        if (plaza.getPlanta() == null || plaza.getPlanta() < -3 || plaza.getPlanta() > -1) {
            throw new ReglaNegocioException("La planta debe ser -1, -2 o -3");
        }
        if (plaza.getEstado() != null && plaza.getEstado() != EstadoPlaza.LIBRE) {
            throw new ReglaNegocioException("Una plaza nueva debe empezar en estado LIBRE");
        }
        if (plazaRepository.existsByNumeroAndPlanta(plaza.getNumero(), plaza.getPlanta())) {
            throw new ElementoDuplicado("Ya existe una plaza con ese número en la misma planta");
        }
        if (plaza.getTipo() == null) {
            plaza.setTipo(TipoPlaza.NORMAL);
        }
        plaza.setEstado(EstadoPlaza.LIBRE);
        return plazaRepository.save(plaza);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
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
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
    public Plaza cambiarEstado(Long idPlaza, EstadoPlaza nuevoEstado) {
        Plaza plaza = plazaRepository.findById(idPlaza)
                .orElseThrow(() -> new ElementoNoEncontrado("No existe la plaza"));
        return cambiarEstado(idPlaza, plaza.getEstado(), nuevoEstado);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'OPERADOR')")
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
