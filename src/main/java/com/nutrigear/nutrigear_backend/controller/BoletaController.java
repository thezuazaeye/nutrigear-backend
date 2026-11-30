package com.nutrigear.nutrigear_backend.controller;

import com.nutrigear.nutrigear_backend.dto.BoletaResponse;
import com.nutrigear.nutrigear_backend.dto.CompraRequest;
import com.nutrigear.nutrigear_backend.service.BoletaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Flujo de compra: /api/v1/boletas */
@RestController
@RequestMapping("/api/v1/boletas")
@Tag(name = "Boletas", description = "Compras. El CLIENTE compra y ve las suyas; ADMIN y VENDEDOR consultan todas")
public class BoletaController {

    private final BoletaService servicio;

    public BoletaController(BoletaService servicio) {
        this.servicio = servicio;
    }

    // POST: el cliente confirma su compra (201 Created). El cliente sale del token, no del cuerpo.
    @Operation(summary = "Realizar una compra", description = "Requiere token con rol CLIENTE. Descuenta stock y genera la boleta")
    @PostMapping
    public ResponseEntity<BoletaResponse> comprar(@Valid @RequestBody CompraRequest datos,
                                                  Authentication autenticacion) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(servicio.comprar(autenticacion.getName(), datos));
    }

    @Operation(summary = "Ver mis compras", description = "Requiere token con rol CLIENTE")
    @GetMapping("/mis-compras")
    public List<BoletaResponse> misCompras(Authentication autenticacion) {
        return servicio.misCompras(autenticacion.getName());
    }

    @Operation(summary = "Listar todas las boletas", description = "Requiere token con rol ADMIN o VENDEDOR")
    @GetMapping
    public List<BoletaResponse> listar() {
        return servicio.listarTodas();
    }

    @Operation(summary = "Obtener una boleta por id",
            description = "ADMIN y VENDEDOR ven cualquiera; un CLIENTE solo las suyas")
    @GetMapping("/{id}")
    public BoletaResponse obtener(@PathVariable Long id, Authentication autenticacion) {
        boolean esPersonal = autenticacion.getAuthorities().stream().anyMatch(a ->
                a.getAuthority().equals("ROLE_ADMIN") || a.getAuthority().equals("ROLE_VENDEDOR"));
        return servicio.obtener(id, autenticacion.getName(), esPersonal);
    }
}
