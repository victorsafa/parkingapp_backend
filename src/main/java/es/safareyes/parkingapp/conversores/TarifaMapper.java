package es.safareyes.parkingapp.conversores;

import es.safareyes.parkingapp.dtos.CrearTarifaDTO;
import es.safareyes.parkingapp.dtos.TarifaDTO;
import es.safareyes.parkingapp.modelos.Tarifa;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface TarifaMapper {

    TarifaDTO toDto(Tarifa tarifa);

    List<TarifaDTO> toDto(List<Tarifa> tarifas);

    @Mapping(target = "idTarifa", ignore = true)
    @Mapping(target = "tickets", ignore = true)
    Tarifa toEntity(CrearTarifaDTO dto);
}
