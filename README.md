# CrediYa entrega HU 01 a HU 04

## Alcance de esta entrega

Implementación IMPERATIVA con Spring MVC, JPA y PostgreSQL. No usa WebFlux, Reactor ni R2DBC.

| Historia | Entrega |
|---|---|
| HU-01 | Registro de clientes con nombres/apellidos separados, campos obligatorios, correo único y salario entre 0 y 15000000; guardado transaccional. |
| HU-02 | Solicitud del propio CLIENTE, monto/plazo positivos, tipo existente, cliente validado y estado inicial PENDIENTE_REVISION. |
| HU-03 | Login por correo y clave, BCrypt, JWT, permisos por rol e intentos ilimitados. Sin recuperación de contraseña. |
| HU-04 | Bandeja paginada y filtrable exclusiva de ASESOR, tres estados de revisión y todos los campos solicitados, incluida deuda mensual de aprobadas. |

Los nombres históricos HU-5 (seguridad), HU-6 (paginación) y HU-7 (integración) no determinan el alcance funcional: seguridad y paginación son requisitos explícitos de HU-03/HU-04. Esta rama parte de una base anterior a esos commits y reconstruye únicamente lo necesario para HU-01 a HU-04. No se implementan decisiones de aprobación/rechazo, evaluación automática, notificaciones, reportes ni funcionalidades posteriores. No se aportaron criterios de aceptación de HU-05 a HU-07; no se les inventa una descripción.

La consulta pública GET /api/v1/usuarios/{documento} etiquetada HU-7 fue retirada. La integración técnica GET /internal/usuarios/{documento} sirve exclusivamente para validar/completar HU-02/HU-04; exige JWT y limita a CLIENTE a su documento. ADMIN y ASESOR pueden consultar clientes. El puerto del dominio evita dependencia del caso de uso con el transporte HTTP.

APROBADA se conserva en el modelo porque HU-04 exige calcular deuda de solicitudes aprobadas. No existe endpoint para aprobar. El indicador validacionAutomatica fue retirado.

## Arquitectura

HTTP → DTO/validación/seguridad → caso de uso → puerto del dominio → adaptador JPA o HTTP → PostgreSQL/AUTENTICACION.

`domain/model` define modelos y contratos; `domain/usecase` coordina negocio sin Spring; `infrastructure` implementa entradas y salidas; `applications/app-service` ensambla la aplicación. Las escrituras se ejecutan con transacciones JPA. La llamada entre servicios ocurre antes del guardado y no mantiene una transacción de base de datos abierta durante la red.

## Preparación y ejecución local

Requisitos: Java 25, Docker con motor iniciado (para PostgreSQL) y Gradle Wrapper del repositorio. Ambos servicios deben recibir el mismo JWT_SECRET de al menos 32 bytes UTF-8. No se entrega una clave JWT predeterminada.

1. Iniciar PostgreSQL desde cada repositorio: `docker compose up -d`.
2. Configurar `JAVA_HOME`, `JWT_SECRET` y `SPRING_PROFILES_ACTIVE=local` en cada terminal.
3. Arrancar cada aplicación con `.\gradlew.bat :app-service:bootRun`.

El perfil `local` ejecuta scripts SQL idempotentes para una base NUEVA. Hibernate valida el esquema y no lo modifica automáticamente. Los Compose usan volúmenes nuevos terminados en `hu04_data`; no borran volúmenes anteriores. Si los puertos 5432/5433 están ocupados por otro stack, detener ese stack o ajustar puertos y DB_URL.

Los scripts `db/V1__schema.sql` (y `db/V2__tipos_local.sql` en SOLICITUDES) son scripts explícitos de instalación, no un motor de migraciones. Fuera del perfil local, aplicarlos mediante el procedimiento de despliegue antes del arranque. No aplicar esta instalación sobre esquemas de HU-07 sin revisar sus diferencias; se recomienda una base separada para esta entrega.

## Verificación

`.\gradlew.bat test bootJar --offline --no-daemon --console=plain`

`--offline` requiere dependencias en caché; omitirlo en una primera instalación. JUnit Jupiter se configura explícitamente y Mockito carga su agente al arrancar la JVM. Los XML de resultados quedan en `*/build/test-results/test`. PIT se ejecuta solamente de forma explícita con `pitest -PmutationTesting=true`; se separó de las pruebas funcionales por el fallo observado de su agente en Java 25. No se afirma validación de mutación.

Las pruebas HTTP arrancan MVC y JPA reales con H2 en modo PostgreSQL. En SOLICITUDES un servidor HTTP controlado simula AUTENTICACION para verificar 200/404/500 y ausencia de guardado ante fallos. Esta evidencia no sustituye una prueba de aceptación con PostgreSQL real y ambos servicios desplegados.

## Contratos y reglas

- Registro: requiere nombres, apellidos, correo, salario, documento y contraseña. Documento y contraseña conectan HU-01 con identidad y login de HU-03. El alta pública crea CLIENTE; no recibe rol desde el cliente.
- La contraseña admite hasta 72 bytes UTF-8 por BCrypt. No se retorna ni registra en logs.
- Login: correo normalizado a minúsculas y sin espacios exteriores; credenciales incorrectas retornan 401. No hay contador ni bloqueo de intentos.
- JWT: firma HS256, algoritmo/tipo explícitos, rol conocido, sujeto no vacío y expiración obligatoria. Vencido, alterado o malformado retorna 401.
- Permisos: ADMIN/ASESOR registran usuarios; CLIENTE crea solicitudes propias; únicamente ASESOR consulta la bandeja.
- Cliente inexistente: 404 sin guardar. Error o timeout de AUTENTICACION: 503 sin guardar. Otros errores de validación: 400; rol/documento indebido: 403; duplicado: 409.
- Bandeja: PENDIENTE_REVISION, RECHAZADA y REVISION_MANUAL. APROBADA no es un filtro válido. Página desde 0 y tamaño de 1 a 50, con orden estable por id.
- La tasa se almacena como fracción mensual: 0.015 representa 1.5 % mensual. El plazo se interpreta en meses. La deuda suma cuotas de solicitudes APROBADAS; se consulta solo para los documentos de la página.
- Nombre en el listado incluye nombres y apellidos. Los datos personales se guardan como instantánea al crear la solicitud.
- Se genera o valida X-Correlation-ID, se devuelve en respuesta, se propaga hacia AUTENTICACION y se incluye en el contexto de logs.

## SOLICITUDES

Puerto 8081; base por defecto `jdbc:postgresql://localhost:5433/crediya_solicitudes`. Variables: DB_URL, DB_USER, DB_PASSWORD y CREDIYA_AUTH_URL (por defecto http://localhost:8080).

El perfil local instala el tipo LIBRE_INVERSION con tasa mensual 0.015. Endpoints: POST /api/v1/solicitud y GET /api/v1/solicitud. Ver `requests/hu02-hu04.http`.

El cliente HTTP tiene timeout de conexión de 3 segundos y de petición de 5 segundos. Se distingue cliente inexistente de dependencia no disponible. No se continúa con datos nulos cuando la validación remota falla.
