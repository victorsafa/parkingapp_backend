package es.safareyes.parkingapp.dtos;

import java.time.LocalDate;

public record AbonadoDTO(
        Long idAbonado,
        String nombre,
        String email,
        String matricula,
        LocalDate fechaIni,
        LocalDate fechaFin,
        Long idUsuario
) {
}
