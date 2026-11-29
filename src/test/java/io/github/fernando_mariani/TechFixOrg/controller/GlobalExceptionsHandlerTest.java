package io.github.fernando_mariani.TechFixOrg.controller;

import io.github.fernando_mariani.TechFixOrg.exceptions.AcaoInvalida;
import io.github.fernando_mariani.TechFixOrg.exceptions.CredenciaisInvalidas;
import io.github.fernando_mariani.TechFixOrg.exceptions.LimiteRequisicoes;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoEncontrado;
import io.github.fernando_mariani.TechFixOrg.exceptions.NaoVerificado;
import io.github.fernando_mariani.TechFixOrg.exceptions.RegistroDuplicado;
import io.github.fernando_mariani.TechFixOrg.response.ErroResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionsHandlerTest extends ControllerTestSupport {

    private final Runnable acao = mock(Runnable.class);
    private final MockMvc mvc = mvc(new Endpoint(acao));

    @ParameterizedTest
    @MethodSource("errosDeNegocio")
    void deveMapearErrosDeNegocioParaStatusECorpo(Caso caso) throws Exception {
        doThrow(caso.erro()).when(acao).run();

        mvc.perform(get("/endpoint"))
                .andExpect(status().is(caso.status()))
                .andExpect(jsonPath("$.status").value(caso.status()))
                .andExpect(jsonPath("$.mensagem").value(caso.erro().getMessage()));
    }

    static Stream<Caso> errosDeNegocio() {
        return Stream.of(
                new Caso(400, new AcaoInvalida("Ação inválida.")),
                new Caso(401, new CredenciaisInvalidas()),
                new Caso(403, new NaoVerificado()),
                new Caso(404, new NaoEncontrado("Registro não encontrado.")),
                new Caso(409, new RegistroDuplicado("Registro duplicado.")));
    }

    @Test
    void deveIncluirRetryAfterAoLimitarRequisicoes() throws Exception {
        doThrow(new LimiteRequisicoes(17)).when(acao).run();

        mvc.perform(get("/endpoint"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "17"))
                .andExpect(jsonPath("$.status").value(429));
    }

    @Test
    void deveOrdenarEDeduplicarMensagensDeValidacao() {
        var resultado = new BeanPropertyBindingResult(new Object(), "dto");
        resultado.addError(new FieldError("dto", "titulo", "Título inválido."));
        resultado.addError(new FieldError("dto", "descricao", "Campo obrigatório."));
        resultado.addError(new FieldError("dto", "categoria", "Campo obrigatório."));
        var erro = mock(MethodArgumentNotValidException.class);
        when(erro.getBindingResult()).thenReturn(resultado);

        ResponseEntity<ErroResponse> response = new GlobalExceptionsHandler().dadosInvalidos(erro);

        assertEquals(400, response.getStatusCode().value());
        assertEquals(new ErroResponse(400, "Campo obrigatório. Título inválido."), response.getBody());
    }

    @Test
    void deveRetornarMensagemGenericaParaFalhaInesperada() throws Exception {
        doThrow(new IllegalStateException("Detalhe interno")).when(acao).run();

        mvc.perform(get("/endpoint"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.mensagem").value(
                        "Ocorreu um erro interno ao processar a requisição. Tente novamente mais tarde."));
    }

    record Caso(int status, RuntimeException erro) {
    }

    @RestController
    static class Endpoint {
        private final Runnable acao;

        Endpoint(Runnable acao) {
            this.acao = acao;
        }

        @GetMapping("/endpoint")
        void executar() {
            acao.run();
        }
    }
}
