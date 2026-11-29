package io.github.fernando_mariani.TechFixOrg.controller;

import org.junit.jupiter.api.AfterEach;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

abstract class ControllerTestSupport {

    MockMvc mvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionsHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
    }

    Jwt autenticar(UUID id) {
        var jwt = Jwt.withTokenValue("jwt-de-teste").header("alg", "HS256")
                .subject(id.toString()).build();
        var contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(new JwtAuthenticationToken(jwt));
        SecurityContextHolder.setContext(contexto);
        return jwt;
    }

    @AfterEach
    void limparAutenticacao() {
        SecurityContextHolder.clearContext();
    }
}
