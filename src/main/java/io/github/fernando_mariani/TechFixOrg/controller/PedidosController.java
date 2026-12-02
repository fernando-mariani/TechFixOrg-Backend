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
import io.github.fernando_mariani.TechFixOrg.dto.AtualizarPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.response.PedidosResponse;
import io.github.fernando_mariani.TechFixOrg.service.PedidosService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@Tag(name = "Pedidos", description = "Cadastro, pesquisa, atualização e conclusão de pedidos de conserto.")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "JWT ausente, inválido, expirado, revogado ou associado a uma conta sem acesso.",
        content = @Content, headers = @Header(name = "WWW-Authenticate", description = "Desafio Bearer e detalhes do erro de autenticação, quando disponíveis.", schema = @Schema(type = "string")))
@ApiResponse(responseCode = "429", description = "Limite de requisições excedido. Aguarde o tempo informado em Retry-After.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)),
        headers = @Header(name = "Retry-After", description = "Segundos até uma nova tentativa.", schema = @Schema(type = "integer", format = "int64")))
@ApiResponse(responseCode = "500", description = "Falha interna ao processar a requisição.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
@RestController
@RequestMapping("/pedidos")
@RequiredArgsConstructor
public class PedidosController {

    private final PedidosService service;

    @Operation(
        summary = "Criar pedido",
        description = "Registra o pedido em AGUARDANDO_VERIFICACAO. Técnico, preço e imagem são preenchidos posteriormente. "
                + "Acesso restrito a ADMIN ou GERENTE.",
        responses = {
            @ApiResponse(responseCode = "201", description = "Pedido criado.",
                    useReturnTypeSchema = true,
                    headers = @Header(name = "Location", description = "URI de consulta do pedido criado.", schema = @Schema(type = "string", format = "uri"))),
            @ApiResponse(responseCode = "403", description = "O perfil autenticado precisa ser ADMIN ou GERENTE.",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "JSON inválido ou campos obrigatórios ausentes ou inválidos.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "409", description = "Já existe um pedido com o mesmo título e descrição.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "415", description = "Tipo de conteúdo incompatível com o corpo JSON.",
                    content = @Content),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @PostMapping
    public ResponseEntity<PedidosResponse> criar(@Valid @RequestBody CriarPedidoDTO dto) {
        PedidosResponse response = service.criar(dto);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @Operation(
        summary = "Listar pedidos",
        description = "Retorna todos os pedidos cadastrados, sem filtros, paginação ou ordenação garantida. Acesso restrito "
                + "a ADMIN ou GERENTE.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Lista de pedidos, possivelmente vazia.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "403", description = "O perfil autenticado precisa ser ADMIN ou GERENTE.",
                    content = @Content),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @GetMapping
    public ResponseEntity<List<PedidosResponse>> listar() {
        return ResponseEntity.ok(service.listar());
    }

    @Operation(
        summary = "Consultar pedido por ID",
        description = "Retorna os dados do pedido, incluindo categoria, situação, cliente e a atribuição técnica e o preço, "
                + "quando informados.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Pedido encontrado.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "UUID do pedido malformado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @GetMapping("/{id}")
    public ResponseEntity<PedidosResponse> buscarPorId(@Parameter(description = "UUID do pedido.") @PathVariable UUID id) {
        return ResponseEntity.ok(service.buscarPorId(id));
    }

    @Operation(
        summary = "Pesquisar pedidos",
        description = "Pesquisa por título ou descrição, filtra por técnico e por qualquer uma das categorias enviadas. A "
                + "ordenação padrão é por data de criação decrescente e ID crescente. Quando informado, o preço é o "
                + "primeiro critério. Acesso restrito a ADMIN ou GERENTE.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Página de pedidos, com lista vazia quando não há resultados.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "403", description = "O perfil autenticado precisa ser ADMIN ou GERENTE.",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "UUID, categoria, direção de ordenação ou parâmetros de paginação inválidos.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @GetMapping("/busca")
    public PagedModel<PedidosResponse> buscar(
            @Parameter(description = "Trecho do título ou da descrição.")
            @RequestParam(required = false) String busca,
            @Parameter(description = "UUID do cadastro técnico responsável.")
            @RequestParam(required = false) UUID tecnico,
            @Parameter(description = "Categorias aceitas. Repita o parâmetro para filtrar por mais de uma.")
            @RequestParam(name = "categoria", required = false) List<Categoria> categorias,
            @Parameter(description = "Direção da ordenação por preço.", example = "ASC")
            @RequestParam(required = false) Sort.Direction ordenarPreco,
            @Parameter(description = "Índice da página, a partir de zero.", schema = @Schema(minimum = "0"))
            @RequestParam(defaultValue = "0") int pagina,
            @Parameter(description = "Quantidade de registros por página.", schema = @Schema(minimum = "1"))
            @RequestParam(defaultValue = "10") int tamanho) {
        return new PagedModel<>(service.buscar(busca, tecnico, categorias, ordenarPreco, pagina, tamanho));
    }

    @Operation(
        summary = "Pesquisar meus pedidos pendentes",
        description = "Retorna apenas pedidos PENDENTE atribuídos ao técnico associado ao JWT. Aceita busca por título ou "
                + "descrição, categorias e ordenação opcional por preço, com data de criação decrescente e ID crescente "
                + "como critérios padrão. Acesso restrito a TECNICO.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Página de pedidos pendentes do técnico, possivelmente vazia.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "403", description = "O perfil autenticado precisa ser TECNICO.",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Categoria, direção de ordenação ou parâmetros de paginação inválidos.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @GetMapping("/meus")
    public PagedModel<PedidosResponse> buscarMeus(
            @Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Trecho do título ou da descrição.")
            @RequestParam(required = false) String busca,
            @Parameter(description = "Categorias aceitas. Repita o parâmetro para filtrar por mais de uma.")
            @RequestParam(name = "categoria", required = false) List<Categoria> categorias,
            @Parameter(description = "Direção da ordenação por preço.", example = "ASC")
            @RequestParam(required = false) Sort.Direction ordenarPreco,
            @Parameter(description = "Índice da página, a partir de zero.", schema = @Schema(minimum = "0"))
            @RequestParam(defaultValue = "0") int pagina,
            @Parameter(description = "Quantidade de registros por página.", schema = @Schema(minimum = "1"))
            @RequestParam(defaultValue = "10") int tamanho) {
        return new PagedModel<>(service.buscarPorUsuarioTecnico(
                UUID.fromString(jwt.getSubject()), busca, categorias, ordenarPreco, pagina, tamanho));
    }

    @Operation(
        summary = "Atualizar pedido",
        description = "Substitui os dados editáveis do pedido. Omitir tecnicoId remove a atribuição. Campos opcionais como "
                + "imagem e preço podem ser limpos. O status não é alterado por esta operação.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Pedido atualizado.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "UUID, JSON ou campos do pedido inválidos.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "404", description = "Pedido ou técnico informado não encontrado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "409", description = "Já existe outro pedido com o mesmo título e descrição.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "415", description = "Tipo de conteúdo incompatível com o corpo JSON.",
                    content = @Content),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @PutMapping("/{id}")
    public ResponseEntity<PedidosResponse> atualizar(@Parameter(description = "UUID do pedido.") @PathVariable UUID id, @Valid @RequestBody AtualizarPedidoDTO dto) {
        return ResponseEntity.ok(service.atualizar(id, dto));
    }

    @Operation(
        summary = "Marcar pedido como pronto",
        description = "Move um pedido PENDENTE para PRONTO e envia um e-mail ao cliente avisando que o conserto está pronto. "
                + "Acesso restrito a ADMIN ou GERENTE.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Pedido com status PRONTO.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "403", description = "O perfil autenticado precisa ser ADMIN ou GERENTE.",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "UUID inválido, pedido fora de PENDENTE ou e-mail do cliente ausente.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @PostMapping("/{id}/confirmar")
    public ResponseEntity<PedidosResponse> confirmar(@Parameter(description = "UUID do pedido.") @PathVariable UUID id) {
        return ResponseEntity.ok(service.confirmar(id));
    }

    @Operation(
        summary = "Excluir pedido",
        description = "Remove o pedido identificado pelo UUID.",
        responses = {
            @ApiResponse(responseCode = "204", description = "Pedido excluído.",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "UUID do pedido malformado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
        })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@Parameter(description = "UUID do pedido.") @PathVariable UUID id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
