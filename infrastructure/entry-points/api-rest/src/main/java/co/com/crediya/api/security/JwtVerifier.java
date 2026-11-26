package co.com.crediya.api.security;
import co.com.crediya.model.user.Role;
import co.com.crediya.model.usuario.AuthenticatedUser;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.http.HttpStatus;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
@Component
public class JwtVerifier {
    private final byte[] secret;
    private final ObjectMapper mapper = new ObjectMapper();
    public JwtVerifier(@Value("${jwt.secret}") String secret) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalArgumentException("JWT_SECRET debe tener al menos 32 bytes");
        this.secret=secret.getBytes(StandardCharsets.UTF_8);
    }
    public AuthenticatedUser verify(String authorization) {
        try {
            if(authorization==null || !authorization.startsWith("Bearer ")) throw invalid();
            String token=authorization.substring(7).trim();
            String[] parts=token.split("\\.",-1);
            if(parts.length!=3) throw invalid();
            Mac mac=Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(secret,"HmacSHA256"));
            if(!MessageDigest.isEqual(mac.doFinal((parts[0]+"."+parts[1]).getBytes(StandardCharsets.UTF_8)), Base64.getUrlDecoder().decode(parts[2]))) throw invalid();
            JsonNode header=mapper.readTree(Base64.getUrlDecoder().decode(parts[0]));
            JsonNode body=mapper.readTree(Base64.getUrlDecoder().decode(parts[1]));
            if(!"HS256".equals(header.path("alg").asText()) || !"JWT".equals(header.path("typ").asText())) throw invalid();
            if(!body.path("exp").isIntegralNumber() || body.path("exp").asLong()<=Instant.now().getEpochSecond()) throw invalid();
            String sub=body.path("sub").asText("");
            if(sub.isBlank()) throw invalid();
            return new AuthenticatedUser(sub,Role.valueOf(body.path("rol").asText()),body.path("doc").asText(""),authorization);
        } catch(Exception ex) { throw invalid(); }
    }
    private AuthException invalid() { return new AuthException(HttpStatus.UNAUTHORIZED,"Token ausente, inválido o expirado"); }
}
