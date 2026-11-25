package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.conversores.TarifaMapper;
import es.safareyes.parkingapp.dtos.CrearTarifaDTO;
import es.safareyes.parkingapp.dtos.TarifaDTO;
import es.safareyes.parkingapp.servicios.TarifaService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/tarifas")
@AllArgsConstructor
public class TarifaController {

    private TarifaService tarifaService;
    private TarifaMapper tarifaMapper;

    @GetMapping("/vigente")
    public TarifaDTO consultarVigente(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return tarifaMapper.toDto(tarifaService.obtenerTarifaVigente(fecha == null ? LocalDate.now() : fecha));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TarifaDTO crearTarifa(@Valid @RequestBody CrearTarifaDTO dto) {
        return tarifaMapper.toDto(tarifaService.crearTarifa(tarifaMapper.toEntity(dto)));
    }
}
