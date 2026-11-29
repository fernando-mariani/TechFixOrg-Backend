package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.service.ConfirmacaoPedidoService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ConfirmacaoPedidoControllerTest extends ControllerTestSupport {

    private final ConfirmacaoPedidoService service = mock(ConfirmacaoPedidoService.class);
    private final MockMvc mvc = mvc(new ConfirmacaoPedidoController(service));

    @Test
    void deveEnviarFormularioSemRepetirParametrosDaUrl() throws Exception {
        var id = UUID.randomUUID();
        var token = "a".repeat(64);

        var pagina = mvc.perform(get("/confirmacao-pedido/confirmar")
                        .queryParam("token", token).queryParam("pedidoId", id.toString()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andReturn().getResponse().getContentAsString();

        var action = Pattern.compile("<form method=\"post\" action=\"([^\"]+)\">").matcher(pagina);
        assertTrue(action.find());
        var destino = URI.create(action.group(1));
        assertEquals("/confirmacao-pedido/confirmar", destino.getPath());
        assertNull(destino.getQuery());
        assertTrue(pagina.contains("name=\"token\" value=\"" + token + "\""));
        assertTrue(pagina.contains("name=\"pedidoId\" value=\"" + id + "\""));
        verifyNoInteractions(service);

        mvc.perform(post(destino).param("token", token).param("pedidoId", id.toString()))
                .andExpect(status().isNoContent());
        verify(service).confirmar(token, id);
    }

    @Test
    void deveEscaparTokenNoFormulario() throws Exception {
        mvc.perform(get("/confirmacao-pedido/confirmar")
                        .param("token", "<token>").param("pedidoId", UUID.randomUUID().toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"&lt;token&gt;\"")));
        verifyNoInteractions(service);
    }

    @Test
    void deveRejeitarParametrosAusentesOuComIdInvalido() throws Exception {
        mvc.perform(get("/confirmacao-pedido/confirmar").param("pedidoId", UUID.randomUUID().toString()))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/confirmacao-pedido/confirmar").param("token", "token"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/confirmacao-pedido/confirmar").param("token", "token").param("pedidoId", "invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(service);
    }

    @Test
    void deveRetornarErroDaConfirmacao() throws Exception {
        var id = UUID.randomUUID();
        doThrow(new AcaoInvalida("O token de confirmação expirou.")).when(service).confirmar("token", id);

        mvc.perform(post("/confirmacao-pedido/confirmar").param("token", "token").param("pedidoId", id.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O token de confirmação expirou."));
    }
}
