package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.entity.ConfirmacaoPedidoEntity;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.repository.ConfirmacaoPedidoRepository;
import io.github.fernando_mariani.TechFixOrg.repository.PedidosRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConfirmacaoPedidoServiceTest {

    private final ConfirmacaoPedidoRepository repository = mock(ConfirmacaoPedidoRepository.class);
    private final PedidosRepository pedidosRepository = mock(PedidosRepository.class);
    private final ApplicationEventPublisher eventos = mock(ApplicationEventPublisher.class);
    private final ConfirmacaoPedidoService service = new ConfirmacaoPedidoService(repository, pedidosRepository, eventos);

    @Test
    void deveConfirmarPedidoEPublicarEventoUmaUnicaVez() {
        var confirmacao = confirmacaoValida();
        var pedidoId = confirmacao.getPedido().getId();

        service.confirmar("token", pedidoId);
        assertThrows(AcaoInvalida.class, () -> service.confirmar("token", pedidoId));

        assertEquals(PedidosEntity.Status.PENDENTE, confirmacao.getPedido().getStatus());
        assertNotNull(confirmacao.getConfirmadoEm());
        var ordem = inOrder(pedidosRepository, repository, eventos);
        ordem.verify(pedidosRepository).save(confirmacao.getPedido());
        ordem.verify(repository).save(confirmacao);
        ordem.verify(eventos).publishEvent(new ConfirmacaoPedidoService.PedidoConfirmado(pedidoId));
        verifyNoMoreInteractions(eventos);
    }

    @Test
    void deveRejeitarTokenDeOutroPedidoOuInexistente() {
        var confirmacao = confirmacaoValida();
        var outroPedido = new PedidosEntity();
        outroPedido.setId(UUID.randomUUID());
        when(pedidosRepository.findForUpdateById(outroPedido.getId())).thenReturn(Optional.of(outroPedido));

        assertThrows(AcaoInvalida.class, () -> service.confirmar("token", outroPedido.getId()));
        assertThrows(AcaoInvalida.class, () -> service.confirmar("outro", confirmacao.getPedido().getId()));
        assertThrows(AcaoInvalida.class, () -> service.confirmar("token", UUID.randomUUID()));

        assertNull(confirmacao.getConfirmadoEm());
        verify(pedidosRepository, never()).save(any());
        verify(repository, never()).save(any());
        verifyNoInteractions(eventos);
    }

    @Test
    void deveRejeitarConfirmacaoSemTokenOuIdAntesDeConsultarRepositorios() {
        assertThrows(AcaoInvalida.class, () -> service.confirmar(null, UUID.randomUUID()));
        assertThrows(AcaoInvalida.class, () -> service.confirmar(" ", UUID.randomUUID()));
        assertThrows(AcaoInvalida.class, () -> service.confirmar("token", null));
        verifyNoInteractions(repository, pedidosRepository, eventos);
    }

    @Test
    void deveRejeitarTokenExpiradoOuJaUtilizado() {
        var confirmacao = confirmacaoValida();
        confirmacao.setExpiraEm(OffsetDateTime.now().minusSeconds(1));
        assertThrows(AcaoInvalida.class, () -> service.confirmar("token", confirmacao.getPedido().getId()));

        confirmacao.setExpiraEm(OffsetDateTime.now().plusDays(1));
        confirmacao.setConfirmadoEm(OffsetDateTime.now());
        confirmacao.getPedido().setStatus(PedidosEntity.Status.PRONTO);
        assertThrows(AcaoInvalida.class, () -> service.confirmar("token", confirmacao.getPedido().getId()));
        assertEquals(PedidosEntity.Status.PRONTO, confirmacao.getPedido().getStatus());
        verify(pedidosRepository, never()).save(any());
        verify(repository, never()).save(any());
        verifyNoInteractions(eventos);
    }

    private ConfirmacaoPedidoEntity confirmacaoValida() {
        var pedido = new PedidosEntity();
        pedido.setId(UUID.randomUUID());
        pedido.setStatus(PedidosEntity.Status.AGUARDANDO_CONFIRMACAO);
        var confirmacao = new ConfirmacaoPedidoEntity();
        confirmacao.setPedido(pedido);
        confirmacao.setTokenHash("token");
        confirmacao.setExpiraEm(OffsetDateTime.now().plusDays(5));
        when(pedidosRepository.findForUpdateById(pedido.getId())).thenReturn(Optional.of(pedido));
        when(repository.findByTokenHash("token")).thenReturn(Optional.of(confirmacao));
        return confirmacao;
    }

    @Test
    void deveVerificarSeTokenPertenceAoPedidoInformado() {
        var pedido = new PedidosEntity();
        pedido.setId(UUID.randomUUID());
        var confirmacao = new ConfirmacaoPedidoEntity();
        confirmacao.setPedido(pedido);
        confirmacao.setTokenHash("token-salvo");
        when(repository.findByTokenHash("token-salvo")).thenReturn(Optional.of(confirmacao));

        assertTrue(service.verificarToken("token-salvo", pedido.getId()));
        assertFalse(service.verificarToken("token-salvo", UUID.randomUUID()));
        assertFalse(service.verificarToken("token-inexistente", pedido.getId()));
    }

    @Test
    void deveRetornarFalsoParaTokenOuPedidoAusente() {
        assertFalse(service.verificarToken(null, UUID.randomUUID()));
        assertFalse(service.verificarToken(" ", UUID.randomUUID()));
        assertFalse(service.verificarToken("token", null));
        verifyNoInteractions(repository);
    }

    @Test
    void deveCriarConfirmacaoComTokenAleatorioECincoDiasDeValidade() {
        var pedido = new PedidosEntity();
        pedido.setId(UUID.randomUUID());
        when(pedidosRepository.findForUpdateById(pedido.getId())).thenReturn(Optional.of(pedido));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var antes = OffsetDateTime.now().plusDays(5);

        var confirmacao = service.criar(pedido.getId());
        var outraConfirmacao = service.criar(pedido.getId());

        assertSame(pedido, confirmacao.getPedido());
        assertTrue(confirmacao.getTokenHash().matches("[0-9a-f]{64}"));
        assertNotEquals(confirmacao.getTokenHash(), outraConfirmacao.getTokenHash());
        assertFalse(confirmacao.getExpiraEm().isBefore(antes));
        assertFalse(confirmacao.getExpiraEm().isAfter(OffsetDateTime.now().plusDays(5)));
        assertNull(confirmacao.getConfirmadoEm());
        verify(repository).saveAndFlush(confirmacao);
    }

    @Test
    void deveRejeitarPedidoInexistente() {
        assertThrows(NaoEncontrado.class, () -> service.criar(UUID.randomUUID()));
        verifyNoInteractions(repository);
    }

    @Test
    void deveRejeitarConfirmacaoDuplicadaEnquantoTokenEstiverValido() {
        var confirmacao = confirmacaoValida();
        var id = confirmacao.getPedido().getId();
        when(pedidosRepository.findForUpdateById(id)).thenReturn(Optional.of(confirmacao.getPedido()));
        when(repository.findByPedidoId(id)).thenReturn(Optional.of(confirmacao));

        assertThrows(RegistroDuplicado.class, () -> service.criar(id));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void deveSubstituirTokenExpiradoNoMesmoRegistro() {
        var confirmacao = confirmacaoValida();
        var pedido = confirmacao.getPedido();
        confirmacao.setExpiraEm(OffsetDateTime.now().minusDays(1));
        when(pedidosRepository.findForUpdateById(pedido.getId())).thenReturn(Optional.of(pedido));
        when(repository.findByPedidoId(pedido.getId())).thenReturn(Optional.of(confirmacao));
        when(repository.saveAndFlush(confirmacao)).thenReturn(confirmacao);

        assertSame(confirmacao, service.criar(pedido.getId()));
        assertNotEquals("token", confirmacao.getTokenHash());
        assertTrue(confirmacao.getExpiraEm().isAfter(OffsetDateTime.now().plusDays(4)));
        assertNull(confirmacao.getConfirmadoEm());
        verify(repository).saveAndFlush(confirmacao);
    }
}
