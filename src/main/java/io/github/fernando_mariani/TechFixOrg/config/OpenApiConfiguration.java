package io.github.fernando_mariani.TechFixOrg.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(info = @Info(
        title = "TechFixOrg API",
        description = "API de gestão de pedidos de conserto, contas e técnicos. Use o botão Authorize "
                + "para informar o JWT nas rotas protegidas ou a chave na integração Google Forms. "
                + "As operações paginadas retornam content com os registros e page com os metadados. "
                + "A numeração das páginas começa em zero. Os erros de negócio retornam status e mensagem."))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT",
        description = "JWT obtido em POST /auth/login. Enviado em Authorization: Bearer <token>.")
@SecurityScheme(name = "integrationKey", type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.HEADER,
        paramName = "X-Integration-Key", description = "Chave configurada para a integração Google Forms.")
public class OpenApiConfiguration {
}
