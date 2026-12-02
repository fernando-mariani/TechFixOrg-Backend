package io.github.fernando_mariani.TechFixOrg.response;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.fernando_mariani.TechFixOrg.enums.Role;
import java.time.LocalDateTime;
import java.util.UUID;

@Schema(description = "Dados da conta e seu perfil de acesso.")
public record UsuariosResponse(
        UUID id,
        String nome,
        String email,
        Role role,
        @Schema(description = "Indica se a conta está liberada para login.", example = "false")
        Boolean verificado,
        LocalDateTime dataCriacao
) {
}
