package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.repository.TokenRevogadoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private final TokenRevogadoRepository repository;

    @Transactional
    public void revogar(Jwt jwt) {
        repository.inserirSeAusente(identificador(jwt), jwt.getExpiresAt());
    }

    public boolean estaRevogado(Jwt jwt) {
        return repository.existsById(identificador(jwt));
    }

    @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.DAYS)
    @Transactional
    public void limparExpirados() {
        repository.excluirExpirados(Instant.now());
    }

    private String identificador(Jwt jwt) {
        String id = jwt.getId();
        if (id != null) {
            return id;
        }

        // JWTs antigos não têm jti. O cabeçalho e o payload assinados dão um ID estável.
        String token = jwt.getTokenValue();
        String conteudoAssinado = token.substring(0, token.lastIndexOf('.'));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(conteudoAssinado.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 indisponível.", exception);
        }
    }
}
