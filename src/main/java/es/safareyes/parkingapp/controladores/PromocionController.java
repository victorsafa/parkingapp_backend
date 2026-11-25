package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.conversores.PromocionMapper;
import es.safareyes.parkingapp.dtos.PromocionDTO;
import es.safareyes.parkingapp.servicios.PromocionService;
import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/promociones")
@AllArgsConstructor
public class PromocionController {

    private PromocionService promocionService;
    private PromocionMapper promocionMapper;

    @GetMapping
    public List<PromocionDTO> listarPromociones() {
        return promocionMapper.toDto(promocionService.listarActivas());
    }
}
