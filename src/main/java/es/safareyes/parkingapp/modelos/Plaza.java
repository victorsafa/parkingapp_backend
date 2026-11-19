package es.safareyes.parkingapp.modelos;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "plazas", schema = "parkingapp")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Plaza {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_plaza")
    private Long idPlaza;

    @Column(nullable = false)
    private Integer numero;

    @Column(nullable = false)
    private Integer planta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoPlaza tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPlaza estado;
}