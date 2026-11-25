package es.safareyes.parkingapp.conversores;

import es.safareyes.parkingapp.dtos.CambiarEstadoPlazaDTO;
import es.safareyes.parkingapp.dtos.CrearPlazaDTO;
import es.safareyes.parkingapp.dtos.PlazaDTO;
import es.safareyes.parkingapp.modelos.Plaza;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

import java.util.List;

@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
public interface PlazaMapper {

    PlazaDTO toDto(Plaza plaza);

    List<PlazaDTO> toDto(List<Plaza> plazas);

    @Mapping(target = "idPlaza", ignore = true)
    Plaza toEntity(CrearPlazaDTO dto);

    @Mapping(target = "idPlaza", ignore = true)
    @Mapping(target = "numero", ignore = true)
    @Mapping(target = "planta", ignore = true)
    @Mapping(target = "tipo", ignore = true)
    void actualizar(@MappingTarget Plaza plaza, CambiarEstadoPlazaDTO dto);
}
