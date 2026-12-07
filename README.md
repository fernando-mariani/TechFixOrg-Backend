<div align="center">
  <h1>TechFixOrg</h1>
  <p><strong>API REST para gestão de pedidos de assistência técnica</strong></p>
  <p><code>Java 21</code> · <code>Spring Boot 4.0.9</code> · <code>PostgreSQL 16.3</code> · <code>Docker Compose</code></p>
  <p><a href="#funcionalidades">Funcionalidades</a> · <a href="#execução-local">Execução local</a> · <a href="#api">API</a> · <a href="#segurança">Segurança</a> · <a href="#testes">Testes</a></p>
</div>

<hr>

O TechFixOrg acompanha pedidos de assistência técnica desde o recebimento até a conclusão. A API reúne cadastro de usuários, atribuição de técnicos, confirmação pelo cliente e notificações por e-mail. O Google Forms pode enviar pedidos diretamente para a integração.

## Funcionalidades

- **Pedidos** — cadastro, consulta por ID, busca paginada com filtros, edição e exclusão conforme as permissões da operação. O pedido registra dados do cliente, origem, categoria, técnico e preço.
- **Triagem e atribuição** — administradores e gerentes podem listar técnicos e atribuir pedidos. As categorias disponíveis são hardware, software, rede e outros.
- **Confirmação e notificações** — o cliente recebe um link para confirmar o pedido. A confirmação libera o atendimento e aciona a notificação ao técnico. O cliente também recebe um aviso quando o pedido fica pronto.
- **Cadastro e acesso** — o usuário cria sua conta e passa pela verificação administrativa antes do login. O administrador pode verificar contas e alterar perfis.
- **Convite de técnicos** — o técnico recebe um link por e-mail para concluir o cadastro e informar suas especialidades. Depois, pode consultar seu perfil e seus pedidos pendentes.

<details>
<summary><strong>Etapas de um pedido</strong></summary>

| Status | Etapa |
| --- | --- |
| `AGUARDANDO_VERIFICACAO` | Pedido recebido e aguardando triagem. |
| `AGUARDANDO_CONFIRMACAO` | Pedido atribuído e aguardando confirmação do cliente. |
| `PENDENTE` | Pedido confirmado e disponível para atendimento. |
| `PRONTO` | Atendimento concluído. |

</details>

## Tecnologias e estrutura

| Área | Tecnologias |
| --- | --- |
| API e validação | Java 21, Spring Boot 4.0.9, Spring MVC e Jakarta Bean Validation |
| Autenticação | Spring Security, OAuth2 Resource Server, JWT e BCrypt |
| Persistência | PostgreSQL 16.3, Spring Data JPA e Hibernate |
| Integrações | Google Forms via HTTP e Spring Mail via SMTP do Gmail com STARTTLS |
| Build e mapeamento | Maven Wrapper, MapStruct e Lombok |
| Documentação e testes | Springdoc OpenAPI, Swagger UI, JUnit, Mockito e MockMvc |
| Contêineres | Docker, Docker Compose e pgAdmin |

O backend separa entrada HTTP em `controller`, regras de negócio em `service` e persistência em `repository` e `entity`. Os pacotes `dto`, `response` e `mapper` definem e convertem os dados que entram e saem da API. As páginas HTML de confirmação e cadastro fazem parte dos fluxos iniciados por e-mail.

## Execução local

Com Docker e Docker Compose disponíveis, crie um `.env` na raiz do repositório. Substitua os valores de exemplo pelas suas credenciais. O `JWT_SECRET` deve ser aleatório e conter pelo menos 32 bytes em UTF-8.

```dotenv
GMAIL_USERNAME=seu_email@gmail.com
GMAIL_PASSWORD=sua_senha_de_app
JWT_SECRET=substitua_por_um_segredo_aleatorio_de_pelo_menos_32_bytes
FORMS_API_KEY=substitua_por_uma_chave_aleatoria
URL_API_BASE=http://localhost:8080
ADMIN_EMAIL=admin@example.com
ADMIN_PASSWORD=substitua_por_uma_senha_forte
```

`URL_API_BASE` é o endereço usado nos links enviados por e-mail. Se os destinatários estiverem fora da sua máquina, configure uma URL HTTPS acessível a eles. O `.env` está no `.gitignore`. Se você usa variáveis definidas na IDE, disponibilize-as também no terminal ou indique o arquivo com `docker compose --env-file caminho/para/.env up --build -d`.

```bash
docker compose config --quiet
docker compose up --build -d
```

| Serviço | Endereço local |
| --- | --- |
| API | `http://localhost:8080` |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` |
| pgAdmin | `http://localhost:15432` |
| PostgreSQL | `localhost:5432` |

O Compose prepara o banco `techfix` com [postgresql-commands.txt](postgresql-commands.txt) na criação do volume. No pgAdmin, cadastre a conexão usando `techfixdb` como host e `5432` como porta. As credenciais do banco podem ser definidas com `POSTGRES_USER` e `POSTGRES_PASSWORD`. O login do pgAdmin usa `PGADMIN_DEFAULT_EMAIL` e `PGADMIN_DEFAULT_PASSWORD`.

