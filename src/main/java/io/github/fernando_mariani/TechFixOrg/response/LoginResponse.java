package io.github.fernando_mariani.TechFixOrg.response;

import io.swagger.v3.oas.annotations.media.Schema;
@Schema(description = "Token de acesso JWT. Envie-o no cabeçalho Authorization com o prefixo Bearer.")
public record LoginResponse(
        @Schema(description = "JWT emitido no login, com validade de três dias.")
        String token
) {
}
