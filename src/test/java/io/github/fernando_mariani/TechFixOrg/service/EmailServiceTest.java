package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity;
import io.github.fernando_mariani.TechFixOrg.entity.TecnicoEntity;
import io.github.fernando_mariani.TechFixOrg.entity.TokenTecnicoEntity;
import io.github.fernando_mariani.TechFixOrg.entity.UsuariosEntity;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.repository.PedidosRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.MailPreparationException;
import jakarta.mail.Session;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;
import io.github.fernando_mariani.TechFixOrg.entity.ConfirmacaoPedidoEntity;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.util.Properties;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final PedidosRepository repository = mock(PedidosRepository.class);
    private final ConfirmacaoPedidoService confirmacaoService = mock(ConfirmacaoPedidoService.class);
    private final TokenTecnicoService tokenTecnicoService = mock(TokenTecnicoService.class);
    private final EmailService service = new EmailService(mailSender, repository, "techfix@example.com",
            confirmacaoService, "https://api.example.com/", tokenTecnicoService);

    @BeforeEach
    void configurarMensagem() {
        when(mailSender.createMimeMessage()).thenAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
        var confirmacao = new ConfirmacaoPedidoEntity();
        confirmacao.setTokenHash("a".repeat(64));
        when(confirmacaoService.criar(any())).thenReturn(confirmacao);
    }

    @Test
    void deveEnviarDetalhesAoClienteComPrecoFormatado() throws Exception {
        var pedido = pedido();
        when(repository.findById(pedido.getId())).thenReturn(Optional.of(pedido));

        service.enviarDetalhesPedido(pedido.getId());

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        var mensagem = captor.getValue();
        assertEquals("techfix@example.com", mensagem.getFrom()[0].toString());
        assertEquals("maria@example.com", mensagem.getAllRecipients()[0].toString());
        assertTrue(mensagem.getSubject().contains(pedido.getId().toString()));
        assertTrue(conteudo(mensagem).contains("Olá, Maria!"));
        assertTrue(conteudo(mensagem).contains("Computador não liga"));
        assertTrue(conteudo(mensagem).contains("Técnico responsável: João"));
        assertTrue(conteudo(mensagem).contains("R$"));
        assertTrue(conteudo(mensagem).contains("150,50"));
        String corpo = conteudo(mensagem);
        assertTrue(corpo.contains("Confirme seu pedido aqui!"));
        assertTrue(corpo.contains("href=\"https://api.example.com/confirmacao-pedido/confirmar?token="
                + "a".repeat(64) + "&amp;pedidoId=" + pedido.getId() + "\""));
        verify(confirmacaoService).criar(pedido.getId());
    }

    @Test
    void deveEnviarConviteAoEmailCadastradoComTokenDoUsuario() throws Exception {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        usuario.setNome("João");
        usuario.setEmail("joao@example.com");
        var token = new TokenTecnicoEntity();
        token.setUsuario(usuario);
        token.setTokenHash("b".repeat(64));
        when(tokenTecnicoService.criar(usuario.getId())).thenReturn(token);

        service.enviarConviteTecnico(usuario.getId());

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        var mensagem = captor.getValue();
        assertEquals(usuario.getEmail(), mensagem.getAllRecipients()[0].toString());
        String corpo = conteudo(mensagem);
        assertTrue(corpo.contains("Concluir cadastro como técnico"));
        assertTrue(corpo.contains("href=\"https://api.example.com/tecnico/params?id="
                + usuario.getId() + "&amp;token=" + token.getTokenHash() + "\""));
    }

    @Test
    void deveAvisarTecnicoDoPedidoConfirmadoNoEmailCadastrado() throws Exception {
        var pedido = pedido();
        pedido.setStatus(PedidosEntity.Status.PENDENTE);
        pedido.setTitulo("Reparo <urgente>");
        var usuario = new UsuariosEntity();
        usuario.setEmail("joao@example.com");
        pedido.getTecnico().setUsuario(usuario);
        when(repository.findById(pedido.getId())).thenReturn(Optional.of(pedido));

        var dataSource = mock(DataSource.class);
        when(dataSource.getConnection()).thenAnswer(invocation -> mock(Connection.class));
        var gerenciador = new DataSourceTransactionManager(dataSource);
        var evento = new ConfirmacaoPedidoService.PedidoConfirmado(pedido.getId());
        try (var contexto = new AnnotationConfigApplicationContext()) {
            contexto.register(ConfiguracaoTransacional.class);
            contexto.registerBean(DataSourceTransactionManager.class, () -> gerenciador);
            contexto.registerBean(EmailService.class, () -> service);
            contexto.refresh();

            var transacao = new TransactionTemplate(gerenciador);
            transacao.executeWithoutResult(status -> {
                contexto.publishEvent(evento);
                status.setRollbackOnly();
            });
            verifyNoInteractions(mailSender);

            transacao.executeWithoutResult(status -> {
                contexto.publishEvent(evento);
                verifyNoInteractions(mailSender);
            });
        }

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        var mensagem = captor.getValue();
        assertEquals(usuario.getEmail(), mensagem.getAllRecipients()[0].toString());
        assertEquals("TechFixOrg - Novo pedido pendente", mensagem.getSubject());
        String corpo = conteudo(mensagem);
        assertTrue(corpo.contains("Olá, João!"));
        assertTrue(corpo.contains(pedido.getId().toString()));
        assertTrue(corpo.contains("Reparo &lt;urgente&gt;"));
    }

    @Test
    void deveRejeitarAvisoQuandoTecnicoNaoTemEmailCadastrado() {
        var pedido = pedido();
        var usuario = new UsuariosEntity();
        pedido.getTecnico().setUsuario(usuario);
        when(repository.findById(pedido.getId())).thenReturn(Optional.of(pedido));

        for (String email : new String[]{null, " "}) {
            usuario.setEmail(email);
            assertThrows(AcaoInvalida.class, () -> service.enviarPedidoPendenteAoTecnico(pedido.getId()));
        }
        verifyNoInteractions(mailSender);
    }

    @Test
    void deveRejeitarPedidoInexistente() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(NaoEncontrado.class, () -> service.enviarDetalhesPedido(id));
        assertThrows(NaoEncontrado.class, () -> service.enviarPedidoPendenteAoTecnico(id));
        verifyNoInteractions(mailSender);
    }

    @Test
    void deveRejeitarAgendamentoIncompleto() {
        for (String campo : new String[]{"tecnico", "nomeNulo", "tecnicoEmBranco", "preco", "emailNulo", "email"}) {
            var pedido = pedido();
            switch (campo) {
                case "tecnico" -> pedido.setTecnico(null);
                case "nomeNulo" -> pedido.getTecnico().setNome(null);
                case "tecnicoEmBranco" -> pedido.getTecnico().setNome(" ");
                case "preco" -> pedido.setPreco(null);
                case "emailNulo" -> pedido.setEmailCliente(null);
                case "email" -> pedido.setEmailCliente(" ");
            }
            when(repository.findById(pedido.getId())).thenReturn(Optional.of(pedido));
            assertThrows(AcaoInvalida.class, () -> service.enviarDetalhesPedido(pedido.getId()));
        }
        verifyNoInteractions(mailSender);
    }

    @Test
    void deveRejeitarConviteSemEmailCadastrado() {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        var token = new TokenTecnicoEntity();
        token.setUsuario(usuario);
        when(tokenTecnicoService.criar(usuario.getId())).thenReturn(token);

        for (String email : new String[]{null, " "}) {
            usuario.setEmail(email);
            assertThrows(AcaoInvalida.class, () -> service.enviarConviteTecnico(usuario.getId()));
        }
        verifyNoInteractions(mailSender);
    }

    @Test
    void deveRejeitarAvisoPendenteSemTecnicoOuSemConta() {
        var pedido = pedido();
        when(repository.findById(pedido.getId())).thenReturn(Optional.of(pedido));

        assertThrows(AcaoInvalida.class, () -> service.enviarPedidoPendenteAoTecnico(pedido.getId()));
        pedido.setTecnico(null);
        assertThrows(AcaoInvalida.class, () -> service.enviarPedidoPendenteAoTecnico(pedido.getId()));
        verifyNoInteractions(mailSender);
    }

    @Test
    void deveAvisarClienteQuandoPedidoEstiverPronto() throws Exception {
        var pedido = pedido();
        pedido.setTitulo("Reparo <finalizado>");

        service.enviarPedidoPronto(pedido);

        var captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        var mensagem = captor.getValue();
        assertEquals(pedido.getEmailCliente(), mensagem.getAllRecipients()[0].toString());
        assertEquals("TechFixOrg - Seu pedido está pronto", mensagem.getSubject());
        var corpo = conteudo(mensagem);
        assertTrue(corpo.contains("Olá, Maria!"));
        assertTrue(corpo.contains(pedido.getId().toString()));
        assertTrue(corpo.contains("Reparo &lt;finalizado&gt;"));
    }

    @Test
    void deveRejeitarAvisoDePedidoProntoSemEmailDoCliente() {
        var pedido = pedido();
        for (String email : new String[]{null, " "}) {
            pedido.setEmailCliente(email);
            assertThrows(AcaoInvalida.class, () -> service.enviarPedidoPronto(pedido));
        }
        verifyNoInteractions(mailSender);
    }

    @Test
    void deveConverterErroDePreparacaoDaMensagem() {
        var pedido = pedido();
        pedido.setEmailCliente("maria<");

        var erro = assertThrows(MailPreparationException.class, () -> service.enviarPedidoPronto(pedido));
        assertInstanceOf(jakarta.mail.MessagingException.class, erro.getCause());
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void devePropagarFalhaNoEnvio() {
        var pedido = pedido();
        when(repository.findById(pedido.getId())).thenReturn(Optional.of(pedido));
        doThrow(new MailSendException("SMTP indisponível")).when(mailSender).send(any(MimeMessage.class));
        assertThrows(MailSendException.class, () -> service.enviarDetalhesPedido(pedido.getId()));
    }

    private String conteudo(Part parte) throws Exception {
        var conteudo = parte.getContent();
        if (conteudo instanceof String texto) {
            return texto;
        }
        if (conteudo instanceof Multipart multipart) {
            var texto = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                texto.append(conteudo(multipart.getBodyPart(i)));
            }
            return texto.toString();
        }
        return "";
    }

    private PedidosEntity pedido() {
        var pedido = new PedidosEntity();
        pedido.setId(UUID.randomUUID());
        pedido.setNomeCliente("Maria");
        pedido.setEmailCliente("maria@example.com");
        pedido.setTitulo("Reparo");
        pedido.setDescricao("Computador não liga");
        var tecnico = new TecnicoEntity();
        tecnico.setNome("João");
        pedido.setTecnico(tecnico);
        pedido.setPreco(new BigDecimal("150.50"));
        return pedido;
    }

    @EnableTransactionManagement
    static class ConfiguracaoTransacional {
    }
}
