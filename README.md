<div align="center">
  <h1>TechFixOrg</h1>
  <p><strong>REST API for managing technical support requests</strong></p>
  <p><code>Java 21</code> · <code>Spring Boot 4.0.9</code> · <code>PostgreSQL 16.3</code> · <code>Docker Compose</code></p>
  <p><a href="#features">Features</a> · <a href="#running-locally">Running locally</a> · <a href="#api">API</a> · <a href="#security">Security</a> · <a href="#tests">Tests</a></p>
</div>

<hr>

TechFixOrg tracks technical support requests from submission to completion. The API handles user registration, technician assignment, customer confirmation, and email notifications. Google Forms can submit requests directly through the integration.

## Features

- **Requests** can be created, retrieved by ID, searched with filters and pagination, updated, or deleted, subject to the permissions for each operation. Each request records customer details, source, category, assigned technician, and price.
- **Triage and assignment** allow administrators and managers to list technicians and assign requests. The available categories are hardware, software, network, and other.
- **Confirmation and notifications** begin with an email link that the customer uses to confirm the request. Once confirmed, the technician is notified and can start work. The customer receives another notification when the work is complete.
- **Registration and access** require users to create an account and have it verified by an administrator before signing in. Administrators can verify accounts and change user roles.
- **Technician invitations** include an email link that technicians use to complete registration and specify their specialties. They can then view their profile and pending requests.

<details>
<summary><strong>Request lifecycle</strong></summary>

| Status | Stage |
| --- | --- |
| `AGUARDANDO_VERIFICACAO` | The request has been received and is awaiting triage. |
| `AGUARDANDO_CONFIRMACAO` | The request has been assigned and is awaiting customer confirmation. |
| `PENDENTE` | The request has been confirmed and is ready for the technician to work on. |
| `PRONTO` | The work is complete. |

</details>

## Technology and architecture

| Area | Technologies |
| --- | --- |
| API and validation | Java 21, Spring Boot 4.0.9, Spring MVC, and Jakarta Bean Validation |
| Authentication | Spring Security, OAuth2 Resource Server, JWT, and BCrypt |
| Persistence | PostgreSQL 16.3, Spring Data JPA, and Hibernate |
| Integrations | Google Forms over HTTP and Spring Mail over Gmail SMTP with STARTTLS |
| Build and mapping | Maven Wrapper, MapStruct, and Lombok |
| Documentation and testing | Springdoc OpenAPI, Swagger UI, JUnit, Mockito, and MockMvc |
| Containers | Docker, Docker Compose, and pgAdmin |

The backend handles HTTP requests in `controller`, business rules in `service`, and persistence in `repository` and `entity`. The `dto`, `response`, and `mapper` packages define and transform the data flowing into and out of the API. The confirmation and registration flows use HTML pages accessed through email links.

## Running locally

With Docker and Docker Compose installed, create a `.env` file in the repository root. Replace the example values with your own credentials. The `JWT_SECRET` must be random and at least 32 bytes long when encoded as UTF-8.

```dotenv
GMAIL_USERNAME=your_email@gmail.com
GMAIL_PASSWORD=your_app_password
JWT_SECRET=replace_with_a_random_secret_of_at_least_32_bytes
FORMS_API_KEY=replace_with_a_random_key
URL_API_BASE=http://localhost:8080
ADMIN_EMAIL=admin@example.com
ADMIN_PASSWORD=replace_with_a_strong_password
```

`URL_API_BASE` is the base address for links sent by email. If recipients will open those links from another machine, configure an HTTPS URL they can reach. The `.gitignore` file excludes `.env`. If you define variables in your IDE, also make them available in your terminal or specify the file with `docker compose --env-file path/to/.env up --build -d`.

```bash
docker compose config --quiet
docker compose up --build -d
```

| Service | Local address |
| --- | --- |
| API | `http://localhost:8080` |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` |
| pgAdmin | `http://localhost:15432` |
| PostgreSQL | `localhost:5432` |

Docker Compose initializes the `techfix` database using [postgresql-commands.txt](postgresql-commands.txt) when it creates the volume. In pgAdmin, register the connection using `techfixdb` as the host and `5432` as the port. Set the database credentials with `POSTGRES_USER` and `POSTGRES_PASSWORD`. The pgAdmin login uses `PGADMIN_DEFAULT_EMAIL` and `PGADMIN_DEFAULT_PASSWORD`.

