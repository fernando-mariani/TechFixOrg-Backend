package io.github.fernando_mariani.TechFixOrg.response;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;

import java.util.UUID;

@Schema(description = "Cadastro técnico disponível para atribuição de pedidos.")
public record GerenteTecnicoResponse(UUID id, String nome, String email, Categoria[] categorias) {
}
