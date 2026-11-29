package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.repository.TokenRevogadoRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.oauth2.jwt.Jwt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TokenBlacklistServiceTest {

    private final TokenRevogadoRepository repository = mock(TokenRevogadoRepository.class);
    private final TokenBlacklistService service = new TokenBlacklistService(repository);
    private final Instant expiraEm = Instant.parse("2030-01-01T00:00:00Z");

    @Test
    void deveRevogarEConsultarTokenPeloJti() {
        var jwt = Jwt.withTokenValue("cabecalho.payload.assinatura").header("alg", "HS256")
                .subject("usuario").jti("identificador").expiresAt(expiraEm).build();

        assertFalse(service.estaRevogado(jwt));
        service.revogar(jwt);
        verify(repository).inserirSeAusente("identificador", expiraEm);
        when(repository.existsById("identificador")).thenReturn(true);
        assertTrue(service.estaRevogado(jwt));
    }

    @Test
    void deveUsarIdentificadorEstavelParaTokensAntigosSemJti() throws Exception {
        var jwt = Jwt.withTokenValue("cabecalho.payload.assinatura").header("alg", "HS256")
                .subject("usuario").expiresAt(expiraEm).build();
        byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest("cabecalho.payload".getBytes(StandardCharsets.US_ASCII));
        var idEsperado = HexFormat.of().formatHex(hash);

        service.revogar(jwt);
        verify(repository).inserirSeAusente(idEsperado, expiraEm);
        when(repository.existsById(idEsperado)).thenReturn(true);
        assertTrue(service.estaRevogado(jwt));
    }

    @Test
    void deveInformarFalhaQuandoAlgoritmoDeHashEstiverIndisponivel() {
        var jwt = Jwt.withTokenValue("cabecalho.payload.assinatura").header("alg", "HS256")
                .subject("usuario").expiresAt(expiraEm).build();
        var causa = new NoSuchAlgorithmException("SHA-256");

        try (var algoritmos = mockStatic(MessageDigest.class)) {
            algoritmos.when(() -> MessageDigest.getInstance("SHA-256")).thenThrow(causa);

            var erro = assertThrows(IllegalStateException.class, () -> service.revogar(jwt));
            assertEquals("SHA-256 indisponível.", erro.getMessage());
            assertSame(causa, erro.getCause());
        }
        verifyNoInteractions(repository);
    }

    @Test
    void deveLimparRevogacoesExpiradasUsandoInstanteAtual() {
        var antes = Instant.now();

        service.limparExpirados();

        var captor = ArgumentCaptor.forClass(Instant.class);
        verify(repository).excluirExpirados(captor.capture());
        assertFalse(captor.getValue().isBefore(antes));
        assertFalse(captor.getValue().isAfter(Instant.now()));
    }
}
