package cl.duoc.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RefreshTokenRequest(
  @NotBlank(message = "Debes enviar el token de renovación")
  String refreshToken
) {}
