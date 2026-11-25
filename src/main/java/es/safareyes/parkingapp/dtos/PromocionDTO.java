package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.TipoPromocion;

public record PromocionDTO(
        Long idPromocion,
        String nombre,
        TipoPromocion tipo,
        Integer minDescuento,
        Boolean activa
) {
}
