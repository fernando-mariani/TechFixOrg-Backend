package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.entity.TokenTecnicoEntity;
import io.github.fernando_mariani.TechFixOrg.entity.UsuariosEntity;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.repository.TokenTecnicoRepository;
import io.github.fernando_mariani.TechFixOrg.repository.UsuariosRepository;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TokenTecnicoServiceTest {

    private final TokenTecnicoRepository repository = mock(TokenTecnicoRepository.class);
    private final UsuariosRepository usuariosRepository = mock(UsuariosRepository.class);
    private final TokenTecnicoService service = new TokenTecnicoService(repository, usuariosRepository);

    @Test
    void deveCriarConviteNovoComTokenHexadecimalEValidadeDeCincoDias() {
        var usuario = new UsuariosEntity();
        var id = UUID.randomUUID();
        usuario.setId(id);
        when(usuariosRepository.findForUpdateById(id)).thenReturn(Optional.of(usuario));
        when(repository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var antes = OffsetDateTime.now().plusDays(5);

        var convite = service.criar(id);

        assertSame(usuario, convite.getUsuario());
        assertTrue(convite.getTokenHash().matches("[0-9a-f]{64}"));
        assertFalse(convite.getExpiraEm().isBefore(antes));
        assertFalse(convite.getExpiraEm().isAfter(OffsetDateTime.now().plusDays(5)));
        assertNull(convite.getConfirmadoEm());
        verify(repository).saveAndFlush(convite);
    }

    @Test
    void deveRejeitarConviteParaUsuarioInexistente() {
        assertThrows(NaoEncontrado.class, () -> service.criar(UUID.randomUUID()));
        verifyNoInteractions(repository);
    }

    @Test
    void deveConfirmarTokenValidoUmaVezEVerificarUsuario() {
        var token = tokenExistente(OffsetDateTime.now().plusDays(1));
        var usuario = token.getUsuario();
        when(repository.findFirstByTokenHash(token.getTokenHash())).thenReturn(Optional.of(token));

        assertSame(usuario, service.confirmar(token.getTokenHash(), usuario.getId()));
        assertTrue(usuario.getVerificado());
        assertNotNull(token.getConfirmadoEm());
        assertThrows(AcaoInvalida.class, () -> service.confirmar(token.getTokenHash(), usuario.getId()));
        verify(usuariosRepository).save(usuario);
        verify(repository).save(token);
    }

    @Test
    void deveRejeitarConfirmacaoDeTokenExpiradoDesconhecidoOuDeOutroUsuario() {
        var token = tokenExistente(OffsetDateTime.now().minusSeconds(1));
        var id = token.getUsuario().getId();
        when(repository.findFirstByTokenHash(token.getTokenHash())).thenReturn(Optional.of(token));

        assertThrows(AcaoInvalida.class, () -> service.confirmar(token.getTokenHash(), id));
        assertThrows(AcaoInvalida.class, () -> service.confirmar(token.getTokenHash(), UUID.randomUUID()));
        assertThrows(AcaoInvalida.class, () -> service.confirmar("desconhecido", id));
        assertNull(token.getConfirmadoEm());
        assertFalse(token.getUsuario().getVerificado());
        verify(usuariosRepository, never()).save(any());
        verify(repository, never()).save(any());
    }

    @Test
    void deveVerificarApenasTokenValidoNaoUsadoEDoUsuarioInformado() {
        var token = tokenExistente(OffsetDateTime.now().plusDays(1));
        var id = token.getUsuario().getId();
        var hash = token.getTokenHash();
        when(repository.findByTokenHash(hash)).thenReturn(Optional.of(token));

        assertTrue(service.verificarToken(hash, id));
        assertFalse(service.verificarToken("desconhecido", id));
        assertFalse(service.verificarToken(hash, UUID.randomUUID()));
        token.setExpiraEm(OffsetDateTime.now().minusSeconds(1));
        assertFalse(service.verificarToken(hash, id));
        token.setExpiraEm(OffsetDateTime.now().plusDays(1));
        token.setConfirmadoEm(OffsetDateTime.now());
        assertFalse(service.verificarToken(hash, id));
    }

    @Test
    void deveRejeitarTokenOuIdAusenteAntesDeConsultarRepositorio() {
        var id = UUID.randomUUID();
        for (String token : new String[]{null, " "}) {
            assertFalse(service.verificarToken(token, id));
            assertThrows(AcaoInvalida.class, () -> service.confirmar(token, id));
        }
        assertFalse(service.verificarToken("token", null));
        assertThrows(AcaoInvalida.class, () -> service.confirmar("token", null));
        verifyNoInteractions(repository, usuariosRepository);
    }

    @Test
    void deveRejeitarReemissaoEnquantoTokenEstiverValido() {
        var token = tokenExistente(OffsetDateTime.now().plusDays(1));

        assertThrows(RegistroDuplicado.class, () -> service.criar(token.getUsuario().getId()));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void deveSubstituirTokenExpiradoNoMesmoRegistro() {
        var token = tokenExistente(OffsetDateTime.now().minusDays(1));
        when(repository.saveAndFlush(token)).thenReturn(token);

        assertSame(token, service.criar(token.getUsuario().getId()));
        assertNotEquals("token-antigo", token.getTokenHash());
        assertTrue(token.getExpiraEm().isAfter(OffsetDateTime.now().plusDays(4)));
        assertNull(token.getConfirmadoEm());
        verify(repository).saveAndFlush(token);
    }

    private TokenTecnicoEntity tokenExistente(OffsetDateTime expiraEm) {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        var token = new TokenTecnicoEntity();
        token.setUsuario(usuario);
        token.setTokenHash("token-antigo");
        token.setExpiraEm(expiraEm);
        when(usuariosRepository.findForUpdateById(usuario.getId())).thenReturn(Optional.of(usuario));
        when(repository.findByUsuarioId(usuario.getId())).thenReturn(Optional.of(token));
        return token;
    }
}
