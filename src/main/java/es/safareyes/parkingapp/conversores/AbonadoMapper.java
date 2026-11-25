package es.safareyes.parkingapp.conversores;

import es.safareyes.parkingapp.dtos.AbonadoDTO;
import es.safareyes.parkingapp.dtos.CrearAbonadoDTO;
import es.safareyes.parkingapp.modelos.Abonado;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface AbonadoMapper {

    @Mapping(source = "usuario.idUsuario", target = "idUsuario")
    AbonadoDTO toDto(Abonado abonado);

    List<AbonadoDTO> toDto(List<Abonado> abonados);

    @Mapping(target = "idAbonado", ignore = true)
    @Mapping(target = "usuario", ignore = true)
    @Mapping(target = "tickets", ignore = true)
    Abonado toEntity(CrearAbonadoDTO dto);
}
