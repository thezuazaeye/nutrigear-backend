package com.nutrigear.nutrigear_backend.service;

import com.nutrigear.nutrigear_backend.dto.BoletaResponse;
import com.nutrigear.nutrigear_backend.dto.CompraRequest;
import com.nutrigear.nutrigear_backend.exception.ApiException;
import com.nutrigear.nutrigear_backend.model.Boleta;
import com.nutrigear.nutrigear_backend.model.DetalleBoleta;
import com.nutrigear.nutrigear_backend.model.Producto;
import com.nutrigear.nutrigear_backend.model.Usuario;
import com.nutrigear.nutrigear_backend.repository.BoletaRepository;
import com.nutrigear.nutrigear_backend.repository.ProductoRepository;
import com.nutrigear.nutrigear_backend.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lógica de la compra. Reglas:
 *  - los precios y el total los calcula el servidor con los datos de la base;
 *  - se valida el stock de TODOS los productos antes de descontar nada;
 *  - si un mismo producto viene repetido, sus cantidades se suman;
 *  - un cliente solo puede ver sus propias boletas (ADMIN y VENDEDOR ven todas).
 * @Transactional: si algo falla a mitad de camino, la base de datos se revierte completa.
 */
@Service
public class BoletaService {

    private final BoletaRepository boletas;
    private final ProductoRepository productos;
    private final UsuarioRepository usuarios;

    public BoletaService(BoletaRepository boletas, ProductoRepository productos, UsuarioRepository usuarios) {
        this.boletas = boletas;
        this.productos = productos;
        this.usuarios = usuarios;
    }

    @Transactional
    public BoletaResponse comprar(String emailCliente, CompraRequest datos) {
        Usuario cliente = usuarios.findByEmail(emailCliente).orElseThrow(
                () -> new ApiException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));

        // 1) Junta los productos repetidos: id -> cantidad total
        Map<Long, Integer> cantidades = new LinkedHashMap<>();
        for (CompraRequest.ItemCompra item : datos.items()) {
            cantidades.merge(item.productoId(), item.cantidad(), Integer::sum);
        }

        // 2) Valida existencia y stock de todo ANTES de modificar nada
        List<Producto> comprados = new ArrayList<>();
        for (Map.Entry<Long, Integer> linea : cantidades.entrySet()) {
            Producto p = productos.findById(linea.getKey()).orElseThrow(
                    () -> new ApiException(HttpStatus.NOT_FOUND,
                            "Producto con id " + linea.getKey() + " no encontrado"));
            if (p.getStock() < linea.getValue()) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Stock insuficiente para '" + p.getNombre() + "': disponible "
                                + p.getStock() + ", solicitado " + linea.getValue());
            }
            comprados.add(p);
        }

        // 3) Todo está bien: descuenta stock, arma los detalles y calcula el total
        Boleta boleta = new Boleta();
        boleta.setUsuario(cliente);
        boleta.setFecha(LocalDateTime.now());

        int total = 0;
        for (Producto p : comprados) {
            int cantidad = cantidades.get(p.getId());
            int subtotal = p.getPrecio() * cantidad;

            p.setStock(p.getStock() - cantidad);
            productos.save(p);

            DetalleBoleta detalle = new DetalleBoleta();
            detalle.setProductoId(p.getId());
            detalle.setNombreProducto(p.getNombre());
            detalle.setPrecioUnitario(p.getPrecio());
            detalle.setCantidad(cantidad);
            detalle.setSubtotal(subtotal);
            boleta.agregarDetalle(detalle);

            total += subtotal;
        }
        boleta.setTotal(total);

        return BoletaResponse.desde(boletas.save(boleta));
    }

    @Transactional(readOnly = true)
    public List<BoletaResponse> misCompras(String emailCliente) {
        return boletas.findByUsuarioEmailOrderByFechaDesc(emailCliente).stream()
                .map(BoletaResponse::desde).toList();
    }

    @Transactional(readOnly = true)
    public List<BoletaResponse> listarTodas() {
        return boletas.findAllByOrderByFechaDesc().stream().map(BoletaResponse::desde).toList();
    }

    @Transactional(readOnly = true)
    public BoletaResponse obtener(Long id, String emailSolicitante, boolean esPersonal) {
        Boleta boleta = boletas.findById(id).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Boleta con id " + id + " no encontrada"));

        // Un cliente solo puede ver SUS boletas
        if (!esPersonal && !boleta.getUsuario().getEmail().equals(emailSolicitante)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "No puedes ver la boleta de otro cliente");
        }
        return BoletaResponse.desde(boleta);
    }
}
