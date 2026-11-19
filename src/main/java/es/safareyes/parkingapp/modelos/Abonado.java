package es.safareyes.parkingapp.modelos;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "abonados")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Abonado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_abonado")
    private Long idAbonado;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "email", nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "matricula", nullable = false, unique = true, length = 7)
    private String matricula;

    @Column(name = "fecha_ini", nullable = false)
    private LocalDate fechaIni;

    @Column(name = "fecha_fin", nullable = false)
    private LocalDate fechaFin;




    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_usuario", unique = true)
    @ToString.Exclude
    private Usuario usuario;



    @OneToMany(
            mappedBy = "abonado",
            fetch = FetchType.LAZY
    )
    @Builder.Default
    @ToString.Exclude
    private List<Ticket> tickets = new ArrayList<>();
}
