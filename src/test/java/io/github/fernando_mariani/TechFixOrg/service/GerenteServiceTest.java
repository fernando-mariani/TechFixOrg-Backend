package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.dto.AtribuirPedidoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Status;
import io.github.fernando_mariani.TechFixOrg.entity.TecnicoEntity;
import io.github.fernando_mariani.TechFixOrg.entity.UsuariosEntity;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.mapper.PedidosMapper;
import io.github.fernando_mariani.TechFixOrg.repository.PedidosRepository;
import io.github.fernando_mariani.TechFixOrg.repository.TecnicoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mapstruct.factory.Mappers;
import org.springframework.mail.MailSendException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GerenteServiceTest {

    private final TecnicoRepository tecnicos = mock(TecnicoRepository.class);
    private final PedidosRepository pedidos = mock(PedidosRepository.class);
    private final EmailService email = mock(EmailService.class);
    private final GerenteService service = new GerenteService(tecnicos, pedidos,
            Mappers.getMapper(PedidosMapper.class), email);
    private final UUID pedidoId = UUID.randomUUID();
    private final UUID tecnicoId = UUID.randomUUID();
    private final AtribuirPedidoDTO dto = new AtribuirPedidoDTO(new BigDecimal("120.50"), tecnicoId);

    @Test
    void deveListarTecnicosComEmailDaContaECategorias() {
        when(tecnicos.listarComUsuario()).thenReturn(List.of(tecnico()));

        var lista = service.listarTecnicos();

        assertEquals(1, lista.size());
        var response = lista.getFirst();
        assertEquals(tecnicoId, response.id());
        assertEquals("João", response.nome());
        assertEquals("joao@example.com", response.email());
        assertArrayEquals(new Categoria[]{Categoria.REDE}, response.categorias());
    }

    @Test
    void deveRetornarListaVaziaSemTecnicos() {
        when(tecnicos.listarComUsuario()).thenReturn(List.of());

        assertTrue(service.listarTecnicos().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = Status.class, names = {"AGUARDANDO_VERIFICACAO", "AGUARDANDO_CONFIRMACAO"})
    void deveGravarAtribuicaoAntesDeEnviarDetalhes(Status status) {
        var pedido = pedido(status);
        var tecnico = tecnico();
        when(tecnicos.findById(tecnicoId)).thenReturn(Optional.of(tecnico));
        when(pedidos.saveAndFlush(pedido)).thenReturn(pedido);

        var response = service.atribuirPedido(pedidoId, dto);

        assertSame(tecnico, pedido.getTecnico());
        assertEquals(tecnicoId, response.tecnicoId());
        assertEquals(dto.preco(), response.preco());
        assertEquals(Status.AGUARDANDO_CONFIRMACAO, response.status());
        var ordem = inOrder(pedidos, email);
        ordem.verify(pedidos).saveAndFlush(pedido);
        ordem.verify(email).enviarDetalhesPedido(pedidoId);
    }

    @ParameterizedTest
    @EnumSource(value = Status.class, names = {"PENDENTE", "PRONTO"})
    void deveRejeitarAtribuicaoDePedidoJaConfirmado(Status status) {
        var pedido = pedido(status);

        assertThrows(AcaoInvalida.class, () -> service.atribuirPedido(pedidoId, dto));
        assertEquals(status, pedido.getStatus());
        verifyNoInteractions(tecnicos, email);
        verify(pedidos, never()).saveAndFlush(any());
    }

    @Test
    void deveRejeitarPedidoInexistente() {
        assertThrows(NaoEncontrado.class, () -> service.atribuirPedido(pedidoId, dto));
        verifyNoInteractions(tecnicos, email);
        verify(pedidos, never()).saveAndFlush(any());
    }

    @Test
    void deveRejeitarTecnicoInexistente() {
        var pedido = pedido(Status.AGUARDANDO_VERIFICACAO);

        assertThrows(NaoEncontrado.class, () -> service.atribuirPedido(pedidoId, dto));
        assertNull(pedido.getTecnico());
        verifyNoInteractions(email);
        verify(pedidos, never()).saveAndFlush(any());
    }

    @Test
    void devePropagarFalhaAoEnviarDetalhes() {
        var pedido = pedido(Status.AGUARDANDO_VERIFICACAO);
        when(tecnicos.findById(tecnicoId)).thenReturn(Optional.of(tecnico()));
        when(pedidos.saveAndFlush(pedido)).thenReturn(pedido);
        doThrow(new MailSendException("SMTP indisponível")).when(email).enviarDetalhesPedido(pedidoId);

        assertThrows(MailSendException.class, () -> service.atribuirPedido(pedidoId, dto));
    }

    private PedidosEntity pedido(Status status) {
        var pedido = new PedidosEntity();
        pedido.setId(pedidoId);
        pedido.setStatus(status);
        when(pedidos.findForUpdateById(pedidoId)).thenReturn(Optional.of(pedido));
        return pedido;
    }

    private TecnicoEntity tecnico() {
        var usuario = new UsuariosEntity();
        usuario.setEmail("joao@example.com");
        var tecnico = new TecnicoEntity();
        tecnico.setId(tecnicoId);
        tecnico.setNome("João");
        tecnico.setUsuario(usuario);
        tecnico.setCategorias(new Categoria[]{Categoria.REDE});
        return tecnico;
    }
}
