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
import io.github.fernando_mariani.TechFixOrg.service.ConfirmacaoPedidoService;
import io.github.fernando_mariani.TechFixOrg.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Tag(name = "E-mail", description = "Envio de detalhes e link de confirmação do pedido.")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "JWT ausente, inválido, expirado, revogado ou associado a uma conta sem acesso.",
        content = @Content, headers = @Header(name = "WWW-Authenticate", description = "Desafio Bearer e detalhes do erro de autenticação, quando disponíveis.", schema = @Schema(type = "string")))
@ApiResponse(responseCode = "429", description = "Limite de requisições excedido. Aguarde o tempo informado em Retry-After.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)),
        headers = @Header(name = "Retry-After", description = "Segundos até uma nova tentativa.", schema = @Schema(type = "integer", format = "int64")))
@ApiResponse(responseCode = "500", description = "Falha interna ao processar a requisição.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
@RestController
@RequestMapping("/email")
@RequiredArgsConstructor
public class EmailController {

    private final EmailService emailService;

    @Operation(
        summary = "Enviar detalhes do pedido",
        description = "Envia ao cliente os detalhes, o técnico, o preço e um link de confirmação com validade de cinco dias. "
                + "O pedido precisa ter e-mail do cliente, técnico com nome e preço preenchidos.",
        responses = {
            @ApiResponse(responseCode = "204", description = "E-mail enviado.",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "UUID inválido ou pedido sem e-mail do cliente, técnico com nome ou preço.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "409", description = "Já existe uma confirmação dentro do prazo de validade para este pedido.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
        })
    @PostMapping("/enviar/{id}")
    public ResponseEntity<Void> enviar(@Parameter(description = "UUID do pedido.") @PathVariable UUID id) {
        emailService.enviarDetalhesPedido(id);
        return ResponseEntity.noContent().build();
    }
}
