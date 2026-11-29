package io.github.fernando_mariani.TechFixOrg.service;

import io.github.fernando_mariani.TechFixOrg.dto.CriarTecnicoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.entity.TecnicoEntity;
import io.github.fernando_mariani.TechFixOrg.entity.UsuariosEntity;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.repository.TecnicoRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TecnicoServiceTest {

    private final TecnicoRepository repository = mock(TecnicoRepository.class);
    private final TokenTecnicoService tokens = mock(TokenTecnicoService.class);
    private final TecnicoService service = new TecnicoService(repository, tokens);
    private final UUID usuarioId = UUID.randomUUID();
    private final String token = "convite";
    private final CriarTecnicoDTO dto = new CriarTecnicoDTO(
            List.of(Categoria.REDE, Categoria.HARDWARE, Categoria.REDE));

    @Test
    void deveBuscarPerfilPorIdDaConta() {
        var tecnico = new TecnicoEntity();
        tecnico.setUsuario(usuario());
        tecnico.setNome("João");
        tecnico.setCategorias(new Categoria[]{Categoria.REDE});
        when(repository.findByUsuarioId(usuarioId)).thenReturn(Optional.of(tecnico));

        var response = service.buscarPorUsuarioId(usuarioId);

        assertEquals("joao@example.com", response.email());
        assertEquals("João", response.nome());
        assertArrayEquals(new Categoria[]{Categoria.REDE}, response.categorias());
    }

    @Test
    void deveRejeitarPerfilInexistente() {
        assertThrows(NaoEncontrado.class, () -> service.buscarPorUsuarioId(usuarioId));
    }

    @Test
    void deveCriarTecnicoComCategoriasUnicasNaOrdemInformada() {
        var usuario = usuario();
        when(tokens.confirmar(token, usuarioId)).thenReturn(usuario);

        service.criar(usuarioId, token, dto);

        var captor = ArgumentCaptor.forClass(TecnicoEntity.class);
        var ordem = inOrder(tokens, repository);
        ordem.verify(tokens).confirmar(token, usuarioId);
        ordem.verify(repository).findByUsuarioId(usuarioId);
        ordem.verify(repository).save(captor.capture());
        var tecnico = captor.getValue();
        assertSame(usuario, tecnico.getUsuario());
        assertEquals(usuario.getNome(), tecnico.getNome());
        assertArrayEquals(new Categoria[]{Categoria.REDE, Categoria.HARDWARE}, tecnico.getCategorias());
    }

    @Test
    void deveRejeitarCadastroDeTecnicoDuplicado() {
        when(tokens.confirmar(token, usuarioId)).thenReturn(usuario());
        when(repository.findByUsuarioId(usuarioId)).thenReturn(Optional.of(new TecnicoEntity()));

        assertThrows(RegistroDuplicado.class, () -> service.criar(usuarioId, token, dto));
        verify(repository, never()).save(any());
    }

    @Test
    void deveInterromperCadastroComConviteInvalido() {
        when(tokens.confirmar(token, usuarioId)).thenThrow(new AcaoInvalida("Convite inválido."));

        assertThrows(AcaoInvalida.class, () -> service.criar(usuarioId, token, dto));
        verifyNoInteractions(repository);
    }

    private UsuariosEntity usuario() {
        var usuario = new UsuariosEntity();
        usuario.setId(usuarioId);
        usuario.setNome("João");
        usuario.setEmail("joao@example.com");
        return usuario;
    }
}
