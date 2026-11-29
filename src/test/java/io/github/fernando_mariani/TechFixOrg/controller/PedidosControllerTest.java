package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.dto.AtualizarPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.dto.CriarPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Origem;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Status;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.response.PedidosResponse;
import io.github.fernando_mariani.TechFixOrg.service.PedidosService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PedidosControllerTest extends ControllerTestSupport {

    private static final String PEDIDO = """
            {"titulo":"Reparo","descricao":"Computador não liga","origem":"EMAIL",
             "nomeCliente":"Maria","emailCliente":"maria@example.com","categoria":"HARDWARE"}
            """;
    private static final CriarPedidoDTO CRIACAO = new CriarPedidoDTO("Reparo", "Computador não liga",
            Origem.EMAIL, "Maria", "maria@example.com", Categoria.HARDWARE);
    private final PedidosService service = mock(PedidosService.class);
    private final MockMvc mvc = mvc(new PedidosController(service));
    private final UUID pedidoId = UUID.randomUUID();
    private final UUID tecnicoId = UUID.randomUUID();

    @Test
    void deveCriarPedidoERetornarLocation() throws Exception {
        when(service.criar(CRIACAO)).thenReturn(pedido(Status.AGUARDANDO_VERIFICACAO));

        mvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content(PEDIDO))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/pedidos/" + pedidoId))
                .andExpect(jsonPath("$.id").value(pedidoId.toString()))
                .andExpect(jsonPath("$.status").value("AGUARDANDO_VERIFICACAO"));
    }

    @Test
    void deveRejeitarCriacaoEAtualizacaoComDadosInvalidos() throws Exception {
        mvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/pedidos/{id}", pedidoId).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Corpo da requisição inválido. Envie um JSON válido."));
        verifyNoInteractions(service);
    }

    @Test
    void deveRetornarConflitoAoCriarPedidoDuplicado() throws Exception {
        when(service.criar(CRIACAO)).thenThrow(new RegistroDuplicado("Pedido duplicado."));

        mvc.perform(post("/pedidos").contentType(APPLICATION_JSON).content(PEDIDO))
                .andExpect(status().isConflict());
    }

    @Test
    void deveListarPedidosEBuscarPeloUuid() throws Exception {
        var pedido = pedido(Status.PENDENTE);
        when(service.listar()).thenReturn(List.of(pedido));
        when(service.buscarPorId(pedidoId)).thenReturn(pedido);

        mvc.perform(get("/pedidos")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(pedidoId.toString()));
        mvc.perform(get("/pedidos/{id}", pedidoId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Reparo"));
    }

    @Test
    void deveRetornarListaVaziaQuandoNaoHaPedidos() throws Exception {
        when(service.listar()).thenReturn(List.of());

        mvc.perform(get("/pedidos")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void deveBuscarPedidosComPaginacaoPadrao() throws Exception {
        when(service.buscar(null, null, null, null, 0, 10)).thenReturn(Page.empty(PageRequest.of(0, 10)));

        mvc.perform(get("/pedidos/busca"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.page.number").value(0))
                .andExpect(jsonPath("$.page.size").value(10));
    }

    @Test
    void deveBuscarPedidosComTodosOsFiltros() throws Exception {
        var categorias = List.of(Categoria.REDE, Categoria.HARDWARE);
        when(service.buscar("reparo", tecnicoId, categorias, Sort.Direction.DESC, 1, 2))
                .thenReturn(new PageImpl<>(List.of(pedido(Status.PENDENTE)), PageRequest.of(1, 2), 3));

        mvc.perform(get("/pedidos/busca").param("busca", "reparo").param("tecnico", tecnicoId.toString())
                        .param("categoria", "REDE", "HARDWARE").param("ordenarPreco", "DESC")
                        .param("pagina", "1").param("tamanho", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(pedidoId.toString()))
                .andExpect(jsonPath("$.page.totalElements").value(3));
    }

    @Test
    void deveBuscarMeusPedidosPeloSubjectDoJwtComPaginacaoPadraoEFiltros() throws Exception {
        var usuarioId = UUID.randomUUID();
        autenticar(usuarioId);
        when(service.buscarPorUsuarioTecnico(usuarioId, null, null, null, 0, 10))
                .thenReturn(Page.empty(PageRequest.of(0, 10)));
        when(service.buscarPorUsuarioTecnico(usuarioId, "pc", List.of(Categoria.HARDWARE), Sort.Direction.ASC, 1, 5))
                .thenReturn(Page.empty(PageRequest.of(1, 5)));

        mvc.perform(get("/pedidos/meus")).andExpect(status().isOk())
                .andExpect(jsonPath("$.page.size").value(10));
        mvc.perform(get("/pedidos/meus").param("busca", "pc").param("categoria", "HARDWARE")
                        .param("ordenarPreco", "ASC").param("pagina", "1").param("tamanho", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.number").value(1));
        verify(service).buscarPorUsuarioTecnico(usuarioId, "pc", List.of(Categoria.HARDWARE), Sort.Direction.ASC, 1, 5);
    }

    @Test
    void deveRejeitarParametrosDeBuscaComFormatoInvalido() throws Exception {
        mvc.perform(get("/pedidos/busca").param("tecnico", "invalido")).andExpect(status().isBadRequest());
        mvc.perform(get("/pedidos/busca").param("categoria", "INVALIDA")).andExpect(status().isBadRequest());
        mvc.perform(get("/pedidos/busca").param("ordenarPreco", "menor")).andExpect(status().isBadRequest());
        mvc.perform(get("/pedidos/meus").param("pagina", "primeira")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void deveRetornarErroDePaginacaoRejeitadaPeloService() throws Exception {
        when(service.buscar(null, null, null, null, 0, 0)).thenThrow(new AcaoInvalida("Tamanho inválido."));

        mvc.perform(get("/pedidos/busca").param("tamanho", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Tamanho inválido."));
    }

    @Test
    void deveAtualizarPedidoComOsDadosRecebidos() throws Exception {
        when(service.atualizar(pedidoId, atualizacao())).thenReturn(pedido(Status.PENDENTE));

        mvc.perform(put("/pedidos/{id}", pedidoId).contentType(APPLICATION_JSON).content(jsonAtualizacao()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(pedidoId.toString()))
                .andExpect(jsonPath("$.tecnicoId").value(tecnicoId.toString()));
    }

    @Test
    void deveRetornarErroParaAtualizacaoDuplicadaOuComTecnicoInexistente() throws Exception {
        when(service.atualizar(pedidoId, atualizacao()))
                .thenThrow(new RegistroDuplicado("Pedido duplicado."))
                .thenThrow(new NaoEncontrado("Técnico não encontrado."));

        mvc.perform(put("/pedidos/{id}", pedidoId).contentType(APPLICATION_JSON).content(jsonAtualizacao()))
                .andExpect(status().isConflict());
        mvc.perform(put("/pedidos/{id}", pedidoId).contentType(APPLICATION_JSON).content(jsonAtualizacao()))
                .andExpect(status().isNotFound());
    }

    @Test
    void deveConfirmarPedidoComoPronto() throws Exception {
        when(service.confirmar(pedidoId)).thenReturn(pedido(Status.PRONTO));

        mvc.perform(post("/pedidos/{id}/confirmar", pedidoId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PRONTO"));
    }

    @Test
    void deveRejeitarConfirmacaoDePedidoNaoPendente() throws Exception {
        when(service.confirmar(pedidoId)).thenThrow(new AcaoInvalida("Pedido não está pendente."));

        mvc.perform(post("/pedidos/{id}/confirmar", pedidoId)).andExpect(status().isBadRequest());
    }

    @Test
    void deveExcluirPedido() throws Exception {
        mvc.perform(delete("/pedidos/{id}", pedidoId)).andExpect(status().isNoContent());

        verify(service).excluir(pedidoId);
    }

    @Test
    void deveRetornarNaoEncontradoParaAcoesSobrePedidoInexistente() throws Exception {
        when(service.buscarPorId(pedidoId)).thenThrow(new NaoEncontrado("Pedido não encontrado."));
        when(service.confirmar(pedidoId)).thenThrow(new NaoEncontrado("Pedido não encontrado."));
        doThrow(new NaoEncontrado("Pedido não encontrado.")).when(service).excluir(pedidoId);

        mvc.perform(get("/pedidos/{id}", pedidoId)).andExpect(status().isNotFound());
        mvc.perform(post("/pedidos/{id}/confirmar", pedidoId)).andExpect(status().isNotFound());
        mvc.perform(delete("/pedidos/{id}", pedidoId)).andExpect(status().isNotFound());
    }

    @Test
    void deveRejeitarUuidInvalidoSemChamarService() throws Exception {
        mvc.perform(get("/pedidos/{id}", "invalido"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("O parâmetro 'id' possui um formato inválido."));
        mvc.perform(delete("/pedidos/{id}", "invalido")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    private PedidosResponse pedido(Status status) {
        return new PedidosResponse(pedidoId, CRIACAO.titulo(), CRIACAO.descricao(), null, CRIACAO.origem(),
                tecnicoId, "João", null, CRIACAO.nomeCliente(), CRIACAO.emailCliente(), new BigDecimal("100.00"),
                CRIACAO.categoria(), status);
    }

    private AtualizarPedidoDTO atualizacao() {
        return new AtualizarPedidoDTO(CRIACAO.titulo(), CRIACAO.descricao(), null, CRIACAO.origem(), tecnicoId,
                CRIACAO.nomeCliente(), CRIACAO.emailCliente(), new BigDecimal("100.00"), CRIACAO.categoria());
    }

    private String jsonAtualizacao() {
        return """
                {"titulo":"Reparo","descricao":"Computador não liga","origem":"EMAIL",
                 "nomeCliente":"Maria","emailCliente":"maria@example.com","categoria":"HARDWARE",
                 "tecnicoId":"%s","preco":100.00}
                """.formatted(tecnicoId);
    }
}
