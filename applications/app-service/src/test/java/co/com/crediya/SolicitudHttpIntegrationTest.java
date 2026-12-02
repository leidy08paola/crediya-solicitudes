package co.com.crediya;
import co.com.crediya.model.solicitud.*;
import co.com.crediya.model.solicitud.gateways.SolicitudRepository;
import co.com.crediya.model.tipoprestamo.TipoPrestamo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import static org.junit.jupiter.api.Assertions.*;
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:solicitudes_hu04;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driverClassName=org.h2.Driver", "spring.datasource.username=sa", "spring.datasource.password=",
        "spring.jpa.databasePlatform=org.hibernate.dialect.H2Dialect", "spring.sql.init.mode=always",
        "spring.sql.init.schema-locations=classpath:db/V1__schema.sql",
        "spring.sql.init.data-locations=classpath:db/V2__tipos_local.sql",
        "jwt.secret=integration-secret-012345678901234567890"})
class SolicitudHttpIntegrationTest {
    private static final String SECRET = "integration-secret-012345678901234567890";
    private static final AtomicInteger authStatus = new AtomicInteger(200);
    private static final HttpServer auth;
    static {
        try {
            auth = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            auth.createContext("/internal/usuarios/", exchange -> {
                byte[] body = "{\"correo_electronico\":\"ana@test.com\",\"nombres\":\"Ana\",\"apellidos\":\"López\",\"salario_base\":3500000}".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type","application/json;charset=UTF-8");
                exchange.sendResponseHeaders(authStatus.get(),body.length);
                exchange.getResponseBody().write(body); exchange.close();
            });
            auth.start();
        } catch (Exception ex) { throw new ExceptionInInitializerError(ex); }
    }
    @DynamicPropertySource static void authUrl(DynamicPropertyRegistry registry) {
        registry.add("services.auth-url", () -> "http://127.0.0.1:"+auth.getAddress().getPort());
    }
    @AfterAll static void stopAuth() { auth.stop(0); }
    @BeforeEach void reset() { authStatus.set(200); }
    @Value("${local.server.port}") private int port;
    @Autowired private SolicitudRepository repository;
    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper mapper = new ObjectMapper();
    private String token(String role,String document,long exp) throws Exception {
        String header = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding().encodeToString(mapper.writeValueAsBytes(Map.of("sub","ana@test.com","rol",role,"doc",document,"exp",exp)));
        Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
        return header+"."+payload+"."+Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal((header+"."+payload).getBytes(StandardCharsets.UTF_8)));
    }
    private String token(String role) throws Exception { return token(role,"100",Instant.now().getEpochSecond()+3600); }
    private HttpResponse<String> call(String method,String path,String body,String token) throws Exception {
        var builder=HttpRequest.newBuilder(URI.create("http://localhost:"+port+path)).header("Content-Type","application/json");
        if(token!=null) builder.header("Authorization","Bearer "+token);
        builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body));
        return client.send(builder.build(),HttpResponse.BodyHandlers.ofString());
    }
    private final String request = "{\"documento_identidad\":\"100\",\"monto\":5000000,\"plazo\":24,\"tipo_prestamo\":\"LIBRE_INVERSION\"}";
    private long count() { return repository.findByEstadoIn(List.of(EstadoSolicitud.PENDIENTE_REVISION),0,50).totalElements(); }
    @Test void creationOwnershipAndNoSaveOnMissingCustomerOrFailure() throws Exception {
        long before=count();
        assertEquals(401,call("POST","/api/v1/solicitud",request,null).statusCode());
        assertEquals(403,call("POST","/api/v1/solicitud",request,token("ASESOR")).statusCode());
        assertEquals(403,call("POST","/api/v1/solicitud",request.replace("100","999"),token("CLIENTE")).statusCode());
        assertEquals(400,call("POST","/api/v1/solicitud",request.replace("LIBRE_INVERSION","INEXISTENTE"),token("CLIENTE")).statusCode());
        authStatus.set(404);
        assertEquals(404,call("POST","/api/v1/solicitud",request,token("CLIENTE")).statusCode());
        authStatus.set(500);
        assertEquals(503,call("POST","/api/v1/solicitud",request,token("CLIENTE")).statusCode());
        assertEquals(before,count());
        authStatus.set(200);
        var created=call("POST","/api/v1/solicitud",request,token("CLIENTE"));
        assertEquals(201,created.statusCode(),created.body());
        assertEquals("PENDIENTE_REVISION",mapper.readTree(created.body()).path("estado_solicitud").asText());
        assertEquals("Ana López",mapper.readTree(created.body()).path("nombre").asText());
        assertEquals(before+1,count());
    }
    @Test void advisorListingFilterDebtAndInvalidTokens() throws Exception {
        repository.save(Solicitud.builder().documentoIdentidad("100").monto(new BigDecimal("1000")).plazo(10)
                .tipoPrestamo(TipoPrestamo.builder().id(1L).build()).estado(EstadoSolicitud.APROBADA)
                .email("ana@test.com").nombre("Ana López").salarioBase(new BigDecimal("3500000")).build());
        repository.save(Solicitud.builder().documentoIdentidad("100").monto(new BigDecimal("2000")).plazo(10)
                .tipoPrestamo(TipoPrestamo.builder().id(1L).build()).estado(EstadoSolicitud.RECHAZADA)
                .email("ana@test.com").nombre("Ana López").salarioBase(new BigDecimal("3500000")).build());
        assertEquals(403,call("GET","/api/v1/solicitud",null,token("CLIENTE")).statusCode());
        assertEquals(403,call("GET","/api/v1/solicitud",null,token("ADMIN")).statusCode());
        assertEquals(400,call("GET","/api/v1/solicitud?estado=APROBADA",null,token("ASESOR")).statusCode());
        assertEquals(400,call("GET","/api/v1/solicitud?size=51",null,token("ASESOR")).statusCode());
        var response=call("GET","/api/v1/solicitud?estado=RECHAZADA&page=0&size=1",null,token("ASESOR"));
        assertEquals(200,response.statusCode(),response.body());
        var row=mapper.readTree(response.body()).path("content").get(0);
        for(String field:List.of("monto","plazo","email","nombre","tipo_prestamo","tasa_interes","estado_solicitud","salario_base","deuda_total_mensual_solicitudes_aprobadas")) assertTrue(row.hasNonNull(field),field);
        assertEquals(0,CuotaCalculator.calcularCuota(new BigDecimal("1000"),new BigDecimal("0.015"),10)
                .compareTo(row.path("deuda_total_mensual_solicitudes_aprobadas").decimalValue()));
        assertEquals(401,call("GET","/api/v1/solicitud",null,"a.b.!").statusCode());
        assertEquals(401,call("GET","/api/v1/solicitud",null,token("ASESOR","100",Instant.now().getEpochSecond()-1)).statusCode());
    }
}
