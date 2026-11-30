package com.nutrigear.nutrigear_backend.dto;

import com.nutrigear.nutrigear_backend.model.Boleta;
import com.nutrigear.nutrigear_backend.model.DetalleBoleta;

import java.time.LocalDateTime;
import java.util.List;

/** Boleta lista para enviar al cliente: incluye al comprador y sus líneas de detalle. */
public record BoletaResponse(
        Long id,
        LocalDateTime fecha,
        Integer total,
        UsuarioResponse cliente,
        List<DetalleResponse> detalles
) {

    public record DetalleResponse(
            Long productoId,
            String nombreProducto,
            Integer precioUnitario,
            Integer cantidad,
            Integer subtotal
    ) {
        static DetalleResponse desde(DetalleBoleta d) {
            return new DetalleResponse(d.getProductoId(), d.getNombreProducto(),
                    d.getPrecioUnitario(), d.getCantidad(), d.getSubtotal());
        }
    }

    public static BoletaResponse desde(Boleta b) {
        return new BoletaResponse(
                b.getId(), b.getFecha(), b.getTotal(),
                UsuarioResponse.desde(b.getUsuario()),
                b.getDetalles().stream().map(DetalleResponse::desde).toList());
    }
}
