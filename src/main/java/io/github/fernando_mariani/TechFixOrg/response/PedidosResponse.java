package io.github.fernando_mariani.TechFixOrg.response;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Origem;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;

import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "Representação do pedido de conserto.")
public record PedidosResponse(
        UUID id,
        String titulo,
        String descricao,
        String imagem,
        Origem origem,
        @Schema(description = "UUID do perfil técnico, quando houver atribuição.")
        UUID tecnicoId,
        @Schema(description = "Nome do técnico responsável, quando houver atribuição.")
        String tecnico,
        LocalDateTime dataCriacao,
        String nomeCliente,
        String emailCliente,
        @Schema(description = "Preço do conserto, quando informado.")
        BigDecimal preco,
        Categoria categoria,
        @Schema(description = "Situação atual do pedido.", example = "AGUARDANDO_VERIFICACAO")
        Status status
) {
}
