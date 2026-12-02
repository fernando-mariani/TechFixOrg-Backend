package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.response.ErroResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.github.fernando_mariani.TechFixOrg.service.ConfirmacaoPedidoService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Confirmação pelo cliente", description = "Página pública e confirmação do pedido por link enviado por e-mail.")
@ApiResponse(responseCode = "429", description = "Limite de requisições excedido. Aguarde o tempo informado em Retry-After.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)),
        headers = @Header(name = "Retry-After", description = "Segundos até uma nova tentativa.", schema = @Schema(type = "integer", format = "int64")))
@ApiResponse(responseCode = "500", description = "Falha interna ao processar a requisição.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
@RestController
@RequestMapping("/confirmacao-pedido")
@RequiredArgsConstructor
public class ConfirmacaoPedidoController {

    private final ConfirmacaoPedidoService service;

    @Operation(
        summary = "Abrir página de confirmação",
        description = "Exibe um formulário HTML com os parâmetros recebidos no link. A validação do token e a confirmação "
                + "ocorrem no envio do formulário.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Página HTML com botão de confirmação.",
                    content = @Content(mediaType = "text/html", schema = @Schema(type = "string")),
                    headers = {@Header(name = "Cache-Control", description = "Página não armazenável pelo navegador ou por intermediários (no-store).", schema = @Schema(type = "string")),
                    @Header(name = "Referrer-Policy", description = "O navegador não deve enviar a URL do convite ou da confirmação (no-referrer).", schema = @Schema(type = "string"))}),
            @ApiResponse(responseCode = "400", description = "Token ou pedidoId ausente, ou pedidoId com formato inválido.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não inclui text/html.",
                    content = @Content)
        })
    @GetMapping(value = "/confirmar", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> exibirConfirmacao(@Parameter(description = "Token de uso único recebido no link de confirmação.") @RequestParam("token") String token,
                                                   @Parameter(description = "UUID do pedido indicado no link.") @RequestParam("pedidoId") UUID pedidoId,
                                                   HttpServletRequest request) {
        String pagina = """
                <!doctype html>
                <html lang="pt-BR"><head><meta charset="UTF-8"><title>Confirmar pedido</title></head>
                <body style="font-family:Arial,sans-serif;text-align:center;padding:48px">
                <h1>Confirme seu pedido</h1>
                <form method="post" action="%s">
                <input type="hidden" name="token" value="%s">
                <input type="hidden" name="pedidoId" value="%s">
                <button type="submit" style="background:#2563eb;color:white;padding:14px 24px;border:0;border-radius:6px;cursor:pointer">Confirme seu pedido aqui!</button>
                </form></body></html>
                """.formatted(HtmlUtils.htmlEscape(request.getRequestURI()), HtmlUtils.htmlEscape(token), pedidoId);
        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer").body(pagina);
    }

    @Operation(
        summary = "Confirmar pedido pelo link",
        description = "Valida e consome o token de uso único vinculado ao pedido. Move o pedido para PENDENTE "
                + "e dispara a notificação ao técnico após a confirmação. Envie token e pedidoId juntos "
                + "na query ou no corpo de um formulário URL-encoded.",
        parameters = {
            @Parameter(name = "token", in = ParameterIn.QUERY, description = "Token recebido no link.",
                    schema = @Schema(type = "string")),
            @Parameter(name = "pedidoId", in = ParameterIn.QUERY, description = "UUID do pedido indicado no link.",
                    schema = @Schema(type = "string", format = "uuid"))
        },
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                description = "Alternativa ao envio dos dois parâmetros na query.",
                content = @Content(mediaType = "application/x-www-form-urlencoded",
                        schema = @Schema(implementation = FormularioConfirmacao.class))),
        responses = {
            @ApiResponse(responseCode = "204", description = "Pedido confirmado.",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Parâmetros ausentes, UUID inválido, pedido e token incompatíveis, token expirado ou confirmação já realizada.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
        })
    @PostMapping("/confirmar")
    public ResponseEntity<Void> confirmar(@Parameter(hidden = true) @RequestParam("token") String token,
                                         @Parameter(hidden = true) @RequestParam("pedidoId") UUID pedidoId) {
        service.confirmar(token, pedidoId);
        return ResponseEntity.noContent().build();
    }

    @Schema(description = "Campos do formulário público de confirmação.")
    record FormularioConfirmacao(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String token,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID pedidoId) {
    }
}
