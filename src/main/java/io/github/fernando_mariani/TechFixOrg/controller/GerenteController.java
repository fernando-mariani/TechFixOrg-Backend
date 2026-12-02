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
import io.github.fernando_mariani.TechFixOrg.dto.AtribuirPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.response.GerenteTecnicoResponse;
import io.github.fernando_mariani.TechFixOrg.response.PedidosResponse;
import io.github.fernando_mariani.TechFixOrg.service.GerenteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@Tag(name = "Gerência", description = "Consulta de técnicos e atribuição de pedidos.")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "JWT ausente, inválido, expirado, revogado ou associado a uma conta sem acesso.",
        content = @Content, headers = @Header(name = "WWW-Authenticate", description = "Desafio Bearer e detalhes do erro de autenticação, quando disponíveis.", schema = @Schema(type = "string")))
@ApiResponse(responseCode = "403", description = "Acesso restrito a ADMIN ou GERENTE.",
        content = @Content)
@ApiResponse(responseCode = "429", description = "Limite de requisições excedido. Aguarde o tempo informado em Retry-After.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)),
        headers = @Header(name = "Retry-After", description = "Segundos até uma nova tentativa.", schema = @Schema(type = "integer", format = "int64")))
@ApiResponse(responseCode = "500", description = "Falha interna ao processar a requisição.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
@RestController
@RequestMapping("/gerente")
@RequiredArgsConstructor
public class GerenteController {

    private final GerenteService service;

    @Operation(
        summary = "Listar técnicos disponíveis para atribuição",
        description = "Lista os cadastros de técnicos com ID do perfil técnico, nome, e-mail e especialidades. Use o ID "
                + "retornado como tecnicoId na atribuição.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Lista de técnicos, possivelmente vazia.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @GetMapping("/tecnicos")
    public List<GerenteTecnicoResponse> listarTecnicos() {
        return service.listarTecnicos();
    }

    @Operation(
        summary = "Atribuir técnico e preço",
        description = "Vincula o técnico, grava o preço, muda o pedido para AGUARDANDO_CONFIRMACAO e envia ao cliente o link "
                + "de confirmação. Pedidos PENDENTE ou PRONTO já passaram pela confirmação e não podem ser atribuídos "
                + "por esta rota.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Pedido atribuído com o novo preço e status.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "UUID ou corpo inválido, preço inválido, pedido já confirmado ou dados insuficientes para enviar o e-mail.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "404", description = "Pedido ou técnico não encontrado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "409", description = "Já existe uma confirmação dentro do prazo de validade para o pedido.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "415", description = "Tipo de conteúdo incompatível com o corpo JSON.",
                    content = @Content),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @PatchMapping("/pedido/atribuir/{id}")
    public PedidosResponse atribuirPedido(@Parameter(description = "UUID do pedido.") @PathVariable UUID id, @Valid @RequestBody AtribuirPedidoDTO dto) {
        return service.atribuirPedido(id, dto);
    }
}
