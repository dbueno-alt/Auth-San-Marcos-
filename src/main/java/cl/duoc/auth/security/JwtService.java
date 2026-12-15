package cl.duoc.auth.security;

import cl.duoc.auth.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
  @Value("${app.jwt.secret}")
  private String secret;

  @Value("${app.jwt.expiration-ms}")
  private long expirationMs;

  @Value("${app.jwt.refresh-expiration-ms}")
  private long refreshExpirationMs;

  @Value("${app.jwt.issuer}")
  private String issuer;

  private SecretKey clave() {
    return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
  }

  public String generar(Usuario usuario) {
    Date ahora = new Date();
    return Jwts.builder()
      .issuer(issuer)
      .subject(usuario.getCorreo())
      .claim("id", usuario.getId())
      .claim("nombre", usuario.getNombre())
      .claim("rol", usuario.getRol())
      .claim("tipo", "access")
      .issuedAt(ahora)
      .expiration(new Date(ahora.getTime() + expirationMs))
      .signWith(clave())
      .compact();
  }

  public String generarRefresh(Usuario usuario) {
    Date ahora = new Date();
    return Jwts.builder()
      .issuer(issuer)
      .subject(usuario.getCorreo())
      .claim("tipo", "refresh")
      .claim("version", usuario.versionRefreshActual())
      .issuedAt(ahora)
      .expiration(new Date(ahora.getTime() + refreshExpirationMs))
      .signWith(clave())
      .compact();
  }

  public Claims validar(String token) {
    return Jwts.parser()
      .verifyWith(clave())
      .requireIssuer(issuer)
      .build()
      .parseSignedClaims(token)
      .getPayload();
  }

  public Claims extraerClaims(String token) {
    Claims claims = validar(token);
    if (!"access".equals(claims.get("tipo", String.class))) {
      throw new IllegalArgumentException("Se requiere un token de acceso.");
    }
    return claims;
  }
}
