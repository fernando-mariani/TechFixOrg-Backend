package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.dto.LoginDTO;
import io.github.fernando_mariani.TechFixOrg.exceptions.CredenciaisInvalidas;
import io.github.fernando_mariani.TechFixOrg.exceptions.LimiteRequisicoes;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoVerificado;
import io.github.fernando_mariani.TechFixOrg.response.LoginResponse;
import io.github.fernando_mariani.TechFixOrg.service.AuthService;
import io.github.fernando_mariani.TechFixOrg.service.TokenBlacklistService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest extends ControllerTestSupport {

    private static final String LOGIN = """
            {"email":"maria@example.com","senha":"senha-segura"}
            """;
    private static final LoginDTO DTO = new LoginDTO("maria@example.com", "senha-segura");
    private static final String IP = "192.0.2.1";
    private final AuthService service = mock(AuthService.class);
    private final TokenBlacklistService tokens = mock(TokenBlacklistService.class);
    private final MockMvc mvc = mvc(new AuthController(service, tokens));

    @Test
    void deveAutenticarComDadosValidadosEIpDaRequisicao() throws Exception {
        when(service.login(DTO, IP)).thenReturn(new LoginResponse("jwt-de-teste"));

        mvc.perform(login())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("jwt-de-teste"));
        verify(service).login(DTO, IP);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{", "{\"email\":\"invalido\",\"senha\":\"senha-segura\"}"})
    void deveRejeitarLoginInvalidoAntesDeChamarService(String json) throws Exception {
        mvc.perform(post("/auth/login").contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service, tokens);
    }

    @Test
    void deveRetornarErroDeCredenciaisInvalidas() throws Exception {
        when(service.login(DTO, IP)).thenThrow(new CredenciaisInvalidas());

        mvc.perform(login()).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void deveRetornarErroDeContaNaoVerificada() throws Exception {
        when(service.login(DTO, IP)).thenThrow(new NaoVerificado());

        mvc.perform(login()).andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void deveRetornarTempoDeEsperaQuandoLimiteDeLoginForAtingido() throws Exception {
        when(service.login(DTO, IP)).thenThrow(new LimiteRequisicoes(15));

        mvc.perform(login())
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "15"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void deveRevogarJwtDoUsuarioAutenticadoAoEfetuarLogout() throws Exception {
        var jwt = autenticar(UUID.randomUUID());

        mvc.perform(post("/auth/logout")).andExpect(status().isNoContent());

        verify(tokens).revogar(jwt);
        verifyNoInteractions(service);
    }

    private MockHttpServletRequestBuilder login() {
        return post("/auth/login").contentType(APPLICATION_JSON).content(LOGIN)
                .with(request -> {
                    request.setRemoteAddr(IP);
                    return request;
                });
    }
}
