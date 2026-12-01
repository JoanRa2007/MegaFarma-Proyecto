package pe.edu.upeu.megafarma.controller;

/*
 * PARA ESTUDIAR · CAPA CONTROLADOR (controller)
 * Inicio de sesion (publico), cierre de sesion y perfil del usuario.
 */

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.upeu.megafarma.dto.auth.CambioPasswordRequestDTO;
import pe.edu.upeu.megafarma.dto.auth.LoginRequestDTO;
import pe.edu.upeu.megafarma.dto.auth.LoginResponseDTO;
import pe.edu.upeu.megafarma.dto.auth.UsuarioResponseDTO;
import pe.edu.upeu.megafarma.service.AuthService;
import pe.edu.upeu.megafarma.security.JwtService;
import pe.edu.upeu.megafarma.security.TraspasoAdmin;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "1. Autenticación", description = "Inicio y cierre de sesión con JWT")
public class AuthController {

    private final AuthService authService;
    private final TraspasoAdmin traspaso;
    private final JwtService jwt;

    public AuthController(AuthService authService, TraspasoAdmin traspaso, JwtService jwt) {
        this.authService = authService;
        this.traspaso = traspaso;
        this.jwt = jwt;
    }

    public record Continuacion(@NotBlank @Pattern(regexp = "[a-f0-9-]{36}\\.[a-f0-9-]{36}") String solicitud,
                               @Pattern(regexp = "[0-9]{6}") String codigo) {}
    public record Decision(@NotBlank @Pattern(regexp = "[a-f0-9-]{36}") String id, @NotNull Boolean autorizar) {}
    public record EstadoTraspaso(String estado) {}

    @GetMapping("/traspaso")
    public TraspasoAdmin.Aviso aviso(@RequestHeader("Authorization") String cabecera,
            @RequestParam(required = false) @Pattern(regexp = "[a-f0-9]{32}") String instancia) {
        return traspaso.aviso(jwt.leerClaims(cabecera.substring("Bearer ".length()).trim()), instancia);
    }

    @PostMapping(value = "/traspaso/presencia", consumes = "text/plain")
    public TraspasoAdmin.Aviso presencia(@RequestHeader("Authorization") String cabecera,
            @RequestParam @Pattern(regexp = "[a-f0-9]{32}") String instancia,
            @RequestBody @Pattern(regexp = "ACTIVA|CERRADA") String estado) {
        var claims = jwt.leerClaims(cabecera.substring("Bearer ".length()).trim());
        if ("CERRADA".equals(estado)) {
            traspaso.cerrarPresencia(claims, instancia);
            return new TraspasoAdmin.Aviso(null);
        }
        return traspaso.aviso(claims, instancia);
    }

    @PostMapping("/traspaso")
    public EstadoTraspaso decidir(@RequestHeader("Authorization") String cabecera,
                                   @Valid @RequestBody Decision decision) {
        return new EstadoTraspaso(traspaso.decidir(jwt.leerClaims(cabecera.substring("Bearer ".length()).trim()),
                decision.id(), decision.autorizar()));
    }

    @PostMapping("/traspaso/continuar")
    public ResponseEntity<LoginResponseDTO> continuar(@Valid @RequestBody Continuacion solicitud) {
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(traspaso.continuar(solicitud.solicitud(), solicitud.codigo()));
    }

    @PostMapping("/login")
    @SecurityRequirements
    @Operation(summary = "Iniciar sesión (HU-21)",
            description = "Devuelve un token JWT. Envíelo en la cabecera Authorization: Bearer <token>. "
                    + "Tras varios fallos desde la misma IP responde 429.")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO request,
                                                  HttpServletRequest http) {
        return ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
                .body(authService.login(request, http.getRemoteAddr()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Cerrar sesión: el token queda revocado aunque no haya expirado")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String cabecera) {
        authService.logout(cabecera.substring("Bearer ".length()).trim());
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/password")
    @Operation(summary = "Cambiar la propia contraseña",
            description = "Pide la contraseña actual. Quita la marca de contraseña temporal.")
    public ResponseEntity<Void> cambiarPassword(@Valid @RequestBody CambioPasswordRequestDTO request) {
        authService.cambiarPassword(request.getActual(), request.getNueva());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @Operation(summary = "Datos, rol y permisos del usuario autenticado")
    public ResponseEntity<UsuarioResponseDTO> perfil() {
        return ResponseEntity.ok(authService.perfil());
    }
}
