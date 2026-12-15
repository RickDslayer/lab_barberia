package com.barberiaroyal.barberia.service;

import java.time.Clock;
import java.time.Instant;

import com.barberiaroyal.barberia.entity.Perfiles;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Emite el JWT firmado con HS256 después de un inicio de sesión válido.
 * El token no lleva la contraseña: solo la identidad (sub = correo) y los datos del perfil.
 */
@Service
public class JwtService {

    /** expiresIn en segundos, no una fecha. La respuesta nunca contiene la clave de firma. */
    public record Token(String accessToken, String tokenType, long expiresIn) {}

    private final JwtEncoder encoder;
    private final Clock reloj;
    private final String emisor;
    private final long vigencia;

    public JwtService(JwtEncoder encoder, Clock reloj,
                      @Value("${barberia.jwt.issuer}") String emisor,
                      @Value("${barberia.jwt.ttl-seconds}") long vigencia) {
        if (vigencia < 1 || vigencia > 3600) {
            throw new IllegalArgumentException("barberia.jwt.ttl-seconds debe estar entre 1 y 3600 segundos.");
        }
        this.encoder = encoder;
        this.reloj = reloj;
        this.emisor = emisor;
        this.vigencia = vigencia;
    }

    // El perfil viene de SesionService, que ya comprobó la contraseña: nunca de un dato sin verificar.
    public Token emitir(Perfiles perfil) {
        Instant ahora = reloj.instant();
        JwtClaimsSet.Builder reclamos = JwtClaimsSet.builder()
                .issuer(emisor)
                .subject(perfil.getUsuario().getCorreo())
                .issuedAt(ahora)
                .expiresAt(ahora.plusSeconds(vigencia))
                .claim("usuarioId", perfil.getId())
                .claim("rol", perfil.getRol())
                .claim("nombre", perfil.nombreVisible());
        if (perfil.getBarbero() != null) {
            reclamos.claim("barberoId", perfil.getBarbero().getId());
        }
        JwsHeader cabecera = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
        String token = encoder.encode(JwtEncoderParameters.from(cabecera, reclamos.build())).getTokenValue();
        return new Token(token, "Bearer", vigencia);
    }
}
