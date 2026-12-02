package io.github.fernando_mariani.TechFixOrg.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Origem;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;


@JsonIgnoreProperties(ignoreUnknown = true)
@Schema(description = "Dados obrigatórios para registrar um pedido de conserto.")
public record CriarPedidoDTO(
        @NotBlank(message = "O título é obrigatório.")
        @Size(max = 100, message = "O título deve ter no máximo 100 caracteres.")
        @Schema(description = "Título do pedido.", example = "Notebook não liga")
        String titulo,
        @NotBlank(message = "A descrição é obrigatória.")
        @Size(max = 300, message = "A descrição deve ter no máximo 300 caracteres.")
        @Schema(description = "Descrição do problema.", example = "O equipamento não apresenta sinal ao ligar.")
        String descricao,
        @NotNull(message = "A origem é obrigatória.")
        @Schema(description = "Canal de origem do pedido.", example = "FORMS")
        Origem origem,
        @NotBlank(message = "O nome do cliente é obrigatório.")
        @Size(max = 100, message = "O nome do cliente deve ter no máximo 100 caracteres.")
        @Schema(description = "Nome do cliente.", example = "Ana Silva")
        String nomeCliente,
        @NotBlank(message = "O e-mail do cliente é obrigatório.")
        @Email(message = "O e-mail do cliente deve ser válido.")
        @Size(max = 200, message = "O e-mail do cliente deve ter no máximo 200 caracteres.")
        @Schema(description = "E-mail de contato do cliente.", example = "ana@example.com")
        String emailCliente,
        @NotNull(message = "A categoria é obrigatória.")
        @Schema(description = "Categoria do conserto.", example = "HARDWARE")
        Categoria categoria
) {
}
