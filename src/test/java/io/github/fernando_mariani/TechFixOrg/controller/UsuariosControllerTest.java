package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.dto.UsuariosDTO;
import io.github.fernando_mariani.TechFixOrg.enums.Role;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.response.UsuariosResponse;
import io.github.fernando_mariani.TechFixOrg.service.UsuariosService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UsuariosControllerTest extends ControllerTestSupport {

    private static final String CADASTRO = """
            {"nome":"Maria","email":"maria@example.com","senha":"senha-segura"}
            """;
    private static final UsuariosDTO DTO = new UsuariosDTO("Maria", "maria@example.com", "senha-segura");
    private final UsuariosService service = mock(UsuariosService.class);
    private final MockMvc mvc = mvc(new UsuariosController(service));
    private final UUID id = UUID.randomUUID();
    private final UsuariosResponse usuario = new UsuariosResponse(id, DTO.nome(), DTO.email(), Role.USER, false, null);

    @Test
    void deveCriarUsuarioERetornarLocationSemSenhaNoCorpo() throws Exception {
        when(service.criar(DTO)).thenReturn(usuario);

        mvc.perform(post("/usuarios").contentType(APPLICATION_JSON).content(CADASTRO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/usuarios/" + id))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.verificado").value(false))
                .andExpect(jsonPath("$.senha").doesNotExist());
    }

    @Test
    void deveBuscarPerfilPeloIdDaContaAutenticada() throws Exception {
        autenticar(id);
        when(service.buscarPorId(id)).thenReturn(usuario);

        mvc.perform(get("/usuarios/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(DTO.email()));
        verify(service).buscarPorId(id);
    }

    @Test
    void deveRetornarNaoEncontradoQuandoContaNaoExiste() throws Exception {
        autenticar(id);
        when(service.buscarPorId(id)).thenThrow(new NaoEncontrado("Usuário não encontrado."));

        mvc.perform(get("/usuarios/me")).andExpect(status().isNotFound());
    }

    @Test
    void deveRejeitarCadastroComDadosInvalidosAntesDeChamarService() throws Exception {
        mvc.perform(post("/usuarios").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "A senha é obrigatória. O e-mail é obrigatório. O nome é obrigatório."));
        verifyNoInteractions(service);
    }

    @Test
    void deveRetornarConflitoQuandoEmailJaCadastrado() throws Exception {
        when(service.criar(DTO)).thenThrow(new RegistroDuplicado("E-mail já cadastrado."));

        mvc.perform(post("/usuarios").contentType(APPLICATION_JSON).content(CADASTRO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensagem").value("E-mail já cadastrado."));
    }

    @Test
    void deveRetornarErroQuandoServiceRejeitarSenha() throws Exception {
        when(service.criar(DTO)).thenThrow(new AcaoInvalida("Senha inválida."));

        mvc.perform(post("/usuarios").contentType(APPLICATION_JSON).content(CADASTRO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Senha inválida."));
    }
}
