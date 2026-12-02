package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.dto.CriarTecnicoDTO;
import io.github.fernando_mariani.TechFixOrg.entity.PedidosEntity.Categoria;
import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.response.TecnicoResponse;
import io.github.fernando_mariani.TechFixOrg.service.TecnicoService;
import io.github.fernando_mariani.TechFixOrg.service.TokenTecnicoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/tecnico")
@RequiredArgsConstructor
public class TecnicoController {

    private static final String FORMULARIO = carregarFormulario();
    private static final String OPCOES = Arrays.stream(Categoria.values())
            .map(categoria -> """
                    <label>
                        <input type="checkbox" name="categorias" value="%s">
                        <span>%s</span>
                    </label>
                    """.formatted(categoria.name(), categoria.name()))
            .collect(Collectors.joining());

    private final TecnicoService service;
    private final TokenTecnicoService tokenTecnicoService;

    @GetMapping("/me")
    public TecnicoResponse buscarMeuPerfil(@AuthenticationPrincipal Jwt jwt) {
        return service.buscarPorUsuarioId(UUID.fromString(jwt.getSubject()));
    }

    @GetMapping(value = "/params", produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> exibirFormulario(@RequestParam("id") UUID usuarioId,
                                                    @RequestParam("token") String token,
                                                    HttpServletRequest request) {
        if (!tokenTecnicoService.verificarToken(token, usuarioId)) {
            throw new AcaoInvalida("Convite inválido, expirado ou já utilizado.");
        }

        String acao = UriComponentsBuilder.fromPath(request.getContextPath())
                .path("/tecnico")
                .queryParam("id", "{id}")
                .queryParam("token", "{token}")
                .encode()
                .buildAndExpand(usuarioId, token)
                .toUriString();
        String pagina = FORMULARIO.replace("{{categorias}}", OPCOES)
                .replace("{{acao}}", HtmlUtils.htmlEscape(acao));

        return ResponseEntity.ok().header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer")
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .body(pagina);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> criarComJson(@RequestParam("id") UUID usuarioId,
                                             @RequestParam("token") String token,
                                             @Valid @RequestBody CriarTecnicoDTO dto) {
        service.criar(usuarioId, token, dto);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping(value = {"", "/params"}, consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<String> criar(@RequestParam("id") UUID usuarioId,
                                        @RequestParam("token") String token,
                                        @Valid @ModelAttribute CriarTecnicoDTO dto) {
        service.criar(usuarioId, token, dto);
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer")
                .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                .body("""
                        <!doctype html>
                        <html lang="pt-BR"><head><meta charset="UTF-8"><title>Cadastro concluído</title></head>
                        <body><main><h1>Cadastro de técnico concluído</h1></main></body>
                        </html>
                        """);
    }

    private static String carregarFormulario() {
        var recurso = new ClassPathResource("templates/cadastro-tecnico.html");
        try {
            return recurso.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("Não foi possível carregar o formulário de técnico.", exception);
        }
    }
}
