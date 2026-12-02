package io.github.fernando_mariani.TechFixOrg.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para cadastrar uma conta com perfil USER.")
public record UsuariosDTO(
        @NotBlank(message = "O nome é obrigatório.")
        @Size(max = 100, message = "O nome deve ter no máximo 100 caracteres.")
        @Schema(description = "Nome do usuário.", example = "Ana Silva")
        String nome,
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 255, message = "O e-mail deve ter no máximo 255 caracteres.")
        @Schema(description = "E-mail único da conta.", example = "ana@example.com")
        String email,
        @NotBlank(message = "A senha é obrigatória.")
        @Size(min = 8, max = 300, message = "A senha deve ter entre 8 e 300 caracteres.")
        @Schema(description = "Senha com pelo menos oito caracteres e até 72 bytes em UTF-8.", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
        String senha
) {
}
