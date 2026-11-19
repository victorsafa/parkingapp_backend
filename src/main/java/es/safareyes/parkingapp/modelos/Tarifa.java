package es.safareyes.parkingapp.modelos;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tarifas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Tarifa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tarifa")
    private Long idTarifa;

    @Column(
            name = "precio_por_minuto",
            nullable = false,
            precision = 10,
            scale = 4
    )
    private BigDecimal precioPorMinuto;

    @Column(name = "min_cortesia", nullable = false)
    private Integer minCortesia;

    @Column(
            name = "tope_maximo",
            nullable = false,
            precision = 10,
            scale = 2
    )
    private BigDecimal topeMaximo;

    @Column(name = "fecha_aplica", nullable = false)
    private LocalDate fechaAplica;


    @OneToMany(
            mappedBy = "tarifa",
            fetch = FetchType.LAZY
    )
    @Builder.Default
    @ToString.Exclude
    private List<Ticket> tickets = new ArrayList<>();
}
