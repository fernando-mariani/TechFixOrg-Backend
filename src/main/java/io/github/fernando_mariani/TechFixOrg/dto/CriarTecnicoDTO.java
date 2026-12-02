package io.github.fernando_mariani.TechFixOrg.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

@Schema(description = "Especialidades selecionadas no cadastro técnico.")
public record CriarTecnicoDTO(
        @NotEmpty(message = "Selecione pelo menos uma categoria.")
        @Schema(description = "Informe ao menos uma categoria. No formulário, repita o campo para cada seleção.")
        List<@NotNull(message = "Informe uma categoria válida.") Categoria> categorias
) {
}