<details>
<summary><strong>Running the API with Maven</strong></summary>

With Java 21 and PostgreSQL available, apply [postgresql-commands.txt](postgresql-commands.txt) to an empty database. The application validates the schema at startup. Set the application environment variables in your terminal, including `URL_API_BASE`, and configure `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` for the database you initialized.

```bash
./mvnw spring-boot:run
```

On Windows, use `./mvnw.cmd spring-boot:run`.

</details>

## API

| Endpoint | Operation |
| --- | --- |
| `POST /usuarios` | Register a user |
| `POST /auth/login` · `POST /auth/logout` | Issue and revoke an access token |
| `GET /usuarios/me` | Retrieve the authenticated user |
| `POST /pedidos` · `GET /pedidos/busca` | Create and search for requests |
| `GET /pedidos/{id}` | Retrieve a request |
| `GET /tecnico/me` · `GET /pedidos/meus` | Retrieve the authenticated technician's profile and pending requests |
| `GET /gerente/tecnicos` · `PATCH /gerente/pedido/atribuir/{id}` | List technicians and assign a request |
| `PATCH /admin/usuarios/{id}/verificar` · `PATCH /admin/usuarios/{id}/role` | Verify an account and change its role |
| `GET` and `POST /confirmacao-pedido/confirmar` | Open the form and confirm the request with a token |
| `POST /integracoes/forms` | Receive requests from Google Forms using the `X-Integration-Key` header |

Send `Authorization: Bearer <token>` when calling protected endpoints. Swagger UI documents the endpoint contracts, fields, filters, and HTTP status codes.

## Security

The following controls can help assess the application during an authorized penetration test. Each addresses a specific risk.

| Risk | Implemented control |
| --- | --- |
| Brute force and request abuse | A general limit of 600 requests per minute per IP address and a limit of 5 login attempts per email and IP address combination within 15 minutes. Rate-limited requests receive `429` with `Retry-After`. |
| Exposure of stored passwords and JWT reuse after logout | Passwords are hashed with BCrypt. JWTs signed with HS256 are valid for three days. Logging out records the revocation in PostgreSQL until the token expires. |
| Unauthorized access and privilege escalation | Spring Security restricts endpoints by role (`USER`, `TECNICO`, `GERENTE`, `ADMIN`). JWT authentication looks up the user in the database, and the technician's request list is filtered by the authenticated identity. |
| Reuse of confirmation links | The application generates invitation and confirmation tokens with `SecureRandom`, stores them as hashes, and associates them with a user or request. Tokens expire after five days, and the application records when they are used. |
| Malformed input and field tampering | DTOs define the accepted fields. The application uses Bean Validation and business rules. Queries use Spring Data JPA and Hibernate criteria. |
| HTML injection in notifications | The email service escapes dynamic fields before inserting them into HTML templates. |
| Unauthorized submissions through the integration | The Google Forms endpoint requires `X-Integration-Key` and compares the submitted key with the configured key using `MessageDigest.isEqual`. |

<details>
<summary><strong>Control limitations and production configuration</strong></summary>

- Rate limits apply per instance. When running multiple replicas, enforce the limits at a gateway or use shared storage. Behind a proxy, configure client IP detection using trusted forwarding information. See the [rate limiting documentation](docs/rate-limit.md).
- The API uses stateless bearer authentication and disables the CSRF filter. Reassess this control if you adopt cookie-based authentication.
- The Docker Compose setup is intended for local development and publishes the database and pgAdmin ports. Before deploying the application, use HTTPS, keep the database and pgAdmin on a private network, and replace all default credentials. Restrict access to Swagger UI and the OpenAPI document according to the environment's policy.
- The table describes controls implemented in the code. A formal assessment should also review object-level authorization, public endpoints, infrastructure, and deployment configuration.

</details>

## Tests

The test suite covers controllers and services, DTO validation, mapping, OpenAPI documentation, JWT authentication, token revocation, and rate limiting.

```bash
./mvnw test
```

On Windows, use `./mvnw.cmd test`.
