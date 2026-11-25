package es.safareyes.parkingapp.conversores;

import es.safareyes.parkingapp.dtos.PromocionDTO;
import es.safareyes.parkingapp.modelos.Promocion;
import org.mapstruct.Mapper;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PromocionMapper {

    PromocionDTO toDto(Promocion promocion);

    List<PromocionDTO> toDto(List<Promocion> promociones);
}
