package cl.duoc.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "RespuestaAutenticacion", description = "Tokens JWT y perfil completo del usuario autenticado")
public record LoginResponse(
  @Schema(description = "Token de acceso JWT Bearer (expira en 1 hora)")
  String token,

  @Schema(description = "Token de renovación firmado; se envía únicamente al endpoint de renovación")
  String refreshToken,

  @Schema(description = "Identificador único del usuario en base de datos", example = "1")
  Long id,

  @Schema(description = "Nombre completo del usuario", example = "Administrador San Marcos")
  String nombre,

  @Schema(description = "Correo electrónico asociado a la cuenta", example = "admin@veterinariasanmarcos.cl")
  String correo,

  @Schema(description = "Rol de autorización asignado (ADMIN, RECEPCIONISTA, VETERINARIO o USER)", example = "ADMIN")
  String rol,

  @Schema(description = "Región registrada del usuario", example = "Región Metropolitana de Santiago")
  String region,

  @Schema(description = "Comuna registrada del usuario", example = "Providencia")
  String comuna
) {}
