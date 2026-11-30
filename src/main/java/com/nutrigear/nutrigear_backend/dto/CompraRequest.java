package com.nutrigear.nutrigear_backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Lo que envía el frontend al comprar: solo ids y cantidades.
 * Los precios y el total NO se envían: el servidor los toma de la base de datos
 * (así nadie puede "comprar más barato" manipulando la petición).
 */
public record CompraRequest(

        @NotEmpty(message = "La compra debe tener al menos un producto")
        @Valid
        List<ItemCompra> items
) {

    public record ItemCompra(

            @NotNull(message = "El id del producto es obligatorio")
            Long productoId,

            @NotNull(message = "La cantidad es obligatoria")
            @Min(value = 1, message = "La cantidad mínima es 1")
            Integer cantidad
    ) {
    }
}
