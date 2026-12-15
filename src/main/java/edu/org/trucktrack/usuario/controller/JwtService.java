package edu.org.trucktrack.usuario.controller;

import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import static java.nio.charset.StandardCharsets.UTF_8;

@Service
public class JwtService {
    private static final JsonMapper JSON = new JsonMapper();
    private static final Base64.Encoder URL = Base64.getUrlEncoder().withoutPadding();
    // El servidor fija el algoritmo y nunca acepta uno elegido por el cliente.
    private static final String HEADER = URL.encodeToString(
            JSON.writeValueAsBytes(Map.of("alg", "HS256", "typ", "JWT")));
    private final SecretKeySpec clave;

    public JwtService(@Value("${TRUCKTRACK_JWT_SECRET}") String secreto) {
        if (secreto.isBlank() || secreto.getBytes(UTF_8).length < 32)
            throw new IllegalArgumentException("TRUCKTRACK_JWT_SECRET requiere al menos 32 bytes");
        clave = new SecretKeySpec(secreto.getBytes(UTF_8), "HmacSHA256");
    }

    public String emitir(String usuario) {
        return emitir(usuario, Instant.now());
    }

    String emitir(String usuario, Instant ahora) {
        var claims = Map.of("sub", usuario, "iat", ahora.getEpochSecond(),
                "exp", ahora.plusSeconds(1800).getEpochSecond(), "iss", "truck-track");
        String datos = HEADER + "." + URL.encodeToString(JSON.writeValueAsBytes(claims));
        return datos + "." + firma(datos);
    }

    String validar(String token) {
        String[] partes = token.split("[.]", -1);
        if (partes.length != 3 || !HEADER.equals(partes[0])) return null;
        String esperada = firma(partes[0] + "." + partes[1]);
        if (!MessageDigest.isEqual(esperada.getBytes(UTF_8), partes[2].getBytes(UTF_8))) return null;
        // Solo se interpreta el contenido después de comprobar la firma.
        var claims = JSON.readTree(Base64.getUrlDecoder().decode(partes[1]));
        if (!"truck-track".equals(claims.path("iss").asString())
                || claims.path("exp").asLong(0) <= Instant.now().getEpochSecond()) return null;
        return claims.path("sub").asString();
    }

    private String firma(String datos) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(clave);
            return URL.encodeToString(mac.doFinal(datos.getBytes(UTF_8)));
        } catch (java.security.GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
