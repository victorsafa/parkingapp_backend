package es.safareyes.parkingapp.dtos;

import es.safareyes.parkingapp.modelos.Rol;

public record UsuarioRegistradoDTO(Long idUsuario, String nombre, String email, Rol rol) {
}
