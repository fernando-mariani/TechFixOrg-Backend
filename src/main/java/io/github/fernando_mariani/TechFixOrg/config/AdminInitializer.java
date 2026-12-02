package io.github.fernando_mariani.TechFixOrg.config;

import io.github.fernando_mariani.TechFixOrg.entity.UsuariosEntity;
import io.github.fernando_mariani.TechFixOrg.enums.Role;
import io.github.fernando_mariani.TechFixOrg.repository.UsuariosRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class AdminInitializer implements ApplicationRunner {

    private final UsuariosRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    @Value("${security.admin.email}")
    private String email;

    @Value("${security.admin.password}")
    private String password;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (repository.existsByRole(Role.ADMIN)) {
            return;
        }

        // Serializa a criação inicial entre instâncias conectadas ao mesmo banco.
        jdbcTemplate.execute("LOCK TABLE usuarios IN SHARE ROW EXCLUSIVE MODE");
        if (repository.existsByRole(Role.ADMIN)) {
            return;
        }

        String adminEmail = email.strip();
        if (adminEmail.isEmpty() || password.isBlank()) {
            throw new IllegalStateException("Configure ADMIN_EMAIL e ADMIN_PASSWORD para criar o administrador inicial.");
        }
        if (repository.existsByEmailIgnoreCase(adminEmail)) {
            throw new IllegalStateException("ADMIN_EMAIL já está em uso. Configure outro e-mail para o administrador inicial.");
        }

        UsuariosEntity admin = new UsuariosEntity();
        admin.setNome("Administrador");
        admin.setEmail(adminEmail);
        admin.setSenha(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN);
        admin.setVerificado(true);
        repository.save(admin);
    }
}
