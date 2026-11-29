package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.dto.AtribuirPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Origem;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Status;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.response.GerenteTecnicoResponse;
import io.github.fernando_mariani.TechFixOrg.response.PedidosResponse;
import io.github.fernando_mariani.TechFixOrg.service.GerenteService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GerenteControllerTest extends ControllerTestSupport {

    private final GerenteService service = mock(GerenteService.class);
    private final MockMvc mvc = mvc(new GerenteController(service));
    private final UUID pedidoId = UUID.randomUUID();
    private final UUID tecnicoId = UUID.randomUUID();
    private final BigDecimal preco = new BigDecimal("99.90");
    private final AtribuirPedidoDTO dto = new AtribuirPedidoDTO(preco, tecnicoId);

    @Test
    void deveListarTecnicosComEmailECategorias() throws Exception {
        when(service.listarTecnicos()).thenReturn(List.of(
                new GerenteTecnicoResponse(tecnicoId, "João", "joao@example.com", new Categoria[]{Categoria.REDE})));

        mvc.perform(get("/gerente/tecnicos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(tecnicoId.toString()))
                .andExpect(jsonPath("$[0].email").value("joao@example.com"))
                .andExpect(jsonPath("$[0].categorias[0]").value("REDE"));
    }

    @Test
    void deveRetornarListaVaziaSemTecnicos() throws Exception {
        when(service.listarTecnicos()).thenReturn(List.of());

        mvc.perform(get("/gerente/tecnicos")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void deveAtribuirPedidoAoTecnicoComPrecoInformado() throws Exception {
        when(service.atribuirPedido(pedidoId, dto)).thenReturn(new PedidosResponse(pedidoId, "Reparo",
                null, null, Origem.FORMS, tecnicoId, "João", null, null, null, preco,
                Categoria.REDE, Status.AGUARDANDO_CONFIRMACAO));

        mvc.perform(atribuir())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tecnicoId").value(tecnicoId.toString()))
                .andExpect(jsonPath("$.preco").value(99.9))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_CONFIRMACAO"));
    }

    @Test
    void deveRetornarErrosDeAtribuicao() throws Exception {
        when(service.atribuirPedido(pedidoId, dto))
                .thenThrow(new NaoEncontrado("Pedido ou técnico não encontrado."))
                .thenThrow(new AcaoInvalida("Pedido já confirmado."))
                .thenThrow(new RegistroDuplicado("Confirmação existente."));

        mvc.perform(atribuir()).andExpect(status().isNotFound());
        mvc.perform(atribuir()).andExpect(status().isBadRequest());
        mvc.perform(atribuir()).andExpect(status().isConflict());
    }

    @Test
    void deveRejeitarUuidInvalidoEFormularioSemPrecoValidoOuTecnico() throws Exception {
        mvc.perform(patch("/gerente/pedido/atribuir/{id}", "invalido").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/gerente/pedido/atribuir/{id}", pedidoId).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(patch("/gerente/pedido/atribuir/{id}", pedidoId).contentType(APPLICATION_JSON)
                        .content("""
                                {"tecnicoId":"%s","preco":-0.01}
                                """.formatted(tecnicoId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O preço não pode ser negativo."));
        verifyNoInteractions(service);
    }

    private MockHttpServletRequestBuilder atribuir() {
        return patch("/gerente/pedido/atribuir/{id}", pedidoId).contentType(APPLICATION_JSON)
                .content("""
                        {"tecnicoId":"%s","preco":%s}
                        """.formatted(tecnicoId, preco));
    }
}
