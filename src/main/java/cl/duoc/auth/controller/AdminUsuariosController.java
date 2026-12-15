package cl.duoc.auth.controller;

import cl.duoc.auth.dto.*;
import cl.duoc.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/usuarios")
@Tag(name = "Administración de usuarios", description = "Gestión de cuentas disponible solo para ADMIN.")
@SecurityRequirement(name = "bearerAuth")
public class AdminUsuariosController {
  private final AuthService authService;

  public AdminUsuariosController(AuthService authService) {
    this.authService = authService;
  }

  @GetMapping
  @Operation(summary = "Listar usuarios", description = "Devuelve los perfiles registrados sin exponer sus contraseñas.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Usuarios obtenidos."),
    @ApiResponse(responseCode = "401", description = "Falta un token de acceso válido."),
    @ApiResponse(responseCode = "403", description = "Se requiere el rol ADMIN.")
  })
  public List<UsuarioAdminResponse> listar() {
    return authService.listarTodos();
  }

  @PostMapping
  @Operation(summary = "Crear usuario", description = "Crea una cuenta asignando su rol desde el perfil administrador.")
  @ApiResponses({
    @ApiResponse(responseCode = "201", description = "Usuario creado."),
    @ApiResponse(responseCode = "400", description = "Los datos no cumplen las validaciones."),
    @ApiResponse(responseCode = "401", description = "Falta un token de acceso válido."),
    @ApiResponse(responseCode = "403", description = "Se requiere el rol ADMIN."),
    @ApiResponse(responseCode = "409", description = "El correo ya está registrado o la contraseña es demasiado corta.")
  })
  public ResponseEntity<UsuarioAdminResponse> crear(@Valid @RequestBody UsuarioAdminRequest req) {
    return ResponseEntity.status(HttpStatus.CREATED).body(authService.crearDesdeAdmin(req));
  }

  @PutMapping("/{id}")
  @Operation(summary = "Editar usuario", description = "Actualiza perfil, rol, contraseña opcional y estado de una cuenta.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Usuario actualizado."),
    @ApiResponse(responseCode = "400", description = "Los datos no cumplen las validaciones."),
    @ApiResponse(responseCode = "401", description = "Falta un token de acceso válido."),
    @ApiResponse(responseCode = "403", description = "Se requiere el rol ADMIN."),
    @ApiResponse(responseCode = "409", description = "No existe el usuario, el correo está repetido o la contraseña es demasiado corta.")
  })
  public UsuarioAdminResponse editar(@PathVariable Long id, @Valid @RequestBody UsuarioAdminRequest req) {
    return authService.actualizarUsuario(id, req);
  }

  @PatchMapping("/{id}/estado")
  @Operation(summary = "Cambiar estado de usuario", description = "Activa o desactiva una cuenta y revoca sus tokens de renovación vigentes.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Estado de usuario actualizado."),
    @ApiResponse(responseCode = "401", description = "Falta un token de acceso válido."),
    @ApiResponse(responseCode = "403", description = "Se requiere el rol ADMIN."),
    @ApiResponse(responseCode = "409", description = "No existe el usuario indicado.")
  })
  public UsuarioAdminResponse cambiarEstado(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
    boolean activo = Boolean.TRUE.equals(body.get("activo"));
    return authService.cambiarEstadoActivo(id, activo);
  }
}
