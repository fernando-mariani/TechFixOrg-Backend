package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.dto.AtualizarPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.dto.CriarPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Origem;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Status;
import io.github.fernando_mariani.TechFixOrg.entity.TecnicoEntity;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.mapper.PedidosMapper;
import io.github.fernando_mariani.TechFixOrg.repository.PedidosRepository;
import io.github.fernando_mariani.TechFixOrg.repository.TecnicoRepository;
import io.github.fernando_mariani.TechFixOrg.validations.PedidosValidation;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentMatchers;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.mail.MailSendException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PedidosServiceTest {

    private final PedidosRepository repository = mock(PedidosRepository.class);
    private final TecnicoRepository tecnicos = mock(TecnicoRepository.class);
    private final PedidosValidation validacao = mock(PedidosValidation.class);
    private final EmailService email = mock(EmailService.class);
    private final PedidosService service = new PedidosService(repository, tecnicos,
            Mappers.getMapper(PedidosMapper.class), validacao, email);
    private final UUID pedidoId = UUID.randomUUID();
    private final CriarPedidoDTO criacao = new CriarPedidoDTO("Reparo", "Computador não liga", Origem.FORMS,
            "Maria", "maria@example.com", Categoria.HARDWARE);

    @Test
    void deveCriarPedidoComDadosValidadosEStatusInicial() {
        when(repository.saveAndFlush(any(PedidosEntity.class))).thenAnswer(invocation -> {
            PedidosEntity pedido = invocation.getArgument(0);
            pedido.setId(pedidoId);
            return pedido;
        });

        var response = service.criar(criacao);

        assertEquals(pedidoId, response.id());
        assertEquals(criacao.titulo(), response.titulo());
        assertEquals(criacao.emailCliente(), response.emailCliente());
        assertEquals(Status.AGUARDANDO_VERIFICACAO, response.status());
        assertNull(response.tecnicoId());
        var ordem = inOrder(validacao, repository);
        ordem.verify(validacao).validar(criacao, null);
        ordem.verify(repository).saveAndFlush(any(PedidosEntity.class));
    }

    @Test
    void deveInterromperCriacaoQuandoValidacaoRejeitarPedido() {
        doThrow(new RegistroDuplicado("Pedido duplicado.")).when(validacao).validar(criacao, null);

        assertThrows(RegistroDuplicado.class, () -> service.criar(criacao));
        verifyNoInteractions(repository);
    }

    @Test
    void deveListarEBuscarPedidoPeloId() {
        var pedido = pedido();
        when(repository.findAll()).thenReturn(List.of(pedido));
        when(repository.findById(pedidoId)).thenReturn(Optional.of(pedido));

        var response = service.buscarPorId(pedidoId);

        assertEquals(pedidoId, response.id());
        assertEquals(List.of(response), service.listar());
    }

    @Test
    void deveRetornarListaVaziaERejeitarIdInexistente() {
        assertTrue(service.listar().isEmpty());
        assertThrows(NaoEncontrado.class, () -> service.buscarPorId(pedidoId));
        assertThrows(NaoEncontrado.class, () -> service.excluir(pedidoId));
        assertThrows(NaoEncontrado.class, () -> service.atualizar(pedidoId, atualizacao(null)));
        verify(repository, never()).delete(any(PedidosEntity.class));
        verifyNoInteractions(validacao, tecnicos);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void deveBuscarSemFiltroDeTextoEComOrdenacaoPadrao(String busca) {
        var paginacao = PageRequest.of(1, 5, Sort.by(Sort.Order.desc("dataCriacao"), Sort.Order.asc("id")));
        when(repository.findAll(ArgumentMatchers.<Specification<PedidosEntity>>any(), eq(paginacao)))
                .thenAnswer(invocation -> {
                    Specification<PedidosEntity> filtros = invocation.getArgument(0);
                    assertNull(filtros.toPredicate(null, null, null));
                    return new PageImpl<>(List.of(pedido()), paginacao, 6);
                });

        var resultado = service.buscar(busca, null, List.of(), null, 1, 5);

        assertEquals(pedidoId, resultado.getContent().getFirst().id());
        assertEquals(6, resultado.getTotalElements());
    }

    @Test
    @SuppressWarnings("unchecked")
    void deveFiltrarTecnicoCategoriaETermoLiteralEOrdenarPorPreco() {
        var tecnicoId = UUID.randomUUID();
        var categorias = List.of(Categoria.HARDWARE, Categoria.REDE);
        Root<PedidosEntity> raiz = mock(Root.class, RETURNS_DEEP_STUBS);
        var criterios = mock(CriteriaBuilder.class);
        var tecnico = mock(Predicate.class);
        var termo = mock(Predicate.class);
        var categoria = mock(Predicate.class);
        var tecnicoETermo = mock(Predicate.class);
        var combinado = mock(Predicate.class);
        Expression<String> titulo = mock(Expression.class);
        Expression<String> descricao = mock(Expression.class);
        var tituloEncontrado = mock(Predicate.class);
        var descricaoEncontrada = mock(Predicate.class);
        var expressaoTecnico = raiz.get("tecnico").get("id");
        var expressaoCategoria = raiz.get("categoria");
        when(criterios.equal(expressaoTecnico, tecnicoId)).thenReturn(tecnico);
        when(criterios.lower(raiz.get("titulo"))).thenReturn(titulo);
        when(criterios.lower(raiz.get("descricao"))).thenReturn(descricao);
        when(criterios.like(titulo, "%pc!!!%!_%", '!')).thenReturn(tituloEncontrado);
        when(criterios.like(descricao, "%pc!!!%!_%", '!')).thenReturn(descricaoEncontrada);
        when(criterios.or(tituloEncontrado, descricaoEncontrada)).thenReturn(termo);
        when(expressaoCategoria.in(categorias)).thenReturn(categoria);
        when(criterios.and(tecnico, termo)).thenReturn(tecnicoETermo);
        when(criterios.and(tecnicoETermo, categoria)).thenReturn(combinado);
        var paginacao = PageRequest.of(0, 10,
                Sort.by(Sort.Order.asc("preco"), Sort.Order.desc("dataCriacao"), Sort.Order.asc("id")));
        when(repository.findAll(ArgumentMatchers.<Specification<PedidosEntity>>any(), eq(paginacao)))
                .thenAnswer(invocation -> {
                    Specification<PedidosEntity> filtros = invocation.getArgument(0);
                    assertSame(combinado, filtros.toPredicate(raiz, null, criterios));
                    return Page.empty(paginacao);
                });

        assertTrue(service.buscar(" PC!%_ ", tecnicoId, categorias, Sort.Direction.ASC, 0, 10).isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void deveFiltrarMeusPedidosPeloIdDoUsuarioEStatusPendente() {
        var usuarioId = UUID.randomUUID();
        Root<PedidosEntity> raiz = mock(Root.class, RETURNS_DEEP_STUBS);
        var criterios = mock(CriteriaBuilder.class);
        var usuario = mock(Predicate.class);
        var pendente = mock(Predicate.class);
        var combinado = mock(Predicate.class);
        when(criterios.equal(raiz.get("tecnico").get("usuario").get("id"), usuarioId)).thenReturn(usuario);
        when(criterios.equal(raiz.get("status"), Status.PENDENTE)).thenReturn(pendente);
        when(criterios.and(usuario, pendente)).thenReturn(combinado);
        when(repository.findAll(ArgumentMatchers.<Specification<PedidosEntity>>any(), any(PageRequest.class)))
                .thenAnswer(invocation -> {
                    Specification<PedidosEntity> filtros = invocation.getArgument(0);
                    assertSame(combinado, filtros.toPredicate(raiz, null, criterios));
                    return Page.empty();
                });

        assertTrue(service.buscarPorUsuarioTecnico(usuarioId, null, null, null, 0, 10).isEmpty());
    }

    @Test
    void deveRejeitarPaginaNegativaETamanhoZero() {
        assertThrows(AcaoInvalida.class, () -> service.buscar(null, null, null, null, -1, 10));
        assertThrows(AcaoInvalida.class, () -> service.buscarPorUsuarioTecnico(pedidoId, null, null, null, 0, 0));
        verifyNoInteractions(repository);
    }

    @Test
    void deveAtualizarPedidoVinculandoTecnicoOuRemovendoVinculo() {
        var pedido = pedido();
        var tecnico = new TecnicoEntity();
        tecnico.setId(UUID.randomUUID());
        when(repository.findById(pedidoId)).thenReturn(Optional.of(pedido));
        when(tecnicos.findById(tecnico.getId())).thenReturn(Optional.of(tecnico));
        when(repository.saveAndFlush(pedido)).thenReturn(pedido);
        var comTecnico = atualizacao(tecnico.getId());
        var semTecnico = atualizacao(null);

        var atualizado = service.atualizar(pedidoId, comTecnico);
        assertEquals(tecnico.getId(), atualizado.tecnicoId());
        assertEquals(comTecnico.titulo(), atualizado.titulo());
        assertNull(service.atualizar(pedidoId, semTecnico).tecnicoId());

        verify(validacao).validar(comTecnico, pedidoId);
        verify(validacao).validar(semTecnico, pedidoId);
        verify(tecnicos).findById(tecnico.getId());
        verifyNoMoreInteractions(tecnicos);
    }

    @Test
    void deveRejeitarAtualizacaoComTecnicoInexistente() {
        var pedido = pedido();
        when(repository.findById(pedidoId)).thenReturn(Optional.of(pedido));

        assertThrows(NaoEncontrado.class, () -> service.atualizar(pedidoId, atualizacao(UUID.randomUUID())));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void deveInterromperAtualizacaoInvalidaAntesDeAlterarPedido() {
        var pedido = pedido();
        when(repository.findById(pedidoId)).thenReturn(Optional.of(pedido));
        var dto = atualizacao(UUID.randomUUID());
        doThrow(new RegistroDuplicado("Pedido duplicado.")).when(validacao).validar(dto, pedidoId);

        assertThrows(RegistroDuplicado.class, () -> service.atualizar(pedidoId, dto));
        assertEquals("Reparo", pedido.getTitulo());
        verifyNoInteractions(tecnicos);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void deveGravarPedidoProntoAntesDeAvisarCliente() {
        var pedido = pedidoParaConfirmar(Status.PENDENTE);
        when(repository.saveAndFlush(pedido)).thenReturn(pedido);

        assertEquals(Status.PRONTO, service.confirmar(pedidoId).status());

        var ordem = inOrder(repository, email);
        ordem.verify(repository).saveAndFlush(pedido);
        ordem.verify(email).enviarPedidoPronto(pedido);
    }

    @ParameterizedTest
    @EnumSource(value = Status.class, names = "PENDENTE", mode = EnumSource.Mode.EXCLUDE)
    void deveRejeitarConfirmacaoDeStatusNaoPendente(Status status) {
        var pedido = pedidoParaConfirmar(status);

        assertThrows(AcaoInvalida.class, () -> service.confirmar(pedidoId));
        assertEquals(status, pedido.getStatus());
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(email);
    }

    @Test
    void deveRejeitarConfirmacaoDePedidoInexistente() {
        assertThrows(NaoEncontrado.class, () -> service.confirmar(pedidoId));
        verifyNoInteractions(email);
    }

    @Test
    void devePropagarFalhaAoAvisarCliente() {
        var pedido = pedidoParaConfirmar(Status.PENDENTE);
        when(repository.saveAndFlush(pedido)).thenReturn(pedido);
        doThrow(new MailSendException("SMTP indisponível")).when(email).enviarPedidoPronto(pedido);

        assertThrows(MailSendException.class, () -> service.confirmar(pedidoId));
    }

    @Test
    void deveExcluirPedidoLocalizado() {
        var pedido = pedido();
        when(repository.findById(pedidoId)).thenReturn(Optional.of(pedido));

        service.excluir(pedidoId);

        verify(repository).delete(pedido);
    }

    private PedidosEntity pedido() {
        var pedido = new PedidosEntity();
        pedido.setId(pedidoId);
        pedido.setTitulo("Reparo");
        return pedido;
    }

    private PedidosEntity pedidoParaConfirmar(Status status) {
        var pedido = pedido();
        pedido.setStatus(status);
        when(repository.findForUpdateById(pedidoId)).thenReturn(Optional.of(pedido));
        return pedido;
    }

    private AtualizarPedidoDTO atualizacao(UUID tecnicoId) {
        return new AtualizarPedidoDTO("Novo título", "Nova descrição", null, Origem.EMAIL, tecnicoId,
                "Maria", "maria@example.com", BigDecimal.TEN, Categoria.HARDWARE);
    }
}
