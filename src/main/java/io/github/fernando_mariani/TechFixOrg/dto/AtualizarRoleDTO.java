package io.github.fernando_mariani.TechFixOrg.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import io.github.fernando_mariani.TechFixOrg.enums.Role;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Perfil de acesso a atribuir à conta.")
public record AtualizarRoleDTO(
        @Schema(description = "Perfil de destino. TECNICO dispara o envio do convite.", example = "TECNICO")
        @NotNull(message = "A role é obrigatória.") Role role
) {
}
