package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.response.ErroResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.github.fernando_mariani.TechFixOrg.dto.LoginDTO;
import io.github.fernando_mariani.TechFixOrg.response.LoginResponse;
import io.github.fernando_mariani.TechFixOrg.service.AuthService;
import io.github.fernando_mariani.TechFixOrg.service.TokenBlacklistService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticação", description = "Emissão e revogação de tokens de acesso.")
@ApiResponse(responseCode = "429", description = "Limite de requisições excedido. Aguarde o tempo informado em Retry-After.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)),
        headers = @Header(name = "Retry-After", description = "Segundos até uma nova tentativa.", schema = @Schema(type = "integer", format = "int64")))
@ApiResponse(responseCode = "500", description = "Falha interna ao processar a requisição.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService service;
    private final TokenBlacklistService tokenBlacklistService;

    @Operation(
        summary = "Entrar",
        description = "Autentica uma conta verificada por e-mail e senha. O JWT expira em três dias e deve ser enviado como "
                + "Authorization: Bearer <token> nas rotas protegidas. Aplica limites por IP e por combinação de e-mail "
                + "e IP.",
        responses = {
            @ApiResponse(responseCode = "200", description = "JWT emitido.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "JSON inválido, campos ausentes ou senha acima de 72 bytes em UTF-8.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "401", description = "E-mail ou senha incorretos.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "403", description = "Credenciais válidas de uma conta ainda não verificada.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "415", description = "Tipo de conteúdo incompatível com o corpo JSON.",
                    content = @Content),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginDTO dto, HttpServletRequest request) {
        return ResponseEntity.ok(service.login(dto, request.getRemoteAddr()));
    }

    @Operation(
        summary = "Sair",
        description = "Revoga o JWT apresentado nesta requisição até o fim da sua validade. Outros tokens da mesma conta "
                + "continuam independentes.",
        security = @SecurityRequirement(name = "bearerAuth"),
        responses = {
            @ApiResponse(responseCode = "204", description = "Token revogado.",
                    content = @Content),
            @ApiResponse(responseCode = "401", description = "JWT ausente, inválido, expirado, revogado ou associado a uma conta sem acesso.",
                    content = @Content, headers = @Header(name = "WWW-Authenticate", description = "Desafio Bearer e detalhes do erro de autenticação, quando disponíveis.", schema = @Schema(type = "string")))
        })
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        tokenBlacklistService.revogar(jwt);
        return ResponseEntity.noContent().build();
    }
}
