package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.conversores.AbonadoMapper;
import es.safareyes.parkingapp.dtos.AbonadoDTO;
import es.safareyes.parkingapp.dtos.CrearAbonadoDTO;
import es.safareyes.parkingapp.excepciones.ReglaNegocioException;
import es.safareyes.parkingapp.servicios.AbonadoService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/abonados")
@AllArgsConstructor
public class AbonadoController {

    private AbonadoService abonadoService;
    private AbonadoMapper abonadoMapper;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AbonadoDTO crearAbonado(@Valid @RequestBody CrearAbonadoDTO dto) {
        if (dto.idUsuario() != null) {
            throw new ReglaNegocioException("La asociación del abonado con un usuario todavía no está disponible");
        }
        return abonadoMapper.toDto(abonadoService.crearAbonado(abonadoMapper.toEntity(dto)));
    }
}
