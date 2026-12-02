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
import io.github.fernando_mariani.TechFixOrg.dto.AtualizarRoleDTO;
import io.github.fernando_mariani.TechFixOrg.response.UsuariosResponse;
import io.github.fernando_mariani.TechFixOrg.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@Tag(name = "Administração de usuários", description = "Consulta de contas, verificação e alteração de perfis.")
@SecurityRequirement(name = "bearerAuth")
@ApiResponse(responseCode = "401", description = "JWT ausente, inválido, expirado, revogado ou associado a uma conta sem acesso.",
        content = @Content, headers = @Header(name = "WWW-Authenticate", description = "Desafio Bearer e detalhes do erro de autenticação, quando disponíveis.", schema = @Schema(type = "string")))
@ApiResponse(responseCode = "403", description = "Acesso restrito a ADMIN.",
        content = @Content)
@ApiResponse(responseCode = "429", description = "Limite de requisições excedido. Aguarde o tempo informado em Retry-After.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)),
        headers = @Header(name = "Retry-After", description = "Segundos até uma nova tentativa.", schema = @Schema(type = "integer", format = "int64")))
@ApiResponse(responseCode = "500", description = "Falha interna ao processar a requisição.",
        content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class)))
@RestController
@RequestMapping("/admin/usuarios")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService service;

    @Operation(
        summary = "Buscar usuários",
        description = "Pesquisa por trecho do nome ou e-mail sem distinguir maiúsculas e minúsculas. Sem termo, lista todas "
                + "as contas. Ordena por verificação (primeiro as não verificadas), nome e ID.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Página de usuários, com lista vazia quando não há resultados.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "Página negativa, tamanho menor que 1 ou parâmetro numérico inválido.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @GetMapping
    public PagedModel<UsuariosResponse> buscar(
            @Parameter(description = "Trecho do nome ou e-mail.")
            @RequestParam(required = false) String busca,
            @Parameter(description = "Índice da página, a partir de zero.", schema = @Schema(minimum = "0"))
            @RequestParam(defaultValue = "0") int pagina,
            @Parameter(description = "Quantidade de registros por página.", schema = @Schema(minimum = "1"))
            @RequestParam(defaultValue = "10") int tamanho) {
        return new PagedModel<>(service.buscar(busca, pagina, tamanho));
    }

    @Operation(
        summary = "Verificar usuário",
        description = "Marca a conta como verificada e permite que o usuário faça login com credenciais válidas. Pode ser "
                + "repetido para uma conta já verificada.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Usuário verificado.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "UUID do usuário malformado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "404", description = "Usuário não encontrado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @PatchMapping("/{id}/verificar")
    public ResponseEntity<UsuariosResponse> verificarUsuario(@Parameter(description = "UUID do usuário.") @PathVariable UUID id) {
        return ResponseEntity.ok(service.verificarUsuario(id));
    }

    @Operation(
        summary = "Alterar perfil de acesso",
        description = "Troca o perfil do usuário e verifica a conta se necessário. Ao atribuir TECNICO, envia por e-mail um "
                + "convite de cadastro válido por cinco dias.",
        responses = {
            @ApiResponse(responseCode = "200", description = "Usuário com o perfil atualizado.",
                    useReturnTypeSchema = true),
            @ApiResponse(responseCode = "400", description = "UUID ou corpo inválido, perfil ausente/desconhecido ou conta sem e-mail para o convite.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "404", description = "Usuário não encontrado.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "409", description = "Já existe um convite de técnico dentro do prazo de validade.",
                    content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErroResponse.class))),
            @ApiResponse(responseCode = "415", description = "Tipo de conteúdo incompatível com o corpo JSON.",
                    content = @Content),
            @ApiResponse(responseCode = "406", description = "O cabeçalho Accept não permite a resposta JSON.",
                    content = @Content)
        })
    @PatchMapping("/{id}/role")
    public ResponseEntity<UsuariosResponse> atualizarRole(
            @Parameter(description = "UUID do usuário.") @PathVariable UUID id, @Valid @RequestBody AtualizarRoleDTO dto) {
        return ResponseEntity.ok(service.atualizarRole(id, dto));
    }
}
