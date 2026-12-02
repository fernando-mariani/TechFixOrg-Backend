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
import io.github.fernando_mariani.TechFixOrg.dto.CriarPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.response.PedidosResponse;
import io.github.fernando_mariani.TechFixOrg.service.PedidosService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Slf4j
@Tag(name = "Integração Google Forms", description = "Recebimento de pedidos com chave de integração.")
@SecurityRequirement(name = "integrationKey")
@ApiResponse(responseCode = "429", description = "Limite de requisições excedido. Aguarde o tempo informado em Retry-After.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)),
        headers = @Header(name = "Retry-After", description = "Segundos até uma nova tentativa.", schema = @Schema(type = "integer", format = "int64")))
@ApiResponse(responseCode = "500", description = "Falha interna ao processar a requisição.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
@RestController
@RequestMapping("/integracoes/forms")
public class GoogleFormsController {

    private final String apiKey;
    private final PedidosService pedidosService;

    public GoogleFormsController(@Value("${integrations.google-forms.api-key}") String apiKey,
                                 PedidosService pedidosService) {
        this.apiKey = apiKey;
        this.pedidosService = pedidosService;
    }

    @Operation(
        summary = "Receber pedido do Google Forms",
        description = "Cria um pedido em AGUARDANDO_VERIFICACAO. Aceita o mesmo corpo JSON do cadastro de pedidos e ignora "
                + "propriedades desconhecidas. Envie a chave em X-Integration-Key.",
        requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true,
            content = @Content(mediaType = "application/json",
                schema = @Schema(implementation = CriarPedidoDTO.class))),
        responses = {
            @ApiResponse(responseCode = "201", description = "Pedido criado.",
                    useReturnTypeSchema = true,
                    headers = @Header(name = "Location", description = "URI de consulta do pedido criado.", schema = @Schema(type = "string", format = "uri"))),
            @ApiResponse(responseCode = "400", description = "Corpo ausente, JSON inválido ou campos do pedido inválidos.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "401", description = "Chave ausente, incorreta ou integração sem chave configurada. Resposta sem corpo.",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "Já existe um pedido com o mesmo título e descrição.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "415", description = "Tipo de conteúdo incompatível com o corpo JSON.",
                    content = @Content),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @PostMapping
    public ResponseEntity<PedidosResponse> receber(
            @Parameter(hidden = true) @RequestHeader(value = "X-Integration-Key", required = false) String integrationKey,
            @RequestBody(required = false) CriarPedidoDTO dto) {
        if (apiKey.isBlank() || integrationKey == null || !MessageDigest.isEqual(
                apiKey.getBytes(StandardCharsets.UTF_8), integrationKey.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(401).build();
        }

        PedidosResponse pedido = pedidosService.criar(dto);
        log.info("Pedido {} criado pela integração Google Forms.", pedido.id());
        var location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/pedidos/{id}")
                .buildAndExpand(pedido.id())
                .toUri();
        return ResponseEntity.created(location).body(pedido);
    }
}
