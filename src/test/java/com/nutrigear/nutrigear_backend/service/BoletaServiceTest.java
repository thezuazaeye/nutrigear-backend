package com.nutrigear.nutrigear_backend.service;

import com.nutrigear.nutrigear_backend.dto.BoletaResponse;
import com.nutrigear.nutrigear_backend.dto.CompraRequest;
import com.nutrigear.nutrigear_backend.dto.CompraRequest.ItemCompra;
import com.nutrigear.nutrigear_backend.exception.ApiException;
import com.nutrigear.nutrigear_backend.model.Boleta;
import com.nutrigear.nutrigear_backend.model.Producto;
import com.nutrigear.nutrigear_backend.model.Rol;
import com.nutrigear.nutrigear_backend.model.Usuario;
import com.nutrigear.nutrigear_backend.repository.BoletaRepository;
import com.nutrigear.nutrigear_backend.repository.ProductoRepository;
import com.nutrigear.nutrigear_backend.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Pruebas unitarias de la lógica de compra (con mocks, sin base de datos). */
class BoletaServiceTest {

    private BoletaRepository boletas;
    private ProductoRepository productos;
    private UsuarioRepository usuarios;
    private BoletaService servicio;
    private Producto whey;
    private Producto shaker;

    @BeforeEach
    void preparar() {
        boletas = Mockito.mock(BoletaRepository.class);
        productos = Mockito.mock(ProductoRepository.class);
        usuarios = Mockito.mock(UsuarioRepository.class);
        servicio = new BoletaService(boletas, productos, usuarios);

        Usuario cliente = usuario("cliente@nutrigear.cl", Rol.CLIENTE);
        when(usuarios.findByEmail("cliente@nutrigear.cl")).thenReturn(Optional.of(cliente));

        whey = producto(1L, "Whey Protein", 30000, 10);
        shaker = producto(2L, "Shaker", 5000, 3);
        when(productos.findById(1L)).thenReturn(Optional.of(whey));
        when(productos.findById(2L)).thenReturn(Optional.of(shaker));
        when(productos.findById(99L)).thenReturn(Optional.empty());
        when(boletas.save(any(Boleta.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private Usuario usuario(String email, Rol rol) {
        Usuario u = new Usuario();
        u.setId(1L);
        u.setNombre("Cliente");
        u.setApellidos("Prueba");
        u.setEmail(email);
        u.setRol(rol);
        return u;
    }

    private Producto producto(Long id, String nombre, int precio, int stock) {
        Producto p = new Producto();
        p.setId(id);
        p.setNombre(nombre);
        p.setPrecio(precio);
        p.setStock(stock);
        p.setCategoria("Test");
        return p;
    }

    private CompraRequest compra(ItemCompra... items) {
        return new CompraRequest(List.of(items));
    }

    @Test
    void comprarCalculaElTotalYDescuentaElStock() {
        BoletaResponse boleta = servicio.comprar("cliente@nutrigear.cl",
                compra(new ItemCompra(1L, 2), new ItemCompra(2L, 1)));

        assertEquals(2 * 30000 + 5000, boleta.total());
        assertEquals(2, boleta.detalles().size());
        assertEquals(8, whey.getStock());
        assertEquals(2, shaker.getStock());
    }

    @Test
    void comprarSumaLasCantidadesDeUnProductoRepetido() {
        BoletaResponse boleta = servicio.comprar("cliente@nutrigear.cl",
                compra(new ItemCompra(1L, 1), new ItemCompra(1L, 2)));

        assertEquals(1, boleta.detalles().size());
        assertEquals(3, boleta.detalles().get(0).cantidad());
        assertEquals(90000, boleta.total());
        assertEquals(7, whey.getStock());
    }

    @Test
    void comprarSinStockSuficienteLanza409YNoDescuentaNada() {
        ApiException error = assertThrows(ApiException.class, () -> servicio.comprar("cliente@nutrigear.cl",
                compra(new ItemCompra(1L, 2), new ItemCompra(2L, 5))));

        assertEquals(HttpStatus.CONFLICT, error.getEstado());
        assertEquals(10, whey.getStock()); // el primer producto tampoco se descontó
        verify(boletas, never()).save(any());
    }

    @Test
    void comprarProductoInexistenteLanza404() {
        ApiException error = assertThrows(ApiException.class, () -> servicio.comprar("cliente@nutrigear.cl",
                compra(new ItemCompra(99L, 1))));

        assertEquals(HttpStatus.NOT_FOUND, error.getEstado());
    }

    @Test
    void clienteNoPuedeVerLaBoletaDeOtro() {
        Boleta ajena = new Boleta();
        ajena.setUsuario(usuario("otro@correo.cl", Rol.CLIENTE));
        when(boletas.findById(5L)).thenReturn(Optional.of(ajena));

        ApiException error = assertThrows(ApiException.class,
                () -> servicio.obtener(5L, "cliente@nutrigear.cl", false));

        assertEquals(HttpStatus.FORBIDDEN, error.getEstado());
    }

    @Test
    void personalPuedeVerLaBoletaDeCualquierCliente() {
        Boleta ajena = new Boleta();
        ajena.setUsuario(usuario("otro@correo.cl", Rol.CLIENTE));
        ajena.setFecha(LocalDateTime.now());
        ajena.setTotal(1000);
        when(boletas.findById(5L)).thenReturn(Optional.of(ajena));

        BoletaResponse respuesta = servicio.obtener(5L, "vendedor@nutrigear.cl", true);

        assertEquals(1000, respuesta.total());
    }

    @Test
    void obtenerBoletaInexistenteLanza404() {
        when(boletas.findById(77L)).thenReturn(Optional.empty());

        ApiException error = assertThrows(ApiException.class,
                () -> servicio.obtener(77L, "cliente@nutrigear.cl", false));

        assertEquals(HttpStatus.NOT_FOUND, error.getEstado());
    }
}
