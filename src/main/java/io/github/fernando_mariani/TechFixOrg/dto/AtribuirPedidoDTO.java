package io.github.fernando_mariani.TechFixOrg.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Técnico e preço a atribuir ao pedido.")
public record AtribuirPedidoDTO(
        @NotNull(message = "O preço é obrigatório.")
        @DecimalMin(value = "0.00", message = "O preço não pode ser negativo.")
        @Digits(integer = 8, fraction = 2, message = "O preço deve ter no máximo 8 dígitos inteiros e 2 casas decimais.")
        @Schema(description = "Preço do conserto, com até oito dígitos inteiros e duas casas decimais.", example = "149.90")
        BigDecimal preco,

        @NotNull(message = "O ID do técnico é obrigatório.")
        @Schema(description = "UUID do cadastro técnico retornado por GET /gerente/tecnicos.")
        UUID tecnicoId
) {
}
