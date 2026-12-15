package com.barberiaroyal.barberia;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;

import com.barberiaroyal.barberia.config.ConfiguracionLocal;
import com.barberiaroyal.barberia.entity.Perfiles;
import com.barberiaroyal.barberia.entity.Usuarios;
import com.barberiaroyal.barberia.service.JwtService;
import com.barberiaroyal.barberia.service.SesionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Filtros reales, firma real y JwtService real; el login contra MySQL está simulado.
@WebMvcTest(SesionController.class)
@Import({ConfiguracionLocal.class, JwtService.class})
@ActiveProfiles("test")
class JwtHttpTest {
    private static final String EMISOR = "barberia-royal";

    @Autowired MockMvc mvc;
    @Autowired JwtEncoder encoder;
    @Autowired ObjectMapper json;
    @MockitoBean SesionService sesiones;

    private String firmado(JwtEncoder conClave, String emisor, Instant expira, String rol) {
        var reclamos = JwtClaimsSet.builder().issuer(emisor).subject("ana@example.test")
                .issuedAt(Instant.now().minusSeconds(600)).expiresAt(expira)
                .claim("usuarioId", 5).claim("nombre", "Ana");
        if (rol != null) reclamos.claim("rol", rol);
        return conClave.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),
                reclamos.build())).getTokenValue();
    }

    private String vigente(String rol) {
        return firmado(encoder, EMISOR, Instant.now().plusSeconds(300), rol);
    }

    @Test
    void laClaveEsTextoUtf8DeAlMenos32Bytes() {
        var config = new ConfiguracionLocal();
        String secreto = "clave-solo-para-pruebas-barberia-royal-0001";
        assertThat(config.claveJwt(secreto).getEncoded()).isEqualTo(secreto.getBytes(StandardCharsets.UTF_8));
        assertThat(config.claveJwt(secreto).getAlgorithm()).isEqualTo("HmacSHA256");
        assertThat(config.claveJwt("a".repeat(32)).getEncoded()).hasSize(32);
        assertThat(config.claveJwt("ñ".repeat(16)).getEncoded()).hasSize(32);
        for (String corta : new String[]{"", " ".repeat(32), "a".repeat(31), "ñ".repeat(15)}) {
            assertThatThrownBy(() -> config.claveJwt(corta)).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("BARBERIA_JWT_SECRET");
        }
    }

    @Test
    void elLoginDevuelveUnTokenBearerSinCrearSesion() throws Exception {
        Perfiles perfil = mock(Perfiles.class);
        when(perfil.getId()).thenReturn(7L);
        when(perfil.getRol()).thenReturn("admin");
        when(perfil.nombreVisible()).thenReturn("Administración");
        when(perfil.getUsuario()).thenReturn(new Usuarios("admin@example.test", "$2a$hash"));
        when(sesiones.iniciar("admin@example.test", "clave-secreta", "admin")).thenReturn(perfil);

        var resultado = mvc.perform(post("/api/sesion").contentType("application/json").content("""
                        {"correo":"admin@example.test","contrasena":"clave-secreta","panel":"admin"}"""))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.perfil.rol").value("admin"))
                .andExpect(jsonPath("$.perfil.contrasena").doesNotExist())
                .andReturn();
        assertThat(resultado.getRequest().getSession(false)).isNull();
        String token = json.readTree(resultado.getResponse().getContentAsString()).get("accessToken").asText();
        assertThat(token.split("\\.")).hasSize(3);
        assertThat(token).doesNotContain("clave-secreta");

        mvc.perform(get("/api/sesion").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(7))
                .andExpect(jsonPath("$.rol").value("admin"))
                .andExpect(jsonPath("$.barberoId").doesNotExist())
                .andExpect(jsonPath("$.nombre").value("Administración"))
                .andExpect(jsonPath("$.correo").value("admin@example.test"));
    }

    @Test
    void credencialesIncorrectasNoEmitenToken() throws Exception {
        when(sesiones.iniciar(anyString(), anyString(), anyString()))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        mvc.perform(post("/api/sesion").contentType("application/json").content("""
                        {"correo":"admin@example.test","contrasena":"otra-clave","panel":"admin"}"""))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void rechazaTokensCaducadosDeOtroEmisorOFirmadosConOtraClave() throws Exception {
        var otraClave = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(
                "otra-clave-distinta-de-la-configurada-123".getBytes(StandardCharsets.UTF_8), "HmacSHA256")));
        String[] invalidos = {
                firmado(encoder, EMISOR, Instant.now().minusSeconds(1), "admin"),
                firmado(encoder, "otro-emisor", Instant.now().plusSeconds(300), "admin"),
                firmado(otraClave, EMISOR, Instant.now().plusSeconds(300), "admin"),
                "no.es.un-jwt"
        };
        for (String token : invalidos) {
            mvc.perform(get("/api/sesion").header("Authorization", "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("WWW-Authenticate", containsString("Bearer")))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.mensaje").value("Inicia sesión para continuar."));
        }
        mvc.perform(get("/api/sesion")).andExpect(status().isUnauthorized());
    }

    @Test
    void elRolDelTokenDecideElPanel() throws Exception {
        mvc.perform(get("/api/sesion").header("Authorization", "Bearer " + vigente("barbero")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rol").value("barbero"));
        // Las reglas se aplican en el filtro, antes de buscar un controller.
        mvc.perform(get("/api/admin/accesos").header("Authorization", "Bearer " + vigente("barbero")))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(get("/api/barbero/citas").header("Authorization", "Bearer " + vigente("admin")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/accesos").header("Authorization", "Bearer " + vigente(null)))
                .andExpect(status().isForbidden());
    }
}
