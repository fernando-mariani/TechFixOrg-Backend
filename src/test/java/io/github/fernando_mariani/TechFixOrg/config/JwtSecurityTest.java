package io.github.fernando_mariani.TechFixOrg.config;

import io.github.fernando_mariani.TechFixOrg.controller.PedidosController;
import io.github.fernando_mariani.TechFixOrg.controller.AdminController;
import io.github.fernando_mariani.TechFixOrg.controller.AuthController;
import io.github.fernando_mariani.TechFixOrg.controller.GerenteController;
import io.github.fernando_mariani.TechFixOrg.controller.TecnicoController;
import io.github.fernando_mariani.TechFixOrg.controller.UsuariosController;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.entity.TecnicoEntity;
import io.github.fernando_mariani.TechFixOrg.enums.Role;
import io.github.fernando_mariani.TechFixOrg.mapper.UsuariosMapperImpl;
import io.github.fernando_mariani.TechFixOrg.service.AdminService;
import io.github.fernando_mariani.TechFixOrg.service.AuthService;
import io.github.fernando_mariani.TechFixOrg.service.GerenteService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.MediaType;
import io.github.fernando_mariani.TechFixOrg.entity.UsuariosEntity;
import io.github.fernando_mariani.TechFixOrg.repository.UsuariosRepository;
import io.github.fernando_mariani.TechFixOrg.repository.TecnicoRepository;
import io.github.fernando_mariani.TechFixOrg.repository.TokenRevogadoRepository;
import io.github.fernando_mariani.TechFixOrg.service.PedidosService;
import io.github.fernando_mariani.TechFixOrg.service.TokenService;
import io.github.fernando_mariani.TechFixOrg.service.TokenBlacklistService;
import io.github.fernando_mariani.TechFixOrg.service.TecnicoService;
import io.github.fernando_mariani.TechFixOrg.service.TokenTecnicoService;
import io.github.fernando_mariani.TechFixOrg.service.UsuarioDetailsService;
import io.github.fernando_mariani.TechFixOrg.service.UsuariosService;
import io.github.fernando_mariani.TechFixOrg.validations.UsuariosValidation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@WebMvcTest(controllers = {PedidosController.class, AdminController.class, TecnicoController.class,
        UsuariosController.class, AuthController.class, GerenteController.class},
        properties = "security.jwt.secret=segredo-de-testes-com-pelo-menos-32-bytes")
@Import({SecurityConfiguration.class, JwtConfiguration.class, JwtUserAuthenticationConverter.class,
        UsuarioDetailsService.class, TokenService.class, TokenBlacklistService.class, TecnicoService.class,
        UsuariosService.class, UsuariosMapperImpl.class, UsuariosValidation.class,
        io.github.fernando_mariani.TechFixOrg.service.RateLimitService.class})
class JwtSecurityTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private TokenService tokenService;
    @MockitoBean
    private PedidosService pedidosService;
    @MockitoBean
    private AdminService adminService;
    @MockitoBean
    private GerenteService gerenteService;
    @MockitoBean
    private UsuariosRepository repository;
    @MockitoBean
    private TecnicoRepository tecnicoRepository;
    @MockitoBean
    private TokenTecnicoService tokenTecnicoService;
    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private TokenRevogadoRepository tokenRevogadoRepository;

    @Test
    void deveReceberCadastroDeTecnicoPorConviteSemAutenticacao() throws Exception {
        UUID id = UUID.randomUUID();
        String token = "convite";
        var usuario = usuarioExcluido(id);
        when(tokenTecnicoService.confirmar(token, id)).thenReturn(usuario);

        mvc.perform(post("/tecnico").queryParam("id", id.toString()).queryParam("token", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categorias\":[\"REDE\"]}"))
                .andExpect(status().isCreated());

        verify(tokenTecnicoService).confirmar(token, id);
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void deveConsultarDadosDoUsuarioAutenticado(Role role) throws Exception {
        var usuario = usuarioExcluido(UUID.randomUUID());
        usuario.setSenha("hash");
        usuario.setRole(role);
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));

        mvc.perform(get("/usuarios/me")
                        .header("Authorization", "Bearer " + tokenService.gerar(usuario).getTokenValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(usuario.getId().toString()))
                .andExpect(jsonPath("$.nome").value(usuario.getNome()))
                .andExpect(jsonPath("$.email").value(usuario.getEmail()))
                .andExpect(jsonPath("$.role").value(role.name()))
                .andExpect(jsonPath("$.senha").doesNotExist());
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void deveConsultarPerfilPeloIdDoJwtSomenteParaTecnico(Role role) throws Exception {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail("tecnico@example.com");
        usuario.setNome("Maria");
        usuario.setSenha("hash");
        usuario.setRole(role);
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        String token = tokenService.gerar(usuario).getTokenValue();

        var tecnico = new TecnicoEntity();
        tecnico.setUsuario(usuario);
        tecnico.setNome("Maria");
        tecnico.setCategorias(new Categoria[]{Categoria.HARDWARE, Categoria.REDE});
        when(tecnicoRepository.findByUsuarioId(usuario.getId())).thenReturn(Optional.of(tecnico));

        var resposta = mvc.perform(get("/tecnico/me").header("Authorization", "Bearer " + token));

        if (role == Role.TECNICO) {
            resposta.andExpect(status().isOk())
                    .andExpect(jsonPath("$.email").value(usuario.getEmail()))
                    .andExpect(jsonPath("$.nome").value("Maria"))
                    .andExpect(jsonPath("$.categorias[0]").value("HARDWARE"))
                    .andExpect(jsonPath("$.categorias[1]").value("REDE"));
            verify(tecnicoRepository).findByUsuarioId(usuario.getId());
        } else {
            resposta.andExpect(status().isForbidden());
            verifyNoInteractions(tecnicoRepository);
        }
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void devePermitirAdministracaoSomenteParaAdmin(Role role) throws Exception {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail("admin@example.com");
        usuario.setNome("Admin");
        usuario.setSenha("hash");
        usuario.setRole(role);
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        String token = tokenService.gerar(usuario).getTokenValue();
        UUID alvo = UUID.randomUUID();
        int esperado = role == Role.ADMIN ? 200 : 403;

        mvc.perform(patch("/admin/usuarios/{id}/verificar", alvo)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().is(esperado));
        mvc.perform(patch("/admin/usuarios/{id}/role", alvo)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"GERENTE\"}"))
                .andExpect(status().is(esperado));

        if (role == Role.ADMIN) {
            verify(adminService).verificarUsuario(alvo);
            verify(adminService).atualizarRole(alvo,
                    new io.github.fernando_mariani.TechFixOrg.dto.AtualizarRoleDTO(Role.GERENTE));
        } else {
            verifyNoInteractions(adminService);
        }
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void devePermitirAtribuicaoDePedidosSomenteParaAdminEGerente(Role role) throws Exception {
        var usuario = usuarioExcluido(UUID.randomUUID());
        usuario.setSenha("hash");
        usuario.setRole(role);
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        String bearer = "Bearer " + tokenService.gerar(usuario).getTokenValue();
        UUID pedidoId = UUID.randomUUID();
        UUID tecnicoId = UUID.randomUUID();
        boolean podeAtribuir = role == Role.ADMIN || role == Role.GERENTE;

        mvc.perform(get("/gerente/tecnicos").header("Authorization", bearer))
                .andExpect(status().is(podeAtribuir ? 200 : 403));
        mvc.perform(patch("/gerente/pedido/atribuir/{id}", pedidoId)
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"tecnicoId":"%s","preco":125.90}
                                """.formatted(tecnicoId)))
                .andExpect(status().is(podeAtribuir ? 200 : 403));

        if (podeAtribuir) {
            verify(gerenteService).listarTecnicos();
            verify(gerenteService).atribuirPedido(eq(pedidoId), any());
        } else {
            verifyNoInteractions(gerenteService);
        }
    }

    @Test
    void deveCriarUmaUnicaAuthoritySemPrefixo() {
        var usuario = new UsuariosEntity();
        usuario.setEmail("usuario@example.com");
        usuario.setSenha("hash");
        when(repository.findByEmailIgnoreCase(usuario.getEmail())).thenReturn(Optional.of(usuario));
        var details = new UsuarioDetailsService(repository).loadUserByUsername(usuario.getEmail());
        org.junit.jupiter.api.Assertions.assertEquals(List.of("USER"),
                details.getAuthorities().stream().map(a -> a.getAuthority()).toList());
    }

    @Test
    void deveRejeitarRequisicaoSemToken() throws Exception {
        mvc.perform(get("/pedidos")).andExpect(status().isUnauthorized());
        mvc.perform(get("/gerente/tecnicos")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/gerente/pedido/atribuir/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/tecnico/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/usuarios/me")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/logout")).andExpect(status().isUnauthorized());
        verifyNoInteractions(pedidosService);
        verifyNoInteractions(tecnicoRepository);
    }

    @Test
    void deveRevogarSomenteOTokenEnviadoNoLogout() throws Exception {
        var usuario = usuarioExcluido(UUID.randomUUID());
        usuario.setSenha("hash");
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        var token = tokenService.gerar(usuario);
        var outraSessao = tokenService.gerar(usuario);
        String bearer = "Bearer " + token.getTokenValue();
        var tokensRevogados = new HashSet<String>();
        when(tokenRevogadoRepository.existsById(anyString()))
                .thenAnswer(chamada -> tokensRevogados.contains(chamada.getArgument(0, String.class)));
        doAnswer(chamada -> {
            tokensRevogados.add(chamada.getArgument(0, String.class));
            return null;
        }).when(tokenRevogadoRepository).inserirSeAusente(anyString(), any(Instant.class));

        mvc.perform(get("/usuarios/me").header("Authorization", bearer))
                .andExpect(status().isOk());
        mvc.perform(post("/auth/logout").header("Authorization", bearer))
                .andExpect(status().isNoContent());
        mvc.perform(get("/usuarios/me").header("Authorization", bearer))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/usuarios/me").header("Authorization", "Bearer " + outraSessao.getTokenValue()))
                .andExpect(status().isOk());

        verify(tokenRevogadoRepository).inserirSeAusente(token.getId(), token.getExpiresAt());
    }

    @Test
    void deveRejeitarTokenInvalido() throws Exception {
        mvc.perform(get("/pedidos").header("Authorization", "Bearer invalido"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/usuarios/me").header("Authorization", "Bearer invalido"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(pedidosService, repository);
    }

    @Test
    void deveCarregarUserDetailsEPermitirTokenValido() throws Exception {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail("maria@example.com");
        usuario.setSenha("hash");
        usuario.setRole(Role.GERENTE);
        usuario.setNome("Maria");
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        when(pedidosService.listar()).thenReturn(List.of());
        String token = tokenService.gerar(usuario).getTokenValue();

        mvc.perform(get("/pedidos").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        verify(repository).findById(usuario.getId());
        verify(pedidosService).listar();
    }

    @ParameterizedTest
    @EnumSource(Role.class)
    void deveRestringirBuscasEUsarIdAutenticadoParaTecnico(Role role) throws Exception {
        var usuario = new UsuariosEntity();
        usuario.setId(UUID.randomUUID());
        usuario.setEmail("maria@example.com");
        usuario.setSenha("hash");
        usuario.setRole(role);
        usuario.setNome("Maria");
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        when(pedidosService.buscar(null, null, null, null, 0, 10)).thenReturn(Page.empty());
        when(pedidosService.buscarPorUsuarioTecnico(usuario.getId(), null, null, null, 0, 10))
                .thenReturn(Page.empty());

        String bearer = "Bearer " + tokenService.gerar(usuario).getTokenValue();
        boolean podeBuscarTodos = role == Role.ADMIN || role == Role.GERENTE;
        mvc.perform(get("/pedidos/busca").header("Authorization", bearer))
                .andExpect(status().is(podeBuscarTodos ? 200 : 403));
        mvc.perform(get("/pedidos/meus").header("Authorization", bearer)
                        .param("tecnico", UUID.randomUUID().toString()))
                .andExpect(status().is(role == Role.TECNICO ? 200 : 403));

        if (podeBuscarTodos) {
            verify(pedidosService).buscar(null, null, null, null, 0, 10);
        } else if (role == Role.TECNICO) {
            verify(pedidosService).buscarPorUsuarioTecnico(usuario.getId(), null, null, null, 0, 10);
        }
        verifyNoMoreInteractions(pedidosService);
    }

    @Test
    void deveAceitarVariasCategoriasNaBusca() throws Exception {
        var usuario = usuarioExcluido(UUID.randomUUID());
        usuario.setSenha("hash");
        usuario.setRole(Role.ADMIN);
        var categorias = List.of(Categoria.HARDWARE, Categoria.SOFTWARE);
        when(repository.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        when(pedidosService.buscar(null, null, categorias, null, 0, 10)).thenReturn(Page.empty());

        mvc.perform(get("/pedidos/busca")
                        .header("Authorization", "Bearer " + tokenService.gerar(usuario).getTokenValue())
                        .param("categoria", "HARDWARE", "SOFTWARE"))
                .andExpect(status().isOk());

        verify(pedidosService).buscar(null, null, categorias, null, 0, 10);
    }

    @Test
    void deveRejeitarTokenDeUsuarioExcluido() throws Exception {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        mvc.perform(get("/pedidos")
                        .header("Authorization", "Bearer " + tokenService.gerar(usuarioExcluido(id)).getTokenValue()))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(pedidosService);
    }

    private UsuariosEntity usuarioExcluido(UUID id) {
        var usuario = new UsuariosEntity();
        usuario.setId(id);
        usuario.setNome("Maria");
        usuario.setEmail("maria@example.com");
        return usuario;
    }
}

