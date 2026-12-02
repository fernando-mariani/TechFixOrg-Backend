package io.github.fernando_mariani.TechFixOrg.config;

import io.github.fernando_mariani.TechFixOrg.service.AdminService;
import io.github.fernando_mariani.TechFixOrg.service.AuthService;
import io.github.fernando_mariani.TechFixOrg.service.ConfirmacaoPedidoService;
import io.github.fernando_mariani.TechFixOrg.service.EmailService;
import io.github.fernando_mariani.TechFixOrg.service.GerenteService;
import io.github.fernando_mariani.TechFixOrg.service.PedidosService;
import io.github.fernando_mariani.TechFixOrg.service.TecnicoService;
import io.github.fernando_mariani.TechFixOrg.service.TokenBlacklistService;
import io.github.fernando_mariani.TechFixOrg.service.TokenTecnicoService;
import io.github.fernando_mariani.TechFixOrg.service.UsuarioDetailsService;
import io.github.fernando_mariani.TechFixOrg.service.UsuariosService;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(properties = "integrations.google-forms.api-key=chave-de-teste")
@AutoConfigureMockMvc(addFilters = false)
@Import(OpenApiConfiguration.class)
@ImportAutoConfiguration({SpringDocConfiguration.class, SpringDocConfigProperties.class,
        SpringDocWebMvcConfiguration.class})
@MockitoBean(types = {AdminService.class, AuthService.class, ConfirmacaoPedidoService.class, EmailService.class,
        GerenteService.class, PedidosService.class, TecnicoService.class, TokenBlacklistService.class,
        TokenTecnicoService.class, UsuarioDetailsService.class, UsuariosService.class})
class OpenApiDocumentationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void documentaSegurancaRespostasEFormatosDoCadastroTecnico() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("TechFixOrg API"))
                .andExpect(jsonPath("$.paths.*.*.responses['500']", hasSize(25)))
                .andExpect(jsonPath("$.paths.*.*.responses['429']", hasSize(25)))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.integrationKey.name").value("X-Integration-Key"))
                .andExpect(jsonPath("$.paths['/admin/usuarios'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/auth/login'].post.responses['403'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/ErroResponse"))
                .andExpect(jsonPath("$.paths['/auth/logout'].post.responses['204'].content").doesNotExist())
                .andExpect(jsonPath("$.paths['/pedidos'].post.responses['201'].headers.Location").exists())
                .andExpect(jsonPath("$.paths['/pedidos'].post.responses['201'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/PedidosResponse"))
                .andExpect(jsonPath("$.paths['/pedidos/busca'].get.responses['429'].headers['Retry-After']").exists())
                .andExpect(jsonPath("$.paths['/pedidos/busca'].get.responses['200'].content['application/json'].schema")
                        .exists())
                .andExpect(jsonPath("$.paths['/integracoes/forms'].post.responses['401'].content").doesNotExist())
                .andExpect(jsonPath("$.paths['/confirmacao-pedido/confirmar'].post.parameters", hasSize(2)))
                .andExpect(jsonPath("$.paths['/confirmacao-pedido/confirmar'].post.requestBody"
                        + ".content['application/x-www-form-urlencoded']").exists())
                .andExpect(jsonPath("$.paths['/tecnico'].post.requestBody.content['application/json']").exists())
                .andExpect(jsonPath("$.paths['/tecnico'].post.requestBody"
                        + ".content['application/x-www-form-urlencoded'].schema['$ref']")
                        .value("#/components/schemas/CriarTecnicoDTO"))
                .andExpect(jsonPath("$.paths['/tecnico'].post.responses['201'].content['text/html']").exists())
                .andExpect(jsonPath("$.paths['/tecnico/params'].post.parameters", hasSize(2)))
                .andExpect(jsonPath("$.paths['/tecnico/params'].post.requestBody.content['application/json']").doesNotExist())
                .andExpect(jsonPath("$.paths['/tecnico/params'].post.requestBody.content['application/x-www-form-urlencoded']").exists());
    }
}
