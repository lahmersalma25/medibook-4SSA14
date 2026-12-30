package tn.esprit.medibook.utilisateurs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springdoc.core.configuration.SpringDocConfiguration;
import org.springdoc.core.properties.SpringDocConfigProperties;
import org.springdoc.webmvc.core.configuration.SpringDocWebMvcConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** La documentation lue par le Swagger unifié de la Gateway doit rester complète. */
@WebMvcTest(controllers = {UtilisateurController.class, AuthController.class}, properties = "spring.cloud.config.enabled=false")
@Import({SecurityConfig.class, OpenApiConfig.class})
@ImportAutoConfiguration({SpringDocConfigProperties.class, SpringDocConfiguration.class, SpringDocWebMvcConfiguration.class})
class OpenApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @MockitoBean UtilisateurService service;
    @MockitoBean KeycloakClient keycloak;
    @MockitoBean JwtDecoder jwtDecoder;

    @Test
    void chaqueOperationEstDocumentee() throws Exception {
        // Sans jeton : la documentation est publique.
        JsonNode doc = json.readTree(mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsByteArray());
        assertThat(doc.at("/components/securitySchemes/jwt/scheme").asText()).isEqualTo("bearer");
        int operations = 0;
        for (var chemin : doc.get("paths").properties()) {
            for (var methode : chemin.getValue().properties()) {
                String nom = methode.getKey() + " " + chemin.getKey();
                JsonNode operation = methode.getValue();
                assertThat(operation.path("summary").asText()).as(nom).isNotBlank();
                assertThat(operation.path("description").asText()).as(nom).isNotBlank();
                if (chemin.getKey().startsWith("/api/auth/")) {
                    assertThat(operation.at("/responses").has("403")).as(nom).isFalse();
                } else {
                    assertThat(operation.at("/responses").has("401")).as(nom).isTrue();
                    assertThat(operation.at("/responses/403/content").has("application/problem+json")).as(nom).isTrue();
                }
                operations++;
            }
        }
        assertThat(operations).isEqualTo(13);
    }
}
