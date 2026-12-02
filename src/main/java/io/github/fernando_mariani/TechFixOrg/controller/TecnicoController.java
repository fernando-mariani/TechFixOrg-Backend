package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.response.ErroResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.github.fernando_mariani.TechFixOrg.dto.CriarTecnicoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.response.TecnicoResponse;
import io.github.fernando_mariani.TechFixOrg.service.TecnicoService;
import io.github.fernando_mariani.TechFixOrg.service.TokenTecnicoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

@Tag(name = "Técnicos", description = "Consulta de perfil técnico e cadastro por convite de uso único.")
@ApiResponse(responseCode = "429", description = "Limite de requisições excedido. Aguarde o tempo informado em Retry-After.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)),
        headers = @Header(name = "Retry-After", description = "Segundos até uma nova tentativa.", schema = @Schema(type = "integer", format = "int64")))
@ApiResponse(responseCode = "500", description = "Falha interna ao processar a requisição.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
@RestController
@RequestMapping("/tecnico")
@RequiredArgsConstructor
public class TecnicoController {

    private static final String FORMULARIO = carregarFormulario();
    private static final String OPCOES = Arrays.stream(Categoria.values())
            .map(categoria -> """
                    <label>
                        <input type="checkbox" name="categorias" value="%s">
                        <span>%s</span>
                    </label>
                    """.formatted(categoria.name(), categoria.name()))
            .collect(Collectors.joining());

    private final TecnicoService service;
    private final TokenTecnicoService tokenTecnicoService;

    @Operation(
        summary = "Consultar meu perfil técnico",
        description = "Retorna nome, e-mail e categorias do cadastro técnico vinculado à conta autenticada. Acesso restrito "
                + "a TECNICO.",
        security = @SecurityRequirement(name = "bearerAuth"),
        responses = {
            @ApiResponse(responseCode = "200", description = "Perfil técnico encontrado.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "401", description = "JWT ausente, inválido, expirado, revogado ou associado a uma conta sem acesso.",
                    content = @Content, headers = @Header(name = "WWW-Authenticate", description = "Desafio Bearer e detalhes do erro de autenticação, quando disponíveis.", schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "403", description = "O perfil autenticado precisa ser TECNICO.",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "A conta autenticada ainda não tem cadastro de técnico.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @GetMapping("/me")
    public TecnicoResponse buscarMeuPerfil(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return service.buscarPorUsuarioId(UUID.fromString(jwt.getSubject()));
    }

    @Operation(
        summary = "Abrir formulário de cadastro técnico",
        description = "Valida o convite associado à conta e exibe a página HTML para selecionar categorias. Abrir a página "
                + "não consome o convite.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Formulário HTML de cadastro.",
                    content = @Content(mediaType = "text/html", schema = @Schema(type = "string")),
                    headers = {@Header(name = "Cache-Control", description = "Página não armazenável pelo navegador ou por intermediários (no-store).", schema = @Schema(type = "string")),
                    @Header(name = "Referrer-Policy", description = "O navegador não deve enviar a URL do convite ou da confirmação (no-referrer).", schema = @Schema(type = "string"))}),
            @ApiResponse(responseCode = "400", description = "Parâmetro ausente, UUID inválido ou convite inválido, expirado ou utilizado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não inclui text/html.",
                    content = @Content)
        })
    @GetMapping(value = "/params", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> exibirFormulario(@Parameter(description = "UUID da conta indicado no convite.") @RequestParam("id") UUID usuarioId,
                                                    @Parameter(description = "Token de uso único recebido no convite.") @RequestParam("token") String token,
                                                    HttpServletRequest request) {
        if (!tokenTecnicoService.verificarToken(token, usuarioId)) {
            throw new AcaoInvalida("Convite inválido, expirado ou já utilizado.");
        }

        String acao = UriComponentsBuilder.fromPath(request.getContextPath())
                .path("/tecnico")
                .queryParam("id", "{id}")
                .queryParam("token", "{token}")
                .encode()
                .buildAndExpand(usuarioId, token)
                .toUriString();
        String pagina = FORMULARIO.replace("{{categorias}}", OPCOES)
                .replace("{{acao}}", HtmlUtils.htmlEscape(acao));

        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer")
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .body(pagina);
    }

    @Operation(
        summary = "Concluir cadastro técnico",
        description = "Consome o convite vinculado ao usuário e cria o cadastro com as categorias selecionadas. Exige pelo "
                + "menos uma categoria e elimina seleções repetidas. O envio em JSON retorna 201 sem corpo. O envio como "
                + "formulário retorna 201 com página HTML.",
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = {
            @Content(mediaType = "application/json", schema = @Schema(implementation = CriarTecnicoDTO.class)),
            @Content(mediaType = "application/x-www-form-urlencoded",
                    schema = @Schema(implementation = CriarTecnicoDTO.class))
        }),
        responses = {
            @ApiResponse(responseCode = "201", description = "Cadastro criado. O formulário retorna HTML e o JSON retorna sem corpo.",
                    content = @Content(mediaType = "text/html", schema = @Schema(type = "string"))),
            @ApiResponse(responseCode = "400", description = "Parâmetros ausentes, UUID inválido, dados inválidos ou convite inválido, expirado ou usado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O formulário exige um cabeçalho Accept compatível com text/html.",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "A conta já tem cadastro de técnico.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "415", description = "Envie JSON ou formulário URL-encoded.",
                    content = @Content)
        })
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> criarComJson(@Parameter(description = "UUID da conta indicado no convite.") @RequestParam("id") UUID usuarioId,
                                             @Parameter(description = "Token de uso único recebido no convite.") @RequestParam("token") String token,
                                             @Valid @RequestBody CriarTecnicoDTO dto) {
        service.criar(usuarioId, token, dto);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @Operation(
        summary = "Concluir cadastro técnico",
        description = "Consome o convite e cadastra as categorias selecionadas, sem repetições. "
                + "Envie pelo menos uma categoria. /tecnico aceita JSON (201 sem corpo) ou formulário "
                + "URL-encoded (201 com HTML). /tecnico/params aceita o formulário e retorna HTML.",
        parameters = {
            @Parameter(name = "id", in = ParameterIn.QUERY, required = true,
                    description = "UUID da conta indicado no convite.", schema = @Schema(type = "string", format = "uuid")),
            @Parameter(name = "token", in = ParameterIn.QUERY, required = true,
                    description = "Token de uso único recebido no convite.", schema = @Schema(type = "string"))
        },
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/x-www-form-urlencoded",
                schema = @Schema(implementation = CriarTecnicoDTO.class))),
        responses = {
            @ApiResponse(responseCode = "201", description = "Cadastro criado. O formulário retorna HTML e o JSON retorna sem corpo.",
                    content = @Content(mediaType = "text/html", schema = @Schema(type = "string")),
                    headers = {@Header(name = "Cache-Control", description = "Página não armazenável pelo navegador ou por intermediários (no-store).", schema = @Schema(type = "string")),
                    @Header(name = "Referrer-Policy", description = "O navegador não deve enviar a URL do convite ou da confirmação (no-referrer).", schema = @Schema(type = "string"))}),
            @ApiResponse(responseCode = "400", description = "Parâmetros ausentes, UUID inválido, formulário inválido ou convite inválido, expirado ou usado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O formulário exige um cabeçalho Accept compatível com text/html.",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "A conta já tem cadastro de técnico.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "415", description = "Envie formulário URL-encoded em /tecnico/params. "
                    + "Em /tecnico, envie JSON ou formulário URL-encoded.",
                    content = @Content)
        })
    @PostMapping(value = {"", "/params"}, consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> criar(@Parameter(hidden = true) @RequestParam("id") UUID usuarioId,
                                        @Parameter(hidden = true) @RequestParam("token") String token,
                                        @Parameter(hidden = true) @Valid @ModelAttribute CriarTecnicoDTO dto) {
        service.criar(usuarioId, token, dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer")
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .body("""
                        <!doctype html>
                        <html lang="pt-BR"><head><meta charset="UTF-8"><title>Cadastro concluído</title></head>
                        <body><main><h1>Cadastro de técnico concluído</h1></main></body>
                        </html>
                        """);
    }

    private static String carregarFormulario() {
        var recurso = new ClassPathResource("templates/cadastro-tecnico.html");
        try {
            return recurso.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Não foi possível carregar o formulário de técnico.", exception);
        }
    }
}
