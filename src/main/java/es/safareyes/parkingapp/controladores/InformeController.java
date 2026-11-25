package es.safareyes.parkingapp.controladores;

import es.safareyes.parkingapp.dtos.OcupacionActualView;
import es.safareyes.parkingapp.dtos.RecaudacionDiariaView;
import es.safareyes.parkingapp.servicios.InformeService;
import lombok.AllArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/informes")
@AllArgsConstructor
public class InformeController {

    private InformeService informeService;

    @GetMapping("/recaudacion")
    public List<RecaudacionDiariaView> obtenerRecaudacion(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime desde,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime hasta) {
        return informeService.obtenerRecaudacionDiaria(desde, hasta);
    }

    @GetMapping("/ocupacion")
    public List<OcupacionActualView> obtenerOcupacion() {
        return informeService.obtenerOcupacionActual();
    }
}