<details>
<summary><strong>Executar a API com Maven</strong></summary>

Com Java 21 e PostgreSQL disponíveis, aplique [postgresql-commands.txt](postgresql-commands.txt) a um banco vazio. A aplicação valida o esquema na inicialização. Defina no terminal as variáveis da aplicação, incluindo `URL_API_BASE`, e configure `DB_URL`, `DB_USERNAME` e `DB_PASSWORD` para o banco preparado.

```bash
./mvnw spring-boot:run
```

No Windows, use `./mvnw.cmd spring-boot:run`.

</details>

## API

| Rota | Operação |
| --- | --- |
| `POST /usuarios` | Cadastrar usuário |
| `POST /auth/login` · `POST /auth/logout` | Emitir e revogar o token de acesso |
| `GET /usuarios/me` | Consultar o usuário autenticado |
| `POST /pedidos` · `GET /pedidos/busca` | Criar e pesquisar pedidos |
| `GET /pedidos/{id}` | Consultar um pedido |
| `GET /tecnico/me` · `GET /pedidos/meus` | Consultar perfil e pedidos pendentes do técnico autenticado |
| `GET /gerente/tecnicos` · `PATCH /gerente/pedido/atribuir/{id}` | Listar técnicos e atribuir um pedido |
| `PATCH /admin/usuarios/{id}/verificar` · `PATCH /admin/usuarios/{id}/role` | Verificar conta e alterar perfil |
| `GET` e `POST /confirmacao-pedido/confirmar` | Abrir o formulário e confirmar o pedido com token |
| `POST /integracoes/forms` | Receber pedidos do Google Forms com o cabeçalho `X-Integration-Key` |

Envie `Authorization: Bearer <token>` nas rotas protegidas. O Swagger UI reúne os contratos das rotas, os campos, os filtros e os códigos HTTP.

## Segurança

Os controles abaixo ajudam a avaliar a aplicação em um pentest autorizado. Cada um cobre um risco específico.

| Risco avaliado | Controle implementado |
| --- | --- |
| Força bruta e abuso de requisições | Limite geral de 600 requisições por minuto por IP e limite de 5 tentativas de login por combinação de e-mail e IP em 15 minutos. Bloqueios retornam `429` com `Retry-After`. |
| Exposição de senhas armazenadas e reutilização de JWT após logout | Senhas armazenadas com BCrypt. JWTs assinados com HS256 têm validade de três dias. O logout registra a revogação no PostgreSQL até a expiração do token. |
| Acesso indevido e elevação de privilégios | O Spring Security restringe rotas por perfil (`USER`, `TECNICO`, `GERENTE`, `ADMIN`). A autenticação JWT consulta o usuário no banco, e a listagem de pedidos do técnico usa a identidade autenticada como filtro. |
| Reutilização de links de confirmação | Tokens de convite e confirmação são gerados com `SecureRandom`, armazenados como hash e vinculados ao usuário ou pedido. Expiram em cinco dias e registram o uso. |
| Entrada malformada e manipulação de campos | DTOs delimitam os campos recebidos. A aplicação usa Bean Validation e regras de negócio. As consultas da aplicação usam Spring Data JPA e critérios do Hibernate. |
| Injeção de HTML em notificações | O serviço de e-mail aplica escape aos campos dinâmicos antes de inseri-los nos modelos HTML. |
| Envio indevido pela integração | O endpoint do Google Forms exige `X-Integration-Key` e compara a chave recebida com a configurada usando `MessageDigest.isEqual`. |

<details>
<summary><strong>Limites dos controles e configuração de produção</strong></summary>

- O rate limiting é local à instância. Em múltiplas réplicas, concentre os limites em um gateway ou use armazenamento compartilhado. Atrás de proxy, configure a identificação de IP a partir de encaminhamento confiável. Consulte [a documentação de rate limiting](docs/rate-limit.md).
- A API usa autenticação Bearer sem sessão e está com o filtro CSRF desativado. Qualquer adoção de autenticação por cookie exige reavaliar esse controle.
- O Compose serve ao desenvolvimento local e publica as portas do banco e do pgAdmin. Antes de publicar a aplicação, use HTTPS, mantenha banco e pgAdmin em rede privada e troque todas as credenciais padrão. Restrinja o Swagger UI e o documento OpenAPI conforme a política do ambiente.
- A tabela descreve controles observados no código. Uma avaliação formal também deve verificar autorização por objeto, rotas públicas, infraestrutura e configuração de implantação.

</details>

## Testes

A suíte inclui testes de controladores e serviços, validação de DTOs, mapeamento, documentação OpenAPI, autenticação JWT, revogação e rate limiting.

```bash
./mvnw test
```

No Windows, use `./mvnw.cmd test`.
