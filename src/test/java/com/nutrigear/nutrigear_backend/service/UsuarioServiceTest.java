package com.nutrigear.nutrigear_backend.service;

import com.nutrigear.nutrigear_backend.dto.UsuarioRequest;
import com.nutrigear.nutrigear_backend.dto.UsuarioResponse;
import com.nutrigear.nutrigear_backend.exception.ApiException;
import com.nutrigear.nutrigear_backend.model.Rol;
import com.nutrigear.nutrigear_backend.model.Usuario;
import com.nutrigear.nutrigear_backend.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de la lógica de UsuarioService.
 * Se usan "mocks" (dobles falsos) del repositorio y del codificador:
 * así se prueba solo la lógica, sin base de datos ni servidor.
 */
class UsuarioServiceTest {

    private UsuarioRepository repositorio;
    private PasswordEncoder codificador;
    private UsuarioService servicio;

    @BeforeEach
    void preparar() {
        repositorio = Mockito.mock(UsuarioRepository.class);
        codificador = Mockito.mock(PasswordEncoder.class);
        servicio = new UsuarioService(repositorio, codificador);
        // save() devuelve lo mismo que recibe
        when(repositorio.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        when(codificador.encode(any())).thenReturn("HASH");
    }

    private UsuarioRequest peticion(String email, String password, Rol rol) {
        return new UsuarioRequest("Ana", "Pérez", email, password, "Calle 1", rol);
    }

    private Usuario usuarioExistente(String email, Rol rol) {
        Usuario u = new Usuario();
        u.setId(1L);
        u.setNombre("Ana");
        u.setApellidos("Pérez");
        u.setEmail(email);
        u.setPassword("HASH_ANTIGUO");
        u.setRol(rol);
        return u;
    }

    @Test
    void crearGuardaLaClaveConHashYElCorreoEnMinusculas() {
        when(repositorio.existsByEmail("ana@correo.cl")).thenReturn(false);

        UsuarioResponse respuesta = servicio.crear(peticion("  ANA@correo.cl ", "clave123", Rol.VENDEDOR));

        ArgumentCaptor<Usuario> capturado = ArgumentCaptor.forClass(Usuario.class);
        verify(repositorio).save(capturado.capture());
        assertEquals("HASH", capturado.getValue().getPassword());
        assertEquals("ana@correo.cl", respuesta.email());
        assertEquals(Rol.VENDEDOR, respuesta.rol());
    }

    @Test
    void crearConCorreoRepetidoLanza409() {
        when(repositorio.existsByEmail("ana@correo.cl")).thenReturn(true);

        ApiException error = assertThrows(ApiException.class,
                () -> servicio.crear(peticion("ana@correo.cl", "clave123", Rol.CLIENTE)));

        assertEquals(HttpStatus.CONFLICT, error.getEstado());
        verify(repositorio, never()).save(any());
    }

    @Test
    void crearSinContrasenaLanza400() {
        ApiException error = assertThrows(ApiException.class,
                () -> servicio.crear(peticion("ana@correo.cl", null, Rol.CLIENTE)));

        assertEquals(HttpStatus.BAD_REQUEST, error.getEstado());
    }

    @Test
    void obtenerInexistenteLanza404() {
        when(repositorio.findById(99L)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class, () -> servicio.obtener(99L));

        assertEquals(HttpStatus.NOT_FOUND, error.getEstado());
    }

    @Test
    void actualizarSinContrasenaConservaLaActual() {
        when(repositorio.findById(1L)).thenReturn(Optional.of(usuarioExistente("ana@correo.cl", Rol.CLIENTE)));

        servicio.actualizar(1L, peticion("ana@correo.cl", null, Rol.VENDEDOR), "admin@nutrigear.cl");

        ArgumentCaptor<Usuario> capturado = ArgumentCaptor.forClass(Usuario.class);
        verify(repositorio).save(capturado.capture());
        assertEquals("HASH_ANTIGUO", capturado.getValue().getPassword());
        assertEquals(Rol.VENDEDOR, capturado.getValue().getRol());
    }

    @Test
    void actualizarConContrasenaNuevaLaCodifica() {
        when(repositorio.findById(1L)).thenReturn(Optional.of(usuarioExistente("ana@correo.cl", Rol.CLIENTE)));

        servicio.actualizar(1L, peticion("ana@correo.cl", "nueva1234", Rol.CLIENTE), "admin@nutrigear.cl");

        ArgumentCaptor<Usuario> capturado = ArgumentCaptor.forClass(Usuario.class);
        verify(repositorio).save(capturado.capture());
        assertEquals("HASH", capturado.getValue().getPassword());
    }

    @Test
    void adminNoPuedeQuitarseSuPropioRol() {
        when(repositorio.findById(1L)).thenReturn(Optional.of(usuarioExistente("admin@nutrigear.cl", Rol.ADMIN)));

        ApiException error = assertThrows(ApiException.class,
                () -> servicio.actualizar(1L, peticion("admin@nutrigear.cl", null, Rol.CLIENTE), "admin@nutrigear.cl"));

        assertEquals(HttpStatus.CONFLICT, error.getEstado());
    }

    @Test
    void adminNoPuedeEliminarseASiMismo() {
        when(repositorio.findById(1L)).thenReturn(Optional.of(usuarioExistente("admin@nutrigear.cl", Rol.ADMIN)));

        ApiException error = assertThrows(ApiException.class,
                () -> servicio.eliminar(1L, "admin@nutrigear.cl"));

        assertEquals(HttpStatus.CONFLICT, error.getEstado());
        verify(repositorio, never()).delete(any());
    }

    @Test
    void eliminarOtroUsuarioLoBorra() {
        Usuario otro = usuarioExistente("ana@correo.cl", Rol.CLIENTE);
        when(repositorio.findById(1L)).thenReturn(Optional.of(otro));

        servicio.eliminar(1L, "admin@nutrigear.cl");

        verify(repositorio).delete(otro);
    }
}
