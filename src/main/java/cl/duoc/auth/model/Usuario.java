package cl.duoc.auth.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "usuarios")
@Getter
@Setter
public class Usuario {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private String nombre;

  @Column(nullable = false, unique = true)
  private String correo;

  @Column(nullable = false)
  private String password;

  @Column(nullable = false)
  private String region;

  @Column(nullable = false)
  private String comuna;

  @Column(nullable = false)
  private String rol;

  @Column(nullable = false, columnDefinition = "boolean default true")
  private boolean activo = true;

  @Column(name = "refresh_version")
  private Long refreshVersion = 0L;

  public long versionRefreshActual() {
    return refreshVersion == null ? 0L : refreshVersion;
  }
}
