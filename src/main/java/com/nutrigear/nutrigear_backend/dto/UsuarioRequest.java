package com.nutrigear.nutrigear_backend.dto;

import com.nutrigear.nutrigear_backend.model.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * DTO de entrada para que un ADMIN cree o edite usuarios.
 * A diferencia del registro público, aquí SÍ se puede elegir el rol.
 * La contraseña es opcional al editar: si no se envía, se conserva la actual.
 */
public record UsuarioRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 80, message = "El nombre no puede superar 80 caracteres")
        String nombre,

        @NotBlank(message = "Los apellidos son obligatorios")
        @Size(max = 80, message = "Los apellidos no pueden superar 80 caracteres")
        String apellidos,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 120, message = "El correo no puede superar 120 caracteres")
        String email,

        // Sin @NotBlank: puede venir null al editar. Si viene, debe medir entre 4 y 72.
        @Size(min = 4, max = 72, message = "La contraseña debe tener entre 4 y 72 caracteres")
        String password,

        @Size(max = 200, message = "La dirección no puede superar 200 caracteres")
        String direccion,

        @NotNull(message = "El rol es obligatorio")
        Rol rol
) {
}
