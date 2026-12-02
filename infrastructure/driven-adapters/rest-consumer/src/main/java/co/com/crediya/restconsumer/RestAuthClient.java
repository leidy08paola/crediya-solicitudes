package co.com.crediya.restconsumer;
import co.com.crediya.model.usuario.UsuarioInfo;
import co.com.crediya.model.usuario.gateways.UsuarioGateway;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import co.com.crediya.model.usuario.exception.UsuarioServiceException;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import lombok.extern.slf4j.Slf4j;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.net.http.*;
import java.time.Duration;
import java.util.Optional;
@Slf4j
@Component
public class RestAuthClient implements UsuarioGateway {
    private final String authUrl;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    public RestAuthClient(@Value("${services.auth-url:http://localhost:8080}") String authUrl) { this.authUrl = authUrl; }
    @Override
    public Optional<UsuarioInfo> obtenerPorDocumento(String documento, String authorization) {
        try {
            String segment = URLEncoder.encode(documento, StandardCharsets.UTF_8).replace("+", "%20");
            HttpRequest request = HttpRequest.newBuilder(URI.create(authUrl + "/internal/usuarios/" + segment))
                    .timeout(Duration.ofSeconds(5)).header("Authorization", authorization)
                    .header("X-Correlation-ID", java.util.Objects.toString(MDC.get("correlationId"), java.util.UUID.randomUUID().toString())).GET().build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404) return Optional.empty();
            if (response.statusCode() != 200) throw unavailable(null);
            JsonNode json = objectMapper.readTree(response.body());
            if (json == null || !json.path("salario_base").isNumber()
                    || !json.path("correo_electronico").isTextual() || !json.path("nombres").isTextual()) throw unavailable(null);
            String name = (json.path("nombres").asText("") + " " + json.path("apellidos").asText("")).trim();
            return Optional.of(new UsuarioInfo(json.path("correo_electronico").asText(), name, json.path("salario_base").decimalValue()));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt(); throw unavailable(ex);
        } catch (UsuarioServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            throw unavailable(ex);
        }
    }
    private UsuarioServiceException unavailable(Throwable cause) {
        log.warn("No se pudo validar el cliente en AUTENTICACION");
        return new UsuarioServiceException("No se pudo validar el cliente en AUTENTICACION", cause);
    }
}
