package cl.duoc.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cl.duoc.auth.dto.LoginRequest;
import cl.duoc.auth.dto.LoginResponse;
import cl.duoc.auth.dto.RegistroRequest;
import cl.duoc.auth.dto.UsuarioAdminRequest;
import cl.duoc.auth.dto.UsuarioAdminResponse;
import cl.duoc.auth.model.Usuario;
import cl.duoc.auth.repository.UsuarioRepository;
import cl.duoc.auth.security.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
  private static final String CORREO = "cliente@ejemplo.cl";
  private static final String REFRESH_ANTERIOR = "refresh-anterior";

  @Mock
  private UsuarioRepository usuarios;

  @Mock
  private PasswordEncoder encoder;

  @Mock
  private JwtService jwt;

  private AuthService servicio;

  @BeforeEach
  void prepararServicio() {
    servicio = new AuthService(usuarios, encoder, jwt);
  }

  @Test
  void loginNormalizaElCorreoVerificaLaClaveYEmiteTokens() {
    Usuario usuario = crearUsuario(0L);
    LoginRequest request = new LoginRequest("  CLIENTE@EJEMPLO.CL  ", "clave-segura");
    when(usuarios.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.of(usuario));
    when(encoder.matches("clave-segura", "hash")).thenReturn(true);
    when(usuarios.save(usuario)).thenReturn(usuario);
    when(jwt.generar(usuario)).thenReturn("access-nuevo");
    when(jwt.generarRefresh(usuario)).thenReturn("refresh-nuevo");

    LoginResponse respuesta = servicio.login(request);

    assertEquals("access-nuevo", respuesta.token());
    assertEquals("refresh-nuevo", respuesta.refreshToken());
    assertEquals(1L, usuario.versionRefreshActual());
    verify(encoder).matches("clave-segura", "hash");
    verify(usuarios).save(usuario);
  }

  @Test
  void loginRechazaUnaCuentaDesactivadaAntesDeVerificarLaClave() {
    Usuario usuario = crearUsuario(0L);
    usuario.setActivo(false);
    when(usuarios.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.of(usuario));

    assertThrows(BadCredentialsException.class,
      () -> servicio.login(new LoginRequest(CORREO, "clave-segura")));

    verify(encoder, never()).matches("clave-segura", "hash");
    verify(usuarios, never()).save(usuario);
  }

  @Test
  void loginRechazaUnaClaveIncorrectaSinGuardarLaSesion() {
    Usuario usuario = crearUsuario(0L);
    when(usuarios.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.of(usuario));
    when(encoder.matches("clave-incorrecta", "hash")).thenReturn(false);

    assertThrows(BadCredentialsException.class,
      () -> servicio.login(new LoginRequest(CORREO, "clave-incorrecta")));

    verify(usuarios, never()).save(usuario);
  }

  @Test
  void loginRechazaUnCorreoInexistenteSinVerificarLaClave() {
    when(usuarios.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.empty());

    assertThrows(BadCredentialsException.class,
      () -> servicio.login(new LoginRequest(CORREO, "clave-segura")));

    verify(encoder, never()).matches("clave-segura", "hash");
    verify(usuarios, never()).save(any(Usuario.class));
  }

  @Test
  void registrarNormalizaDatosFijaRolDeClienteYGuardaClaveCodificada() {
    RegistroRequest request = new RegistroRequest(
      "  Camila Soto  ", " CAMILA@EJEMPLO.CL ", "clave-segura", " O'Higgins ", " Rancagua ");
    when(usuarios.existsByCorreoIgnoreCase("camila@ejemplo.cl")).thenReturn(false);
    when(encoder.encode("clave-segura")).thenReturn("hash-nuevo");
    when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
    when(jwt.generar(any(Usuario.class))).thenReturn("access-nuevo");
    when(jwt.generarRefresh(any(Usuario.class))).thenReturn("refresh-nuevo");

    LoginResponse respuesta = servicio.registrar(request);

    ArgumentCaptor<Usuario> usuarioGuardado = ArgumentCaptor.forClass(Usuario.class);
    verify(usuarios).save(usuarioGuardado.capture());
    Usuario nuevo = usuarioGuardado.getValue();
    assertEquals("Camila Soto", nuevo.getNombre());
    assertEquals("camila@ejemplo.cl", nuevo.getCorreo());
    assertEquals("hash-nuevo", nuevo.getPassword());
    assertEquals("O'Higgins", nuevo.getRegion());
    assertEquals("Rancagua", nuevo.getComuna());
    assertEquals("USER", nuevo.getRol());
    assertTrue(nuevo.isActivo());
    assertEquals("access-nuevo", respuesta.token());
    assertEquals("refresh-nuevo", respuesta.refreshToken());
  }

  @Test
  void registrarRechazaUnCorreoDuplicadoSinCodificarNiGuardar() {
    RegistroRequest request = new RegistroRequest(
      "Camila Soto", " CAMILA@EJEMPLO.CL ", "clave-segura", "O'Higgins", "Rancagua");
    when(usuarios.existsByCorreoIgnoreCase("camila@ejemplo.cl")).thenReturn(true);

    assertThrows(IllegalArgumentException.class, () -> servicio.registrar(request));

    verify(encoder, never()).encode("clave-segura");
    verify(usuarios, never()).save(any(Usuario.class));
  }

  @Test
  void crearDesdeAdminGuardaDatosNormalizadosRolYEstadoSolicitados() {
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "  Vet Uno  ", " VET@EJEMPLO.CL ", "clave-segura", " O'Higgins ", " Rancagua ",
      "VETERINARIO", false);
    when(usuarios.existsByCorreoIgnoreCase("vet@ejemplo.cl")).thenReturn(false);
    when(encoder.encode("clave-segura")).thenReturn("hash-nuevo");
    when(usuarios.save(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

    UsuarioAdminResponse respuesta = servicio.crearDesdeAdmin(request);

    ArgumentCaptor<Usuario> usuarioGuardado = ArgumentCaptor.forClass(Usuario.class);
    verify(usuarios).save(usuarioGuardado.capture());
    Usuario nuevo = usuarioGuardado.getValue();
    assertEquals("Vet Uno", nuevo.getNombre());
    assertEquals("vet@ejemplo.cl", nuevo.getCorreo());
    assertEquals("hash-nuevo", nuevo.getPassword());
    assertEquals("VETERINARIO", nuevo.getRol());
    assertFalse(nuevo.isActivo());
    assertEquals("vet@ejemplo.cl", respuesta.correo());
    assertEquals("VETERINARIO", respuesta.rol());
    assertFalse(respuesta.activo());
  }

  @Test
  void crearDesdeAdminRechazaCorreoDuplicadoAntesDeCodificarLaClave() {
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "Vet Uno", " VET@EJEMPLO.CL ", "clave-segura", "O'Higgins", "Rancagua", "VETERINARIO", true);
    when(usuarios.existsByCorreoIgnoreCase("vet@ejemplo.cl")).thenReturn(true);

    assertThrows(IllegalArgumentException.class, () -> servicio.crearDesdeAdmin(request));

    verify(encoder, never()).encode("clave-segura");
    verify(usuarios, never()).save(any(Usuario.class));
  }

  @Test
  void crearDesdeAdminRechazaUnaClaveCortaSinGuardarla() {
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "Vet Uno", "vet@ejemplo.cl", "12345", "O'Higgins", "Rancagua", "VETERINARIO", true);
    when(usuarios.existsByCorreoIgnoreCase("vet@ejemplo.cl")).thenReturn(false);

    assertThrows(IllegalArgumentException.class, () -> servicio.crearDesdeAdmin(request));

    verify(encoder, never()).encode("12345");
    verify(usuarios, never()).save(any(Usuario.class));
  }

  @Test
  void crearDesdeAdminRechazaUnaClaveNulaSinGuardar() {
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "Vet Uno", "vet@ejemplo.cl", null, "O'Higgins", "Rancagua", "VETERINARIO", true);
    when(usuarios.existsByCorreoIgnoreCase("vet@ejemplo.cl")).thenReturn(false);

    assertThrows(IllegalArgumentException.class, () -> servicio.crearDesdeAdmin(request));

    verify(usuarios, never()).save(any(Usuario.class));
  }

  @Test
  void actualizarUsuarioActualizaPerfilConservaClaveEnBlancoYRotaRefresh() {
    Usuario usuario = crearUsuario(4L);
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "  Cliente Actualizado  ", " CLIENTE@EJEMPLO.CL ", "   ", " Maule ", " Talca ",
      "RECEPCIONISTA", false);
    when(usuarios.findById(8L)).thenReturn(Optional.of(usuario));
    when(usuarios.save(usuario)).thenReturn(usuario);

    UsuarioAdminResponse respuesta = servicio.actualizarUsuario(8L, request);

    assertEquals("Cliente Actualizado", usuario.getNombre());
    assertEquals(CORREO, usuario.getCorreo());
    assertEquals("hash", usuario.getPassword());
    assertEquals("Maule", usuario.getRegion());
    assertEquals("Talca", usuario.getComuna());
    assertEquals("RECEPCIONISTA", usuario.getRol());
    assertFalse(usuario.isActivo());
    assertEquals(5L, usuario.versionRefreshActual());
    assertEquals("RECEPCIONISTA", respuesta.rol());
    assertFalse(respuesta.activo());
    verify(encoder, never()).encode("   ");
    verify(usuarios).save(usuario);
  }

  @Test
  void actualizarUsuarioRechazaUnCorreoQueYaPerteneceAOtraCuenta() {
    Usuario usuario = crearUsuario(4L);
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "Cliente Actualizado", "ocupado@ejemplo.cl", "clave-nueva", "Maule", "Talca", "USER", true);
    when(usuarios.findById(8L)).thenReturn(Optional.of(usuario));
    when(usuarios.existsByCorreoIgnoreCase("ocupado@ejemplo.cl")).thenReturn(true);

    assertThrows(IllegalArgumentException.class, () -> servicio.actualizarUsuario(8L, request));

    verify(encoder, never()).encode("clave-nueva");
    verify(usuarios, never()).save(usuario);
    assertEquals(CORREO, usuario.getCorreo());
  }

  @Test
  void actualizarUsuarioCodificaLaNuevaClaveYRotaRefresh() {
    Usuario usuario = crearUsuario(2L);
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "Cliente", CORREO, "clave-nueva", "O'Higgins", "Rancagua", "USER", null);
    when(usuarios.findById(8L)).thenReturn(Optional.of(usuario));
    when(encoder.encode("clave-nueva")).thenReturn("hash-nuevo");
    when(usuarios.save(usuario)).thenReturn(usuario);

    servicio.actualizarUsuario(8L, request);

    assertEquals("hash-nuevo", usuario.getPassword());
    assertEquals(3L, usuario.versionRefreshActual());
    verify(encoder).encode("clave-nueva");
    verify(usuarios).save(usuario);
  }

  @Test
  void actualizarUsuarioRechazaUnIdInexistenteSinGuardar() {
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "Cliente", CORREO, "clave-nueva", "O'Higgins", "Rancagua", "USER", true);
    when(usuarios.findById(99L)).thenReturn(Optional.empty());

    assertThrows(IllegalArgumentException.class, () -> servicio.actualizarUsuario(99L, request));

    verify(usuarios, never()).save(any(Usuario.class));
  }

  @Test
  void actualizarUsuarioRechazaUnaClaveCortaSinModificarLaCuenta() {
    Usuario usuario = crearUsuario(4L);
    UsuarioAdminRequest request = new UsuarioAdminRequest(
      "Otro nombre", CORREO, "12345", "Maule", "Talca", "USER", false);
    when(usuarios.findById(8L)).thenReturn(Optional.of(usuario));

    assertThrows(IllegalArgumentException.class, () -> servicio.actualizarUsuario(8L, request));

    assertEquals("Cliente de prueba", usuario.getNombre());
    assertEquals(CORREO, usuario.getCorreo());
    verify(encoder, never()).encode("12345");
    verify(usuarios, never()).save(usuario);
  }

  @Test
  void cambiarEstadoActivoDesactivaLaCuentaYRotaRefresh() {
    Usuario usuario = crearUsuario(4L);
    when(usuarios.findById(8L)).thenReturn(Optional.of(usuario));
    when(usuarios.save(usuario)).thenReturn(usuario);

    UsuarioAdminResponse respuesta = servicio.cambiarEstadoActivo(8L, false);

    assertFalse(usuario.isActivo());
    assertEquals(5L, usuario.versionRefreshActual());
    assertFalse(respuesta.activo());
    verify(usuarios).save(usuario);
  }

  @Test
  void cambiarEstadoActivoRechazaUnUsuarioInexistente() {
    when(usuarios.findById(99L)).thenReturn(Optional.empty());

    assertThrows(IllegalArgumentException.class, () -> servicio.cambiarEstadoActivo(99L, false));

    verify(usuarios, never()).save(any(Usuario.class));
  }

  @Test
  void listarTodosDevuelvePerfilesAdministrativosSinContrasenas() {
    Usuario usuario = crearUsuario(0L);
    when(usuarios.findAll()).thenReturn(List.of(usuario));

    List<UsuarioAdminResponse> respuesta = servicio.listarTodos();

    assertEquals(1, respuesta.size());
    assertEquals(usuario.getNombre(), respuesta.get(0).nombre());
    assertEquals(CORREO, respuesta.get(0).correo());
    assertEquals("USER", respuesta.get(0).rol());
    verify(usuarios).findAll();
  }

  @Test
  void renovarRotaLaVersionYEntregaUnNuevoParDeTokens() {
    Usuario usuario = crearUsuario(4L);
    Claims claims = claimsRefresh(CORREO, 4L);
    when(jwt.validar(REFRESH_ANTERIOR)).thenReturn(claims);
    when(usuarios.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.of(usuario));
    when(usuarios.save(usuario)).thenReturn(usuario);
    when(jwt.generar(usuario)).thenReturn("access-nuevo");
    when(jwt.generarRefresh(usuario)).thenReturn("refresh-nuevo");

    LoginResponse respuesta = servicio.renovar(REFRESH_ANTERIOR);

    assertEquals(5L, usuario.versionRefreshActual());
    assertEquals("access-nuevo", respuesta.token());
    assertEquals("refresh-nuevo", respuesta.refreshToken());
    verify(usuarios).save(usuario);
  }

  @Test
  void renovarRechazaUnTokenDeAcceso() {
    Claims claims = claimsRefresh(CORREO, 0L);
    when(claims.get("tipo")).thenReturn("access");
    when(jwt.validar(REFRESH_ANTERIOR)).thenReturn(claims);

    assertThrows(BadCredentialsException.class, () -> servicio.renovar(REFRESH_ANTERIOR));

    verify(usuarios, never()).findByCorreoIgnoreCase(CORREO);
  }

  @Test
  void renovarRechazaUnRefreshAnteriorYaRotado() {
    Usuario usuario = crearUsuario(5L);
    Claims claims = claimsRefresh(CORREO, 4L);
    when(jwt.validar(REFRESH_ANTERIOR)).thenReturn(claims);
    when(usuarios.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.of(usuario));

    assertThrows(BadCredentialsException.class, () -> servicio.renovar(REFRESH_ANTERIOR));

    verify(usuarios, never()).save(usuario);
  }

  @Test
  void renovarRechazaUnaCuentaDesactivadaSinGuardarTokens() {
    Usuario usuario = crearUsuario(4L);
    usuario.setActivo(false);
    Claims claims = claimsRefresh(CORREO, 4L);
    when(jwt.validar(REFRESH_ANTERIOR)).thenReturn(claims);
    when(usuarios.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.of(usuario));

    assertThrows(BadCredentialsException.class, () -> servicio.renovar(REFRESH_ANTERIOR));

    verify(usuarios, never()).save(usuario);
  }

  @Test
  void renovarRechazaUnRefreshDeUnUsuarioInexistente() {
    Claims claims = claimsRefresh(CORREO, 4L);
    when(jwt.validar(REFRESH_ANTERIOR)).thenReturn(claims);
    when(usuarios.findByCorreoIgnoreCase(CORREO)).thenReturn(Optional.empty());

    assertThrows(BadCredentialsException.class, () -> servicio.renovar(REFRESH_ANTERIOR));

    verify(usuarios, never()).save(any(Usuario.class));
  }

  @Test
  void renovarRechazaUnJwtInvalidoAntesDeConsultarElUsuario() {
    when(jwt.validar(REFRESH_ANTERIOR)).thenThrow(new JwtException("Token inválido"));

    assertThrows(BadCredentialsException.class, () -> servicio.renovar(REFRESH_ANTERIOR));

    verify(usuarios, never()).findByCorreoIgnoreCase(CORREO);
  }

  @Test
  void renovarRechazaUnRefreshSinSubjectAntesDeConsultarElUsuario() {
    Claims claims = claimsRefresh("  ", 4L);
    when(jwt.validar(REFRESH_ANTERIOR)).thenReturn(claims);

    assertThrows(BadCredentialsException.class, () -> servicio.renovar(REFRESH_ANTERIOR));

    verify(usuarios, never()).findByCorreoIgnoreCase(CORREO);
  }

  @Test
  void renovarRechazaUnaVersionDeRefreshConTipoInvalido() {
    Claims claims = org.mockito.Mockito.mock(Claims.class);
    when(claims.get("tipo")).thenReturn("refresh");
    when(claims.get("version")).thenReturn("4");
    when(claims.getSubject()).thenReturn(CORREO);
    when(jwt.validar(REFRESH_ANTERIOR)).thenReturn(claims);

    assertThrows(BadCredentialsException.class, () -> servicio.renovar(REFRESH_ANTERIOR));

    verify(usuarios, never()).findByCorreoIgnoreCase(CORREO);
  }

  private Claims claimsRefresh(String correo, long version) {
    Claims claims = org.mockito.Mockito.mock(Claims.class);
    when(claims.get("tipo")).thenReturn("refresh");
    when(claims.get("version")).thenReturn(version);
    when(claims.getSubject()).thenReturn(correo);
    return claims;
  }

  private Usuario crearUsuario(long version) {
    Usuario usuario = new Usuario();
    usuario.setId(8L);
    usuario.setNombre("Cliente de prueba");
    usuario.setCorreo(CORREO);
    usuario.setPassword("hash");
    usuario.setRegion("O'Higgins");
    usuario.setComuna("Rancagua");
    usuario.setRol("USER");
    usuario.setRefreshVersion(version);
    return usuario;
  }
}
