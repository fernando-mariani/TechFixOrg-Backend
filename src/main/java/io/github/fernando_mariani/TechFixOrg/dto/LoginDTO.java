package io.github.fernando_mariani.TechFixOrg.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Credenciais de uma conta verificada.")
public record LoginDTO(
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 255, message = "O e-mail deve ter no máximo 255 caracteres.")
        @Schema(description = "E-mail da conta.", example = "ana@example.com")
        String email,
        @NotBlank(message = "A senha é obrigatória.")
        @Size(max = 72, message = "A senha deve ter no máximo 72 caracteres.")
        @Schema(description = "Senha da conta, com até 72 bytes em UTF-8.", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
        String senha
) {
}
