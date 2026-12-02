package io.github.fernando_mariani.TechFixOrg.response;

import io.swagger.v3.oas.annotations.media.Schema;
@Schema(description = "Erro retornado pela aplicação, com código HTTP e mensagem.")
public record ErroResponse(
        @Schema(description = "Código HTTP da resposta.", example = "400") int status,
        @Schema(description = "Mensagem sobre o motivo do erro.", example = "O título é obrigatório.") String mensagem) {
}
