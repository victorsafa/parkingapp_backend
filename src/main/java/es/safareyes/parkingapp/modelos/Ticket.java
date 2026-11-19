package es.safareyes.parkingapp.modelos;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "tickets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ticket")
    private Long idTicket;

    @Column(name = "matricula", nullable = false, length = 7)
    private String matricula;

    @Column(name = "hora_entrada", nullable = false)
    private LocalDateTime horaEntrada;

    @Column(name = "hora_salida")
    private LocalDateTime horaSalida;

    @Column(name = "minutos")
    private Integer minutos;

    @Column(name = "importe", precision = 10, scale = 2)
    private BigDecimal importe;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    private EstadoTicket estado;

    @Column(name = "descuento")
    private Integer descuento;

    @Column(name = "importe_des", precision = 10, scale = 2)
    private BigDecimal importeDes;


    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_plaza", nullable = false)
    @ToString.Exclude
    private Plaza plaza;



    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_tarifa", nullable = false)
    @ToString.Exclude
    private Tarifa tarifa;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_abonado")
    @ToString.Exclude
    private Abonado abonado;


    @OneToMany(
            mappedBy = "ticket",
            fetch = FetchType.LAZY,
            cascade = CascadeType.ALL
    )
    @Builder.Default
    @ToString.Exclude
    private List<Promocion> promociones = new ArrayList<>();
}