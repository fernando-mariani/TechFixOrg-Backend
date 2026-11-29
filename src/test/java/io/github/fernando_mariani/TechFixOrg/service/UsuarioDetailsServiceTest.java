package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.entity.UsuariosEntity;
import io.github.fernando_mariani.TechFixOrg.enums.Role;
import io.github.fernando_mariani.TechFixOrg.repository.UsuariosRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UsuarioDetailsServiceTest {

    private final UsuariosRepository repository = mock(UsuariosRepository.class);
    private final UsuarioDetailsService service = new UsuarioDetailsService(repository);

    @Test
    void deveBuscarPorEmailSemDistinguirMaiusculas() {
        var usuario = usuario();
        when(repository.findByEmailIgnoreCase("MARIA@example.com")).thenReturn(Optional.of(usuario));

        conferirDados(usuario, service.loadUserByUsername("MARIA@example.com"));
    }

    @Test
    void deveBuscarPorId() {
        var usuario = usuario();
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));

        conferirDados(usuario, service.carregarPorId(usuario.getId()));
    }

    @Test
    void deveRejeitarContaInexistentePorEmailOuId() {
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("ausente@example.com"));
        assertThrows(UsernameNotFoundException.class, () -> service.carregarPorId(UUID.randomUUID()));
    }

    private void conferirDados(UsuariosEntity usuario, UserDetails dados) {
        assertEquals(usuario.getEmail(), dados.getUsername());
        assertEquals(usuario.getSenha(), dados.getPassword());
        assertEquals(List.of(usuario.getRole().name()),
                dados.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
    }

    private UsuariosEntity usuario() {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail("maria@example.com");
        usuario.setSenha("hash-armazenado");
        usuario.setRole(Role.GERENTE);
        return usuario;
    }
}
