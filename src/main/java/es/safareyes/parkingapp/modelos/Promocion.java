package es.safareyes.parkingapp.modelos;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "promociones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Promocion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_promocion")
    private Long idPromocion;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo", nullable = false, length = 20)
    private TipoPromocion tipo;

    @Column(name = "min_descuento", nullable = false)
    private Integer minDescuento;

    @Column(name = "activa", nullable = false)
    private Boolean activa;


    // ================================
    // TICKET
    // Muchas promociones pueden
    // pertenecer a un ticket
    // ================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_ticket")
    @ToString.Exclude
    private Ticket ticket;
}