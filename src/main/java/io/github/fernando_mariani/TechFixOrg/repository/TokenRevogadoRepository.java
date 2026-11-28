package io.github.fernando_mariani.TechFixOrg.repository;

import io.github.fernando_mariani.TechFixOrg.entity.TokenRevogadoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface TokenRevogadoRepository extends JpaRepository<TokenRevogadoEntity, String> {

    @Modifying
    @Query(value = """
            INSERT INTO jwt_blacklist (token_id, expira_em)
            VALUES (:tokenId, :expiraEm)
            ON CONFLICT (token_id) DO NOTHING
            """, nativeQuery = true)
    void inserirSeAusente(@Param("tokenId") String tokenId, @Param("expiraEm") Instant expiraEm);

    @Modifying
    @Query("DELETE FROM TokenRevogadoEntity token WHERE token.expiraEm < :agora")
    void excluirExpirados(@Param("agora") Instant agora);
}
