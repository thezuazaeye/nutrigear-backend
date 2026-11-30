package com.nutrigear.nutrigear_backend.service;

import com.nutrigear.nutrigear_backend.dto.UsuarioRequest;
import com.nutrigear.nutrigear_backend.dto.UsuarioResponse;
import com.nutrigear.nutrigear_backend.exception.ApiException;
import com.nutrigear.nutrigear_backend.model.Rol;
import com.nutrigear.nutrigear_backend.model.Usuario;
import com.nutrigear.nutrigear_backend.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Lógica de negocio de la administración de usuarios (solo la usa el ADMIN).
 * Reglas: el correo no se repite, la clave siempre se guarda con hash BCrypt
 * y un administrador no puede eliminarse ni quitarse su propio rol.
 */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder codificador;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.codificador = codificador;
    }

    // READ (lista): convierte cada Usuario a UsuarioResponse para no exponer el hash
    public List<UsuarioResponse> listar() {
        return usuarios.findAll().stream().map(UsuarioResponse::desde).toList();
    }

    // READ (uno)
    public UsuarioResponse obtener(Long id) {
        return UsuarioResponse.desde(buscar(id));
    }

    // CREATE
    public UsuarioResponse crear(UsuarioRequest datos) {
        if (datos.password() == null || datos.password().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "La contraseña es obligatoria al crear un usuario");
        }
        String email = normalizar(datos.email());
        if (usuarios.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "El correo ya está registrado");
        }

        Usuario usuario = new Usuario();
        copiarDatos(usuario, datos, email);
        usuario.setPassword(codificador.encode(datos.password()));
        return UsuarioResponse.desde(usuarios.save(usuario));
    }

    // UPDATE: "emailActual" es el correo del admin que hace la petición (viene del token)
    public UsuarioResponse actualizar(Long id, UsuarioRequest datos, String emailActual) {
        Usuario usuario = buscar(id);
        String email = normalizar(datos.email());

        // Solo se revisa el correo repetido si realmente cambió
        if (!email.equals(usuario.getEmail()) && usuarios.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "El correo ya está registrado");
        }
        // Evita que el admin se deje sin acceso de administrador por error
        if (usuario.getEmail().equals(emailActual) && datos.rol() != Rol.ADMIN) {
            throw new ApiException(HttpStatus.CONFLICT, "No puedes quitarte tu propio rol de administrador");
        }

        copiarDatos(usuario, datos, email);
        // Contraseña opcional: solo se cambia si viene en la petición
        if (datos.password() != null && !datos.password().isBlank()) {
            usuario.setPassword(codificador.encode(datos.password()));
        }
        return UsuarioResponse.desde(usuarios.save(usuario));
    }

    // DELETE
    public void eliminar(Long id, String emailActual) {
        Usuario usuario = buscar(id);
        if (usuario.getEmail().equals(emailActual)) {
            throw new ApiException(HttpStatus.CONFLICT, "No puedes eliminar tu propia cuenta");
        }
        usuarios.delete(usuario);
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Usuario con id " + id + " no encontrado"));
    }

    private String normalizar(String email) {
        return email.trim().toLowerCase();
    }

    private void copiarDatos(Usuario usuario, UsuarioRequest datos, String email) {
        usuario.setNombre(datos.nombre().trim());
        usuario.setApellidos(datos.apellidos().trim());
        usuario.setEmail(email);
        usuario.setDireccion(datos.direccion());
        usuario.setRol(datos.rol());
    }
}
