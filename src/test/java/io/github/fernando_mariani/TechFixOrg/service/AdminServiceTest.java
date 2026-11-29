package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.dto.AtualizarRoleDTO;
import io.github.fernando_mariani.TechFixOrg.entity.UsuariosEntity;
import io.github.fernando_mariani.TechFixOrg.enums.Role;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.mapper.UsuariosMapper;
import io.github.fernando_mariani.TechFixOrg.repository.UsuariosRepository;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.mail.MailSendException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminServiceTest {

    private final UsuariosRepository repository = mock(UsuariosRepository.class);
    private final EmailService emailService = mock(EmailService.class);
    private final AdminService service = new AdminService(repository, Mappers.getMapper(UsuariosMapper.class), emailService);

    @Test
    void deveListarUsuariosComPaginacaoEOrdemPadraoQuandoBuscaAusenteOuEmBranco() {
        var usuario = new UsuariosEntity();
        usuario.setNome("Maria");
        var pagina = PageRequest.of(1, 2, Sort.by("verificado", "nome", "id"));
        when(repository.findAll(pagina)).thenReturn(new PageImpl<>(List.of(usuario), pagina, 3));

        for (String busca : new String[]{null, "  "}) {
            var resultado = service.buscar(busca, 1, 2);
            assertEquals("Maria", resultado.getContent().getFirst().nome());
            assertEquals(3, resultado.getTotalElements());
        }
    }

    @Test
    void deveBuscarPorNomeOuEmailComTermoSemEspacosExternos() {
        var pagina = PageRequest.of(0, 5, Sort.by("verificado", "nome", "id"));
        when(repository.findByNomeContainingIgnoreCaseOrEmailContainingIgnoreCase("Maria", "Maria", pagina))
                .thenReturn(Page.empty(pagina));

        assertTrue(service.buscar(" Maria ", 0, 5).isEmpty());
        verify(repository).findByNomeContainingIgnoreCaseOrEmailContainingIgnoreCase("Maria", "Maria", pagina);
    }

    @Test
    void deveRejeitarPaginacaoInvalidaAntesDeConsultarRepositorio() {
        assertThrows(AcaoInvalida.class, () -> service.buscar(null, -1, 10));
        assertThrows(AcaoInvalida.class, () -> service.buscar(null, 0, 0));
        verifyNoInteractions(repository);
    }

    @Test
    void deveVerificarUsuarioSemAlterarRole() {
        var usuario = usuarioExistente();
        var response = service.verificarUsuario(usuario.getId());
        assertTrue(response.verificado());
        assertEquals(Role.USER, response.role());
        verify(repository).saveAndFlush(usuario);
        verifyNoInteractions(emailService);
    }

    @Test
    void deveAtualizarRoleEVerificarUsuarioSemEnviarConviteParaOutrasRoles() {
        for (Role role : Role.values()) {
            if (role == Role.TECNICO) {
                continue;
            }
            var usuario = usuarioExistente();
            var response = service.atualizarRole(usuario.getId(), new AtualizarRoleDTO(role));
            assertEquals(role, response.role());
            assertTrue(response.verificado());
            verify(repository).saveAndFlush(usuario);
        }
        verifyNoInteractions(emailService);
    }

    @Test
    void deveAtualizarRoleParaTecnicoVerificarUsuarioEEnviarConvite() {
        var usuario = usuarioExistente();
        var response = service.atualizarRole(usuario.getId(), new AtualizarRoleDTO(Role.TECNICO));
        assertEquals(Role.TECNICO, response.role());
        assertTrue(response.verificado());
        verify(emailService).enviarConviteTecnico(usuario.getId());
        verify(repository).saveAndFlush(usuario);
    }

    @Test
    void deveManterVerificacaoAoAtualizarUsuarioJaVerificado() {
        var usuario = usuarioExistente();
        usuario.setVerificado(true);

        assertTrue(service.atualizarRole(usuario.getId(), new AtualizarRoleDTO(Role.GERENTE)).verificado());
        verifyNoInteractions(emailService);
    }

    @Test
    void devePropagarFalhaDoConviteAntesDeSalvarRole() {
        var usuario = usuarioExistente();
        doThrow(new MailSendException("SMTP indisponível")).when(emailService).enviarConviteTecnico(usuario.getId());

        assertThrows(MailSendException.class,
                () -> service.atualizarRole(usuario.getId(), new AtualizarRoleDTO(Role.TECNICO)));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void deveRejeitarUsuarioInexistente() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(NaoEncontrado.class, () -> service.verificarUsuario(id));
        assertThrows(NaoEncontrado.class,
                () -> service.atualizarRole(id, new AtualizarRoleDTO(Role.TECNICO)));
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(emailService);
    }

    private UsuariosEntity usuarioExistente() {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        when(repository.saveAndFlush(usuario)).thenReturn(usuario);
        return usuario;
    }
}
