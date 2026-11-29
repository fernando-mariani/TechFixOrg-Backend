package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.dto.AtualizarRoleDTO;
import io.github.fernando_mariani.TechFixOrg.enums.Role;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.response.UsuariosResponse;
import io.github.fernando_mariani.TechFixOrg.service.AdminService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminControllerTest extends ControllerTestSupport {

    private final AdminService service = mock(AdminService.class);
    private final MockMvc mvc = mvc(new AdminController(service));
    private final UUID id = UUID.randomUUID();

    @Test
    void deveListarUsuariosComPaginacaoPadrao() throws Exception {
        var response = usuario(Role.USER);
        when(service.buscar(null, 0, 10)).thenReturn(new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1));

        mvc.perform(get("/admin/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(id.toString()))
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.page.size").value(10));
    }

    @Test
    void deveRepassarBuscaEPaginacaoInformadas() throws Exception {
        when(service.buscar("Maria", 2, 3)).thenReturn(Page.empty(PageRequest.of(2, 3)));

        mvc.perform(get("/admin/usuarios").param("busca", "Maria").param("pagina", "2").param("tamanho", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page.number").value(2));

        verify(service).buscar("Maria", 2, 3);
    }

    @Test
    void deveRetornarErroParaValoresDePaginacaoInvalidos() throws Exception {
        when(service.buscar(null, -1, 10)).thenThrow(new AcaoInvalida("Página inválida."));

        mvc.perform(get("/admin/usuarios").param("pagina", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/admin/usuarios").param("tamanho", "dez"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O parâmetro 'tamanho' possui um formato inválido."));
    }

    @Test
    void deveVerificarUsuarioEAtualizarSuaRole() throws Exception {
        when(service.verificarUsuario(id)).thenReturn(usuario(Role.USER));
        when(service.atualizarRole(id, new AtualizarRoleDTO(Role.GERENTE))).thenReturn(usuario(Role.GERENTE));

        mvc.perform(patch("/admin/usuarios/{id}/verificar", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verificado").value(true));
        mvc.perform(patch("/admin/usuarios/{id}/role", id).contentType(APPLICATION_JSON)
                        .content("""
                                {"role":"GERENTE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("GERENTE"));
    }

    @Test
    void deveRetornarNaoEncontradoParaUsuarioInexistente() throws Exception {
        when(service.verificarUsuario(id)).thenThrow(new NaoEncontrado("Usuário não encontrado."));
        when(service.atualizarRole(id, new AtualizarRoleDTO(Role.GERENTE)))
                .thenThrow(new NaoEncontrado("Usuário não encontrado."));

        mvc.perform(patch("/admin/usuarios/{id}/verificar", id)).andExpect(status().isNotFound());
        mvc.perform(patch("/admin/usuarios/{id}/role", id).contentType(APPLICATION_JSON)
                        .content("""
                                {"role":"GERENTE"}
                                """))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveRetornarConflitoQuandoConviteDeTecnicoJaExiste() throws Exception {
        when(service.atualizarRole(id, new AtualizarRoleDTO(Role.TECNICO)))
                .thenThrow(new RegistroDuplicado("Convite existente."));

        mvc.perform(patch("/admin/usuarios/{id}/role", id).contentType(APPLICATION_JSON)
                        .content("""
                                {"role":"TECNICO"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void deveRejeitarIdOuRoleInvalidosAntesDeChamarService() throws Exception {
        mvc.perform(patch("/admin/usuarios/{id}/verificar", "invalido")).andExpect(status().isBadRequest());
        mvc.perform(patch("/admin/usuarios/{id}/role", id).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A role é obrigatória."));
        mvc.perform(patch("/admin/usuarios/{id}/role", id).contentType(APPLICATION_JSON)
                        .content("""
                                {"role":"invalida"}
                                """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    private UsuariosResponse usuario(Role role) {
        return new UsuariosResponse(id, "Maria", "maria@example.com", role, true, null);
    }
}
