package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.conversores.PlazaMapper;
import es.safareyes.parkingapp.dtos.CambiarEstadoPlazaDTO;
import es.safareyes.parkingapp.dtos.CrearPlazaDTO;
import es.safareyes.parkingapp.dtos.PlazaDTO;
import es.safareyes.parkingapp.modelos.EstadoPlaza;
import es.safareyes.parkingapp.modelos.TipoPlaza;
import es.safareyes.parkingapp.servicios.PlazaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/plazas")
@AllArgsConstructor
public class PlazaController {

    private PlazaService plazaService;
    private PlazaMapper plazaMapper;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlazaDTO crearPlaza(@Valid @RequestBody CrearPlazaDTO dto) {
        return plazaMapper.toDto(plazaService.crearPlaza(plazaMapper.toEntity(dto)));
    }

    @GetMapping
    public Page<PlazaDTO> listarPlazas(
            @RequestParam(required = false) Integer planta,
            @RequestParam(required = false) TipoPlaza tipo,
            @RequestParam(required = false) EstadoPlaza estado,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "El tamaño mínimo es 1") @Max(value = 100, message = "El tamaño máximo es 100") int size) {
        return plazaService.listarPlazas(planta, tipo, estado, PageRequest.of(page, size))
                .map(plazaMapper::toDto);
    }

    @GetMapping("/disponibilidad")
    public List<PlazaDTO> consultarDisponibilidad(
            @RequestParam(required = false) Integer planta,
            @RequestParam(required = false) TipoPlaza tipo) {
        return plazaMapper.toDto(plazaService.consultarDisponibles(planta, tipo));
    }

    @PatchMapping("/{id}/estado")
    public PlazaDTO cambiarEstado(@PathVariable @Positive(message = "El identificador debe ser positivo") Long id,
                                  @Valid @RequestBody CambiarEstadoPlazaDTO dto) {
        return plazaMapper.toDto(plazaService.cambiarEstado(id, dto.estado()));
    }
}
