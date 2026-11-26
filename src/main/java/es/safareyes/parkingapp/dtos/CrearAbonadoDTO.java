package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.validaciones.DeserializadorIdUsuario;
import es.safareyes.parkingapp.validaciones.MatriculaValida;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.time.LocalDate;

public record CrearAbonadoDTO(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100, message = "El nombre admite hasta 100 caracteres")
        String nombre,

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "El email no es válido")
        @Size(max = 150, message = "El email admite hasta 150 caracteres")
        String email,

        @NotNull(message = "La matrícula es obligatoria")
        @MatriculaValida
        String matricula,

        @NotNull(message = "La fecha de inicio es obligatoria")
        LocalDate fechaIni,

        @NotNull(message = "La fecha de fin es obligatoria")
        LocalDate fechaFin,

        @Positive(message = "El identificador del usuario debe ser positivo")
        @JsonDeserialize(using = DeserializadorIdUsuario.class)
        Long idUsuario
) {
}
