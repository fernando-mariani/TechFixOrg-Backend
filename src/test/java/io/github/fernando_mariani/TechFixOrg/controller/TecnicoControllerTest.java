package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.dto.CriarTecnicoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.response.TecnicoResponse;
import io.github.fernando_mariani.TechFixOrg.service.TecnicoService;
import io.github.fernando_mariani.TechFixOrg.service.TokenTecnicoService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.http.MediaType.TEXT_HTML;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TecnicoControllerTest extends ControllerTestSupport {

    private final TecnicoService service = mock(TecnicoService.class);
    private final TokenTecnicoService tokens = mock(TokenTecnicoService.class);
    private final MockMvc mvc = mvc(new TecnicoController(service, tokens));
    private final UUID id = UUID.randomUUID();
    private final String token = "<convite>";
    private final CriarTecnicoDTO dto = new CriarTecnicoDTO(List.of(Categoria.HARDWARE, Categoria.REDE));

    @Test
    void deveBuscarPerfilPeloIdDoUsuarioDoJwt() throws Exception {
        autenticar(id);
        when(service.buscarPorUsuarioId(id)).thenReturn(
                new TecnicoResponse("joao@example.com", "João", new Categoria[]{Categoria.REDE}));

        mvc.perform(get("/tecnico/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("joao@example.com"))
                .andExpect(jsonPath("$.categorias[0]").value("REDE"));
        verify(service).buscarPorUsuarioId(id);
    }

    @Test
    void deveRetornarNaoEncontradoQuandoUsuarioNaoTemCadastroDeTecnico() throws Exception {
        autenticar(id);
        when(service.buscarPorUsuarioId(id)).thenThrow(new NaoEncontrado("Cadastro de técnico não encontrado."));

        mvc.perform(get("/tecnico/me")).andExpect(status().isNotFound());
    }

    @Test
    void deveExibirFormularioParaConviteValidoComTodasAsCategorias() throws Exception {
        when(tokens.verificarToken(token, id)).thenReturn(true);

        var resposta = mvc.perform(get("/tecnico/params").param("id", id.toString()).param("token", token))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(TEXT_HTML))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(content().encoding("UTF-8"))
                .andExpect(content().string(containsString(
                        "action=\"/tecnico?id=" + id + "&amp;token=%3Cconvite%3E\"")));
        for (var categoria : Categoria.values()) {
            resposta.andExpect(content().string(containsString(
                    "type=\"checkbox\" name=\"categorias\" value=\"%s\"".formatted(categoria.name()))));
        }
        verifyNoInteractions(service);
    }

    @Test
    void deveRejeitarExibicaoQuandoConviteForInvalido() throws Exception {
        mvc.perform(get("/tecnico/params").param("id", id.toString()).param("token", token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Convite inválido, expirado ou já utilizado."));
        verify(tokens).verificarToken(token, id);
        verifyNoInteractions(service);
    }

    @Test
    void deveConcluirCadastroComCategoriasSelecionadas() throws Exception {
        mvc.perform(cadastrar().param("categorias", "HARDWARE", "REDE"))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(TEXT_HTML))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(content().string(containsString("Cadastro de técnico concluído")));
        verify(service).criar(id, token, dto);
    }

    @Test
    void deveConcluirCadastroComListaJsonEParametrosNaUrl() throws Exception {
        mvc.perform(post("/tecnico").queryParam("id", id.toString()).queryParam("token", token)
                        .contentType(APPLICATION_JSON).content("{\"categorias\":[\"HARDWARE\",\"REDE\"]}"))
                .andExpect(status().isCreated());
        verify(service).criar(id, token, dto);
    }

    @Test
    void deveRejeitarListaJsonSemCategoriasOuComCategoriaInvalida() throws Exception {
        for (String corpo : List.of("{\"categorias\":[]}", "{\"categorias\":[\"INVALIDA\"]}")) {
            mvc.perform(post("/tecnico").queryParam("id", id.toString()).queryParam("token", token)
                            .contentType(APPLICATION_JSON).content(corpo))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void deveRejeitarCadastroSemCategoriaOuComCategoriaInvalida() throws Exception {
        mvc.perform(cadastrar()).andExpect(status().isBadRequest());
        mvc.perform(cadastrar().param("categorias", "INVALIDA")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void deveRetornarErrosDeConviteEDeCadastroDuplicado() throws Exception {
        doThrow(new AcaoInvalida("O token de confirmação expirou."))
                .doThrow(new RegistroDuplicado("Técnico já cadastrado."))
                .when(service).criar(id, token, dto);

        mvc.perform(cadastrar().param("categorias", "HARDWARE", "REDE")).andExpect(status().isBadRequest());
        mvc.perform(cadastrar().param("categorias", "HARDWARE", "REDE")).andExpect(status().isConflict());
    }

    @Test
    void deveRejeitarIdInvalidoTokenAusenteETipoDeCorpoIncorreto() throws Exception {
        mvc.perform(get("/tecnico/params").param("id", "invalido").param("token", token))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/tecnico/params").param("id", id.toString())).andExpect(status().isBadRequest());
        mvc.perform(post("/tecnico/params").contentType("application/json").content("{}"))
                .andExpect(status().isUnsupportedMediaType());
        verifyNoInteractions(tokens, service);
    }

    private MockHttpServletRequestBuilder cadastrar() {
        return post("/tecnico/params").contentType(APPLICATION_FORM_URLENCODED)
                .param("id", id.toString()).param("token", token);
    }
}
