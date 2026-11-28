package io.github.fernando_mariani.TechFixOrg.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "jwt_blacklist")
public class TokenRevogadoEntity {

    @Id
    @Column(name = "token_id", length = 64)
    private String tokenId;

    @Column(name = "expira_em", nullable = false, columnDefinition = "timestamp with time zone")
    private Instant expiraEm;
}
