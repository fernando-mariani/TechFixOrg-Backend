package io.github.fernando_mariani.TechFixOrg.response;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;

@Schema(description = "Perfil técnico vinculado à conta autenticada.")
public record TecnicoResponse(
        String email,
        String nome,
        Categoria[] categorias
) {
}
