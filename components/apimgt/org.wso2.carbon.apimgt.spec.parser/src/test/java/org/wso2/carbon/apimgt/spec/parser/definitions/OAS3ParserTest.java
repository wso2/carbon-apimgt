package org.wso2.carbon.apimgt.spec.parser.definitions;

import io.swagger.models.Swagger;
import io.swagger.parser.SwaggerParser;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.security.OAuthFlow;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.parser.OpenAPIV3Parser;
import io.swagger.v3.parser.core.models.ParseOptions;
import io.swagger.v3.parser.core.models.SwaggerParseResult;
import org.apache.commons.io.IOUtils;
import org.junit.Assert;
import org.junit.Test;
import org.mockito.Mockito;
import org.wso2.carbon.apimgt.api.APIDefinition;
import org.wso2.carbon.apimgt.api.APIDefinitionValidationResponse;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.APIResourceMediationPolicy;
import org.wso2.carbon.apimgt.api.model.OASParserOptions;
import org.wso2.carbon.apimgt.api.model.Scope;
import org.wso2.carbon.apimgt.api.model.SwaggerData;
import org.wso2.carbon.apimgt.api.model.URITemplate;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.mockito.Mockito.when;

public class OAS3ParserTest extends OASTestBase {
    private OAS3Parser oas3Parser = new OAS3Parser();

    @Test
    public void testGetURITemplates() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3_scopes.json";
        String oas3Scope = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        testGetURITemplates(oas3Parser, oas3Scope);
    }

    @Test
    public void testGetScopes() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3_scopes.json";
        String oas3Scope = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        testGetScopes(oas3Parser, oas3Scope);
    }

    @Test
    public void testGenerateAPIDefinition() throws Exception {
        testGenerateAPIDefinition(oas3Parser);
    }

    @Test
    public void testGenerateMCPDefinitionDefaultAuthTypes() throws Exception {
        API api = new API(new APIIdentifier("admin", "MCPServer", "1.0.0"));
        api.setType(APISpecParserConstants.MCP_API);

        OpenAPI definition = new OpenAPIV3Parser().readContents(
                oas3Parser.generateAPIDefinition(new SwaggerData(api)), null, null).getOpenAPI();
        PathItem mcpPath = definition.getPaths().get("/mcp");

        Assert.assertEquals("None", mcpPath.getGet().getExtensions().get(APISpecParserConstants.SWAGGER_X_AUTH_TYPE));
        // POST carries authenticated JSON-RPC requests, even though the unsupported SSE GET is unauthenticated.
        Assert.assertEquals("Application & Application User",
                mcpPath.getPost().getExtensions().get(APISpecParserConstants.SWAGGER_X_AUTH_TYPE));
    }

    @Test
    public void testUpdateAPIDefinition() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3Resources.json";
        String oas2Resources = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");

        OASParserEvaluator evaluator = (definition -> {
            OpenAPIV3Parser openAPIV3Parser = new OpenAPIV3Parser();
            SwaggerParseResult parseAttemptForV3 = openAPIV3Parser.readContents(definition, null, null);
            OpenAPI openAPI = parseAttemptForV3.getOpenAPI();
            Assert.assertNotNull(openAPI);
            Assert.assertEquals(1, openAPI.getPaths().size());
            Assert.assertFalse(openAPI.getPaths().containsKey("/noresource/{resid}"));
        });
        testGenerateAPIDefinition2(oas3Parser, oas2Resources, evaluator);
    }

    @Test
    public void testUpdateAPIDefinitionWithExtensions() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3Resources.json";
        String oas3Resources = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        OpenAPIV3Parser openAPIV3Parser = new OpenAPIV3Parser();

        // check remove vendor extensions
        String definition = testGenerateAPIDefinitionWithExtension(oas3Parser, oas3Resources);
        SwaggerParseResult parseAttemptForV3 = openAPIV3Parser.readContents(definition, null, null);
        OpenAPI openAPI = parseAttemptForV3.getOpenAPI();
        boolean isExtensionNotFound = openAPI.getExtensions() == null || !openAPI.getExtensions()
                .containsKey(APISpecParserConstants.SWAGGER_X_WSO2_SECURITY);
        Assert.assertTrue(isExtensionNotFound);
        Assert.assertEquals(2, openAPI.getPaths().size());

        Iterator<Map.Entry<String, PathItem>> itr = openAPI.getPaths().entrySet().iterator();
        while (itr.hasNext()) {
            Map.Entry<String, PathItem> pathEntry = itr.next();
            PathItem path = pathEntry.getValue();
            for (Operation operation : path.readOperations()) {
                Assert.assertFalse(operation.getExtensions().containsKey(APISpecParserConstants.SWAGGER_X_SCOPE));
            }
        }

        // check updated scopes in security definition
        Operation itemGet = openAPI.getPaths().get("/items").getGet();
        Assert.assertTrue(itemGet.getSecurity().get(0).get("default").contains("newScope"));

        // check available scopes in security definition
        SecurityScheme securityScheme = openAPI.getComponents().getSecuritySchemes().get("default");
        OAuthFlow implicityOauth = securityScheme.getFlows().getImplicit();
        Assert.assertTrue(implicityOauth.getScopes().containsKey("newScope"));
        Assert.assertEquals("newScopeDescription", implicityOauth.getScopes().get("newScope"));

        Assert.assertTrue(implicityOauth.getExtensions().containsKey(APISpecParserConstants.SWAGGER_X_SCOPES_BINDINGS));
        Map<String, String> scopeBinding =
                (Map<String, String>) implicityOauth.getExtensions().get(APISpecParserConstants.SWAGGER_X_SCOPES_BINDINGS);
        Assert.assertTrue(scopeBinding.containsKey("newScope"));
        Assert.assertEquals("admin", scopeBinding.get("newScope"));
    }

    @Test
    public void testGenerateAPIDefinitionWithoutInfoTag() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3Resources.json";
        String oas3Resources = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        OpenAPIV3Parser openAPIV3Parser = new OpenAPIV3Parser();

        String definition = testGenerateAPIDefinitionWithoutInfoTag(oas3Parser, oas3Resources);
        SwaggerParseResult parseAttemptForV3 = openAPIV3Parser.readContents(definition, null, null);
        OpenAPI openAPI = parseAttemptForV3.getOpenAPI();

        Assert.assertNotNull(openAPI.getInfo());
        Assert.assertEquals("simple", openAPI.getInfo().getTitle());
        Assert.assertEquals("1.0.0", openAPI.getInfo().getVersion());
    }

    @Test
    public void testGetURITemplatesOfOpenAPI300Spec() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3_uri_template.json";
        String openAPISpec300 =
                IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        Set<URITemplate> uriTemplates = new LinkedHashSet<>();
        uriTemplates.add(getUriTemplate("POST", "Application User", "/*"));
        uriTemplates.add(getUriTemplate("GET", "Application", "/*"));
        uriTemplates.add(getUriTemplate("PUT", "None", "/*"));
        uriTemplates.add(getUriTemplate("DELETE", "Any", "/*"));
        uriTemplates.add(getUriTemplate("GET", "Any", "/abc"));
        Set<URITemplate> uriTemplateSet = oas3Parser.getURITemplates(openAPISpec300);
        Assert.assertEquals(uriTemplateSet, uriTemplates);

    }

    @Test
    public void testOpenApi3WithNonHttpVerbElementInPathItem() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3_non_httpverb.json";
        String openApi = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        Set<URITemplate> expectedTemplates = new LinkedHashSet<>();
        expectedTemplates.add(getUriTemplate("GET", "Application", "/item"));
        Set<URITemplate> actualTemplates = oas3Parser.getURITemplates(openApi);
        Assert.assertEquals(actualTemplates, expectedTemplates);
    }

    @Test
    public void testValidateOpenAPIDefinitionWithBlankTitle() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3_blank_title.yaml";
        String openApi = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        APIDefinitionValidationResponse response = oas3Parser.validateAPIDefinition(openApi, false, null);
        Assert.assertTrue(response.isValid());
        Assert.assertTrue(response.getParser().getClass().equals(oas3Parser.getClass()));
    }

    @Test
    public void testGenerateExample() throws Exception {
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3_mock_response.yaml";
        String openApi = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        Map<String, Object> responseMap = oas3Parser.generateExample(openApi);
        Assert.assertNotNull(responseMap);
        Assert.assertTrue(responseMap.containsKey(APISpecParserConstants.SWAGGER) && responseMap.containsKey(APISpecParserConstants.MOCK_GEN_POLICY_LIST));

        String swaggerString = (String) responseMap.get(APISpecParserConstants.SWAGGER);
        Assert.assertTrue(Objects.nonNull(swaggerString) && !swaggerString.isEmpty());

        Assert.assertTrue(Objects.nonNull(responseMap.get(APISpecParserConstants.MOCK_GEN_POLICY_LIST)));
        List<APIResourceMediationPolicy> apiResourceMediationPolicyList = (List<APIResourceMediationPolicy>) responseMap.get(APISpecParserConstants.MOCK_GEN_POLICY_LIST);
        Assert.assertFalse(apiResourceMediationPolicyList.isEmpty());

        APIResourceMediationPolicy apiResourceMediationPolicy = apiResourceMediationPolicyList.get(0);
        Assert.assertEquals("/samplePath", apiResourceMediationPolicy.getPath());

        String content = apiResourceMediationPolicy.getContent();
        String expectedGeneratedCode200 = "if (!responses[200]) {\n"
                + " responses [200] = [];\n"
                + "}\n"
                + "responses[200][\"application/json\"] = [ {\n"
                + "  \"id\" : 200,\n"
                + "  \"mockResponse\" : \"mockResponse200\"\n"
                + "} ];";
        String expectedGeneratedCode4XX = "if (!responses[%1$d]) {\n"
                + " responses [%1$d] = [];\n"
                + "}\n"
                + "responses[%1$d][\"application/json\"] = [ {\n"
                + "  \"id\" : \"4XX\",\n"
                + "  \"mockResponse\" : \"mockResponse4XX\"\n"
                + "} ];\n";
        String expectedGeneratedCode404 = "if (!responses[404]) {\n"
                + " responses [404] = [];\n"
                + "}\n"
                + "responses[404][\"application/json\"] = [ {\n"
                + "  \"id\" : 404,\n"
                + "  \"mockResponse\" : \"mockResponse404\"\n"
                + "} ];";
        String expectedGeneratedCode501= "responses[501] = [];\n"
                + "responses[501][\"application/json\"] = {\n"
                + "\"code\" : 501,\n"
                + "\"description\" : \"Not Implemented\"}";

        String expectedGeneratedCodeDefault = "responses[500][\"application/json\"] = \"\";\n"
                + "responses[500][\"application/xml\"] = \"\";";

        Assert.assertTrue(content.contains(expectedGeneratedCode200));
        Assert.assertTrue(content.contains(expectedGeneratedCode404));
        Assert.assertTrue(content.contains(expectedGeneratedCode501));
        Assert.assertTrue(content.contains(expectedGeneratedCodeDefault));

        for (int responseCode = 400 ; responseCode < 500; responseCode++) {
            String expectedGeneratedCode = String.format(expectedGeneratedCode4XX, responseCode);

            if (responseCode == 404) {
                Assert.assertFalse(content.contains(expectedGeneratedCode));
            } else {
                Assert.assertTrue(content.contains(expectedGeneratedCode));
            }
        }
    }
    @Test
    public void testOpenAPIValidatorWithValidationLevel1() throws Exception {
        String faultySwagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "openApi3_validation.json"),
                String.valueOf(StandardCharsets.UTF_8));
        OASParserOptions parserOptions = new OASParserOptions();
        APIDefinitionValidationResponse response = OASParserUtil.validateAPIDefinition(faultySwagger, true,
                parserOptions);

        Assert.assertFalse(response.isValid());
        Assert.assertEquals(1, response.getErrorItems().size());
        Assert.assertEquals(ExceptionCodes.OPENAPI_PARSE_EXCEPTION.getErrorCode(),
                response.getErrorItems().get(0).getErrorCode());
        Assert.assertEquals("attribute extraInfo is unexpected",
                response.getErrorItems().get(0).getErrorDescription());
    }

    @Test
    public void testOpenAPIValidatorWithMultiplePathsHavingSameNameWithAndWithoutTrailingSlash() throws Exception {
        String faultySwagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "oas3_paths_with_trailing_slash.json"),
                "UTF-8");

        OASParserOptions parserOptions = new OASParserOptions();
        APIDefinitionValidationResponse response = OASParserUtil.validateAPIDefinition(faultySwagger, true,
                parserOptions);
        Assert.assertFalse(response.isValid());
        Assert.assertEquals(ExceptionCodes.OPENAPI_PARSE_EXCEPTION.getErrorCode(),
                response.getErrorItems().get(0).getErrorCode());
        Assert.assertEquals("Multiple GET operations with the same resource path /test found in " +
                "the openapi definition", response.getErrorItems().get(0).getErrorDescription());
    }

    @Test
    public void testSwaggerValidatorWithRelaxValidationEnabledAndWithoutInfoTag() throws Exception {
        System.setProperty(APISpecParserConstants.SWAGGER_RELAXED_VALIDATION, "true");
        String faultySwagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "openApi3_without_info_validation.json"),
                String.valueOf(StandardCharsets.UTF_8));

        OASParserOptions parserOptions = new OASParserOptions();
        APIDefinitionValidationResponse response = OASParserUtil.validateAPIDefinition(faultySwagger, true,
                parserOptions);

        Assert.assertTrue(response.isValid());
        Assert.assertTrue(response.getInfo().getName().startsWith("API-Title-"));
        Assert.assertEquals("attribute extraInfo is unexpected",
                response.getErrorItems().get(0).getErrorDescription());
        System.clearProperty(APISpecParserConstants.SWAGGER_RELAXED_VALIDATION);
    }

    @Test
    public void testRootLevelApplicationSecurity() throws Exception {
        String apiSecurity = "oauth_basic_auth_api_key_mandatory,oauth2,api_key";
        String oasDefinition = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "oas3_app_security.json"),
                "UTF-8");
        String oasDefinitionEdited = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "oas3_app_security_key.json"),
                "UTF-8");
        API api = Mockito.mock(API.class);
        when(api.getApiSecurity()).thenReturn(apiSecurity);
        APIDefinition parser = OASParserUtil.getOASParser(oasDefinition);
        String response = parser.getOASDefinitionForPublisher(api, oasDefinition);
        Assert.assertEquals(oasDefinitionEdited, response);
    }
    // Test case for an API with clientCredentials security scheme
    @Test
    public void testProcessOtherSchemeScopesWithClientCredentialsScheme() throws Exception {
        String OPENAPI_SECURITY_SCHEMA_KEY = "default";
        String OPENAPI_DEFAULT_AUTHORIZATION_URL = "https://test.com";

        //Read the API definition file
        String relativePath = "definitions" + File.separator + "oas3" + File.separator
                + "oas3_client_credential_security_scheme.yaml";
        String swaggerContent = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath),
                "UTF-8");
        swaggerContent = oas3Parser.processOtherSchemeScopes(swaggerContent);
        OpenAPI openAPI = oas3Parser.getOpenAPI(swaggerContent);
        //Take the default security schema, where only the token url is not null
        SecurityScheme defaultSecScheme = openAPI.getComponents().getSecuritySchemes()
                .get(OPENAPI_SECURITY_SCHEMA_KEY);
        //Check whether the default security schema is not null
        Assert.assertNotNull(defaultSecScheme);
        //Check whether the default security flows are not null
        Assert.assertNotNull(defaultSecScheme.getFlows());
        //Check whether the token url is available
        Assert.assertNotNull(defaultSecScheme.getFlows().getClientCredentials().getTokenUrl());
        //Check whether the authorization url is null
        Assert.assertNull(defaultSecScheme.getFlows().getClientCredentials().getAuthorizationUrl());

    }

    @Test
    public void testGetOASSecurityDefinitionForPublisher() throws Exception {

        // Testing API with migrated swagger coming from APIM version 2.x without any x-wso2-security or x-scopes.
        String swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "publisher" + File.separator + "oas3_mig_without_sec_extensions.json"),
                String.valueOf(StandardCharsets.UTF_8));
        API api = Mockito.mock(API.class);
        String apiSecurity = "oauth_basic_auth_api_key_mandatory,oauth2";
        when(api.getApiSecurity()).thenReturn(apiSecurity);
        APIDefinition parser = OASParserUtil.getOASParser(swagger);
        String response = parser.getOASDefinitionForPublisher(api, swagger);
        String oasDefinitionEdited = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_mig_without_sec_extensions_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionEdited, response);

        // Testing API with migrated swagger coming from APIM version 2.x with x-wso2-security and x-scopes.
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "publisher" + File.separator + "oas3_mig_with_sec_extensions.json"),
                String.valueOf(StandardCharsets.UTF_8));
        response = parser.getOASDefinitionForPublisher(api, swagger);
        oasDefinitionEdited = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_mig_with_sec_extensions_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionEdited, response);

        // Testing API with swagger generated after APIM 2.x versions with oauth security definitions and x-wso2
        // extensions. API configured with all security.
        apiSecurity = "oauth_basic_auth_api_key_mandatory,api_key,basic_auth,oauth2";
        when(api.getApiSecurity()).thenReturn(apiSecurity);
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_with_default_oauth.json"),
                String.valueOf(StandardCharsets.UTF_8));
        response = parser.getOASDefinitionForPublisher(api, swagger);
        oasDefinitionEdited = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_with_default_oauth_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionEdited, response);

        // Testing if the different default implicit authorizationUrl is replaced with the default value.
        // This is a test for the fix 9620. Earlier value was replaced with the default 'https;//test.com value.
        // Now it should not be the case.
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_with_default_implicit_authorization_url.json"),
                "UTF-8");
        response = parser.getOASDefinitionForPublisher(api, swagger);
        oasDefinitionEdited = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_with_default_implicit_authorization_url_response.json"),
                "UTF-8");
        Assert.assertEquals(oasDefinitionEdited, response);
    }


    @Test
    public void testGetOASSecurityDefinitionForStore() throws  Exception {

        // Testing API with migrated swagger coming from APIM version 2.x without any x-wso2-security or x-scopes.
        String swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_mig_without_sec_extensions.json"),
                String.valueOf(StandardCharsets.UTF_8));
        APIIdentifier apiIdentifier = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0");
        Map<String, String> hostWithSchemes = new HashMap<>();
        hostWithSchemes.put(APISpecParserConstants.HTTPS_PROTOCOL, "https://localhost");
        API api = new API(apiIdentifier);
        api.setApiSecurity("oauth_basic_auth_api_key_mandatory,oauth2"); // oauth2 security only
        api.setTransports("https");
        api.setContext("/");
        api.setScopes(new HashSet<>());
        String response = oas3Parser.getOASDefinitionForStore(api, swagger, hostWithSchemes, null);
        String oasDefinitionExpected = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "devportal" + File.separator + "oas3_mig_without_sec_extensions_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionExpected, response);

        // Testing API with migrated swagger coming from APIM version 2.x with x-wso2-security and x-scopes.
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_mig_with_sec_extensions.json"),
                String.valueOf(StandardCharsets.UTF_8));
        api.setScopes(getAPITestScopes());
        response = oas3Parser.getOASDefinitionForStore(api, swagger, hostWithSchemes, null);
        oasDefinitionExpected = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "devportal" + File.separator + "oas3_mig_with_sec_extensions_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionExpected, response);

        // Testing API with swagger generated after APIM 2.x versions with oauth security definitions and x-wso2
        // extensions. API configured with all security.
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "devportal" + File.separator + "oas3_with_default_allsecurity.json"),
                String.valueOf(StandardCharsets.UTF_8));
        api.setScopes(getAPITestScopes());
        api.setApiSecurity("oauth_basic_auth_api_key_mandatory,api_key,basic_auth,oauth2");
        response = oas3Parser.getOASDefinitionForStore(api, swagger, hostWithSchemes, null);
        oasDefinitionExpected = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "devportal" + File.separator + "oas3_with_default_allsecurity_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionExpected, response);
        // Testing API with swagger generated after APIM 2.x version, but with basic_auth and api_key security in
        // the scheme which went with as an u2 update for 4.1, then later reverted. API configured with all security.
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "publisher" + File.separator + "oas3_with_apikey_basic_oauth_security_u2.json"),
                String.valueOf(StandardCharsets.UTF_8));
        response = oas3Parser.getOASDefinitionForStore(api, swagger, hostWithSchemes, null);
        oasDefinitionExpected = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "devportal" + File.separator + "oas3_with_apikey_basic_oauth_security_u2_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionExpected, response);
        // Testing API with swagger generated after APIM 2.x versions with oauth security definitions and x-wso2
        // extensions. API configured with basic auth and api key.
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "devportal" + File.separator + "oas3_with_basic_apisec.json"),
                String.valueOf(StandardCharsets.UTF_8));
        api.setApiSecurity("oauth_basic_auth_api_key_mandatory,api_key,basic_auth");
        response = oas3Parser.getOASDefinitionForStore(api, swagger, hostWithSchemes, null);
        oasDefinitionExpected = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "devportal" + File.separator + "oas3_with_basic_apisec_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionExpected, response);
        // API configured with basic auth only.
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "devportal" + File.separator + "oas3_with_basic.json"),
                String.valueOf(StandardCharsets.UTF_8));
        api.setApiSecurity("oauth_basic_auth_api_key_mandatory,basic_auth");
        response = oas3Parser.getOASDefinitionForStore(api, swagger, hostWithSchemes, null);
        oasDefinitionExpected = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3" + File.separator
                        + "devportal" + File.separator + "oas3_with_basic_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionExpected, response);
        // API Configured with api key only.
        swagger = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "devportal" + File.separator + "oas3_with_apikey.json"),
                String.valueOf(StandardCharsets.UTF_8));
        api.setApiSecurity("oauth_basic_auth_api_key_mandatory,api_key");
        response = oas3Parser.getOASDefinitionForStore(api, swagger, hostWithSchemes, null);
        oasDefinitionExpected = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "devportal" + File.separator + "oas3_with_apikey_response.json"),
                String.valueOf(StandardCharsets.UTF_8));
        Assert.assertEquals(oasDefinitionExpected, response);
    }

    @Test
    public void testMultipartAPIWithoutExplicitStyleAndExplode() throws Exception {

        String oasDefinition = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "oas3_app_multipart_input.json"),
                "UTF-8");
        String expectedWithExplicitStyle = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "oas3_app_withoutExplicitStyle.json"),
                "UTF-8");

        OASParserOptions options = new OASParserOptions();
        options.setExplicitStyleAndExplode(Boolean.toString(false));

        API api = Mockito.mock(API.class);
        when(api.getApiSecurity()).thenReturn("oauth2");

        APIDefinition parser = OASParserUtil.getOASParser(oasDefinition);
        String response = parser.getOASDefinitionForPublisher(api, oasDefinition, options);
        Assert.assertEquals(expectedWithExplicitStyle, response);
    }

    @Test
    public void testMultipartAPIWithExplicitStyleAndExplode() throws Exception {

        String oasDefinition = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "oas3_app_multipart_input.json"),
                "UTF-8");
        String expectedWithExplicitStyle = IOUtils.toString(
                getClass().getClassLoader().getResourceAsStream("definitions" + File.separator + "oas3"
                        + File.separator + "oas3_app_withExplicitStyle.json"),
                "UTF-8");

        OASParserOptions options = new OASParserOptions();
        options.setExplicitStyleAndExplode(Boolean.toString(true));

        API api = Mockito.mock(API.class);
        when(api.getApiSecurity()).thenReturn("oauth2");

        APIDefinition parser = OASParserUtil.getOASParser(oasDefinition);
        String response = parser.getOASDefinitionForPublisher(api, oasDefinition, options);
        Assert.assertEquals(expectedWithExplicitStyle, response);
    }

    private Set<Scope> getAPITestScopes() {
        Scope petLocalScope = new Scope();
        petLocalScope.setKey("OrderScope");
        petLocalScope.setName("OrderScope");
        petLocalScope.setRoles("admin");
        petLocalScope.setDescription("");
        Scope globalScope = new Scope();
        globalScope.setName("MenuScope");
        globalScope.setKey("MenuScope");
        globalScope.setDescription("description");
        globalScope.setRoles("");
        Set<Scope> apiScopes = new LinkedHashSet<>();
        apiScopes.add(globalScope);
        apiScopes.add(petLocalScope);
        return apiScopes;
    }

    private Scope createScope(String key, String displayName, String roles, String description) {
        Scope scope = new Scope();
        scope.setKey(key);
        scope.setName(displayName);
        scope.setRoles(roles);
        scope.setDescription(description);
        return scope;
    }

    private Map<String, String> getScopeDisplayNames(String definition) throws Exception {
        Set<Scope> scopes = oas3Parser.getScopes(definition);
        Map<String, String> displayNames = new HashMap<>();
        for (Scope scope : scopes) {
            displayNames.put(scope.getKey(), scope.getName());
        }
        return displayNames;
    }

    @Test
    public void testScopeDisplayNameIsKeptInDefinition() throws Exception {
        API api = new API(new APIIdentifier("admin", "PizzaShackAPI", "1.0.0"));
        api.setScopes(new LinkedHashSet<>(Arrays.asList(
                createScope("pizza_read", "Pizza Read Access", "admin", "read pizzas"),
                createScope("pizza_write", "pizza_write", "admin", "write pizzas"))));
        api.setUriTemplates(new HashSet<>());

        String definition = oas3Parser.generateAPIDefinition(new SwaggerData(api));

        // The display name is saved only for the scope that has one different from its key.
        OpenAPI openAPI = new OpenAPIV3Parser().readContents(definition, null, null).getOpenAPI();
        OAuthFlow flow = openAPI.getComponents().getSecuritySchemes().get("default").getFlows().getImplicit();
        Map<String, String> savedDisplayNames =
                (Map<String, String>) flow.getExtensions().get(APISpecParserConstants.SWAGGER_X_SCOPES_DISPLAY_NAMES);
        Assert.assertEquals(1, savedDisplayNames.size());
        Assert.assertEquals("Pizza Read Access", savedDisplayNames.get("pizza_read"));

        // The display name is read back, and the key is used when there is no display name.
        Map<String, String> displayNames = getScopeDisplayNames(definition);
        Assert.assertEquals(2, displayNames.size());
        Assert.assertEquals("Pizza Read Access", displayNames.get("pizza_read"));
        Assert.assertEquals("pizza_write", displayNames.get("pizza_write"));

        // The other scope fields are not changed.
        for (Scope scope : oas3Parser.getScopes(definition)) {
            if ("pizza_read".equals(scope.getKey())) {
                Assert.assertEquals("admin", scope.getRoles());
                Assert.assertEquals("read pizzas", scope.getDescription());
            }
        }
    }

    @Test
    public void testScopeDisplayNameIsUpdatedAndRemoved() throws Exception {
        API api = new API(new APIIdentifier("admin", "PizzaShackAPI", "1.0.0"));
        api.setScopes(new LinkedHashSet<>(Arrays.asList(
                createScope("pizza_read", "Pizza Read Access", "admin", "read pizzas"))));
        api.setUriTemplates(new HashSet<>());
        String definition = oas3Parser.generateAPIDefinition(new SwaggerData(api));
        Assert.assertEquals("Pizza Read Access", getScopeDisplayNames(definition).get("pizza_read"));

        // Change the display name and update the definition.
        api.setScopes(new LinkedHashSet<>(Arrays.asList(
                createScope("pizza_read", "Pizza Reader", "admin", "read pizzas"))));
        definition = oas3Parser.generateAPIDefinition(new SwaggerData(api), definition);
        Assert.assertEquals("Pizza Reader", getScopeDisplayNames(definition).get("pizza_read"));

        // Set the display name back to the key. The saved display name must be removed.
        api.setScopes(new LinkedHashSet<>(Arrays.asList(
                createScope("pizza_read", "pizza_read", "admin", "read pizzas"))));
        definition = oas3Parser.generateAPIDefinition(new SwaggerData(api), definition);
        Assert.assertEquals("pizza_read", getScopeDisplayNames(definition).get("pizza_read"));
        Assert.assertFalse(definition.contains(APISpecParserConstants.SWAGGER_X_SCOPES_DISPLAY_NAMES));
    }

    @Test
    public void testScopeDisplayNamesOfOtherSchemesAreKeptWhenProcessingOtherSchemeScopes() throws Exception {
        // The scopes of a scheme that is not "default" are copied into the default scheme when a definition is
        // imported. The display names must be copied together with the roles.
        String definition = "{\"openapi\":\"3.0.1\",\"info\":{\"title\":\"t\",\"version\":\"1\"},"
                + "\"paths\":{\"/a\":{\"get\":{\"security\":[{\"custom\":[\"pizza_read\"]}],"
                + "\"responses\":{\"200\":{\"description\":\"ok\"}}}}},"
                + "\"components\":{\"securitySchemes\":{\"custom\":{\"type\":\"oauth2\",\"flows\":{\"password\":{"
                + "\"tokenUrl\":\"https://t.com/token\","
                + "\"scopes\":{\"pizza_read\":\"read pizzas\",\"pizza_write\":\"write pizzas\"},"
                + "\"x-scopes-bindings\":{\"pizza_read\":\"admin\",\"pizza_write\":\"admin\"},"
                + "\"x-scopes-display-names\":{\"pizza_read\":\"Pizza Reader\"}}}}}}}";

        String processed = oas3Parser.processOtherSchemeScopes(definition);

        Set<Scope> scopes = oas3Parser.getScopes(processed);
        Assert.assertEquals(2, scopes.size());
        for (Scope scope : scopes) {
            Assert.assertEquals("admin", scope.getRoles());
            if ("pizza_read".equals(scope.getKey())) {
                Assert.assertEquals("Pizza Reader", scope.getName());
            } else {
                // No display name was saved for this scope, so the key is used.
                Assert.assertEquals("pizza_write", scope.getName());
            }
        }
    }

    @Test
    public void testDisplayNameOfEarlierFlowIsDroppedWhenLaterFlowDeclaresSameScope() throws Exception {
        // The same scope in two flows of one scheme: the flow processed last replaces the scope, so a name that
        // only the earlier flow has must not stay. Scopes the later flow does not declare keep their names.
        String laterFlowWithoutNames = "\"x-scopes-bindings\":{\"pizza_read\":\"admin\"}";
        String laterFlowWithEmptyNames = "\"x-scopes-bindings\":{\"pizza_read\":\"admin\"},"
                + "\"x-scopes-display-names\":{}";
        for (String laterFlowExtensions : new String[]{laterFlowWithoutNames, laterFlowWithEmptyNames}) {
            String definition = "{\"openapi\":\"3.0.1\",\"info\":{\"title\":\"t\",\"version\":\"1\"},"
                    + "\"paths\":{\"/a\":{\"get\":{\"security\":[{\"custom\":[\"pizza_read\"]}],"
                    + "\"responses\":{\"200\":{\"description\":\"ok\"}}}}},"
                    + "\"components\":{\"securitySchemes\":{\"custom\":{\"type\":\"oauth2\",\"flows\":{"
                    + "\"implicit\":{\"authorizationUrl\":\"https://t.com/auth\","
                    + "\"scopes\":{\"pizza_read\":\"read pizzas\",\"pizza_write\":\"write pizzas\"},"
                    + "\"x-scopes-bindings\":{\"pizza_read\":\"admin\",\"pizza_write\":\"admin\"},"
                    + "\"x-scopes-display-names\":{\"pizza_read\":\"Pizza Reader\",\"pizza_write\":\"Pizza Writer\"}},"
                    + "\"password\":{\"tokenUrl\":\"https://t.com/token\","
                    + "\"scopes\":{\"pizza_read\":\"read pizzas\"}," + laterFlowExtensions + "}}}}}}";

            String processed = oas3Parser.processOtherSchemeScopes(definition);

            Set<Scope> scopes = oas3Parser.getScopes(processed);
            Assert.assertEquals(2, scopes.size());
            for (Scope scope : scopes) {
                if ("pizza_read".equals(scope.getKey())) {
                    Assert.assertEquals("pizza_read", scope.getName());
                } else {
                    Assert.assertEquals("Pizza Writer", scope.getName());
                }
            }
        }
    }

    @Test
    public void testScopeNameIsKeyWhenDefinitionHasNoDisplayNames() throws Exception {
        // Definitions saved by older versions have no x-scopes-display-names, so the key is used as before.
        String relativePath = "definitions" + File.separator + "oas3" + File.separator + "oas3_scopes.json";
        String content = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(relativePath), "UTF-8");
        String definition = new org.json.JSONObject(content).getJSONObject("scopesOnlyInSecurity").toString();
        Assert.assertFalse(definition.contains(APISpecParserConstants.SWAGGER_X_SCOPES_DISPLAY_NAMES));
        Set<Scope> scopes = oas3Parser.getScopes(definition);
        Assert.assertFalse(scopes.isEmpty());
        for (Scope scope : scopes) {
            Assert.assertEquals(scope.getKey(), scope.getName());
        }
    }

    @Test
    public void testConvertOptionsToParseOptionsEnablesSafeResolution() {
        OASParserOptions opts = new OASParserOptions();
        opts.setNetworkAccessControlEnabled(true);
        opts.setRemoteRefAllowList(Arrays.asList("*.wso2.com"));
        opts.setRemoteRefBlockList(Arrays.asList("*.internal"));
        ParseOptions po = new OAS3Parser().convertOptionsToParseOptions(opts);
        Assert.assertTrue(po.isSafelyResolveURL());
        Assert.assertEquals(Arrays.asList("*.wso2.com"), po.getRemoteRefAllowList());
        Assert.assertEquals(Arrays.asList("*.internal"), po.getRemoteRefBlockList());
    }

    @Test
    public void testConvertOptionsLeavesSafeResolutionOffWhenPolicyNotConfigured() {
        // Backwards compatibility: with no network access-control policy configured, safe URL resolution must stay
        // off so remote refs resolve exactly as they did before the feature was introduced.
        OASParserOptions opts = new OASParserOptions();
        ParseOptions po = new OAS3Parser().convertOptionsToParseOptions(opts);
        Assert.assertFalse("Safe URL resolution must remain off when the policy is not configured",
                po.isSafelyResolveURL());
    }

    @Test
    public void testBlockedRemoteRefIsRejected() throws Exception {
        String def = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(
                "definitions/oas3/ref_blocked_loopback.json"), "UTF-8");
        OASParserOptions opts = new OASParserOptions();
        opts.setNetworkAccessControlEnabled(true);
        opts.setRemoteRefBlockList(Arrays.asList("169.254.169.254"));
        try {
            OASParserUtil.validateAPIDefinition(def, true, opts);
            Assert.fail("A blocked remote $ref must be rejected");
        } catch (APIManagementException e) {
            Assert.assertEquals("A blocked remote $ref must surface as UNTRUSTED_URL_IN_DEFINITION",
                    ExceptionCodes.UNTRUSTED_URL_IN_DEFINITION.getErrorCode(), e.getErrorHandler().getErrorCode());
        }
    }

    @Test
    public void testOAS2BlockedRemoteRefIsRejected() throws Exception {
        // OAS2 definitions fall back to the legacy SwaggerParser, which would otherwise fetch remote $refs
        // unchecked; assert the gate in tryOAS2Validation rejects a blocked ref before that fetch.
        String def = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(
                "definitions/oas2/ref_blocked_loopback.json"), "UTF-8");
        OASParserOptions opts = new OASParserOptions();
        opts.setNetworkAccessControlEnabled(true);
        opts.setRemoteRefBlockList(Arrays.asList("169.254.169.254"));

        long start = System.nanoTime();
        try {
            OASParserUtil.validateAPIDefinition(def, true, opts);
            Assert.fail("A blocked remote $ref in an OAS2 definition must be rejected");
        } catch (APIManagementException e) {
            Assert.assertEquals("A blocked remote $ref must surface as UNTRUSTED_URL_IN_DEFINITION",
                    ExceptionCodes.UNTRUSTED_URL_IN_DEFINITION.getErrorCode(), e.getErrorHandler().getErrorCode());
        }
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

        // The safe resolver validates the host BEFORE any fetch, so a blocked direct ref is rejected without a
        // network round trip. A fast (well under a second) rejection confirms no network fetch was attempted.
        Assert.assertTrue("Expected the OAS2 remote-ref gate to reject quickly without attempting a network fetch, "
                        + "but validation took " + elapsedMillis + "ms",
                elapsedMillis < 5000);
    }

    @Test
    public void testOAS2CleanIsValid() throws Exception {
        String def = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(
                "definitions/oas2/ref_clean_no_remote.json"), "UTF-8");
        OASParserOptions opts = new OASParserOptions();
        opts.setNetworkAccessControlEnabled(true);
        opts.setRemoteRefBlockList(Arrays.asList("169.254.169.254"));
        APIDefinitionValidationResponse resp = OASParserUtil.validateAPIDefinition(def, true, opts);
        Assert.assertTrue("A clean OAS2 definition with no remote $ref must validate successfully", resp.isValid());
    }

    @Test
    public void testOAS2BlockedRemoteRefInYamlIsRejected() throws Exception {
        // YAML variant of the OAS2 gate test: the gate scans the raw definition, so remote-ref extraction must
        // handle YAML as well as JSON - otherwise a YAML body slips past and the legacy parser fetches unchecked.
        String def = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(
                "definitions/oas2/ref_blocked_loopback.yaml"), "UTF-8");
        OASParserOptions opts = new OASParserOptions();
        opts.setNetworkAccessControlEnabled(true);
        opts.setRemoteRefBlockList(Arrays.asList("169.254.169.254"));

        long start = System.nanoTime();
        try {
            OASParserUtil.validateAPIDefinition(def, true, opts);
            Assert.fail("A blocked remote $ref in a YAML OAS2 definition must be rejected");
        } catch (APIManagementException e) {
            Assert.assertEquals("A blocked remote $ref must surface as UNTRUSTED_URL_IN_DEFINITION",
                    ExceptionCodes.UNTRUSTED_URL_IN_DEFINITION.getErrorCode(), e.getErrorHandler().getErrorCode());
        }
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

        Assert.assertTrue("Expected the OAS2 remote-ref gate to reject the YAML definition quickly without a network "
                        + "fetch, but validation took " + elapsedMillis + "ms",
                elapsedMillis < 5000);
    }

    @Test
    public void testOAS2RemoteRefNotGatedWhenPolicyNotConfigured() throws Exception {
        // Backwards compatibility: with the policy disabled, the OAS2 gate must not engage even with a block list
        // present, so the legacy parser resolves refs as before; the .invalid fixture host makes the fetch fail fast.
        String def = IOUtils.toString(getClass().getClassLoader().getResourceAsStream(
                "definitions/oas2/ref_backcompat_invalidhost.json"), "UTF-8");
        OASParserOptions opts = new OASParserOptions();
        opts.setRemoteRefBlockList(Arrays.asList("blocked.invalid"));
        // networkAccessControlEnabled deliberately left false (its default).

        APIDefinitionValidationResponse resp = OASParserUtil.validateAPIDefinition(def, true, opts);

        boolean rejectedByPolicy = resp.getErrorItems().stream().anyMatch(e -> e.getErrorDescription() != null
                && e.getErrorDescription().contains("not permitted by the network access control policy"));
        Assert.assertFalse("The remote-ref gate must not engage when no policy is configured", rejectedByPolicy);
    }

    @Test
    public void testOAS2NestedRemoteRefIsRejected() throws Exception {
        // Nested-ref case: an OAS2 top-level $ref to an allowed host whose document carries a nested $ref to a
        // blocked host; the safe resolver validates every ref it crawls, so the nested block must be rejected.
        com.sun.net.httpserver.HttpServer server =
                com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        String outerBody = "{\"definitions\":{\"Nested\":{\"$ref\":\"http://169.254.169.254/latest/meta-data\"}}}";
        server.createContext("/outer.json", exchange -> {
            byte[] body = outerBody.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            String def = "{\"swagger\":\"2.0\",\"info\":{\"title\":\"t\",\"version\":\"1.0.0\"},"
                    + "\"paths\":{\"/x\":{\"get\":{\"responses\":{\"200\":{\"description\":\"ok\","
                    + "\"schema\":{\"$ref\":\"http://127.0.0.1:" + port + "/outer.json#/definitions/Nested\"}}}}}}}";
            OASParserOptions opts = new OASParserOptions();
            opts.setNetworkAccessControlEnabled(true);
            opts.setRemoteRefAllowList(Arrays.asList("127.0.0.1"));
            opts.setRemoteRefBlockList(Arrays.asList("169.254.169.254"));
            try {
                OASParserUtil.validateAPIDefinition(def, true, opts);
                Assert.fail("A nested remote $ref to a blocked host must be rejected");
            } catch (APIManagementException e) {
                Assert.assertEquals("A nested blocked remote $ref must surface as UNTRUSTED_URL_IN_DEFINITION",
                        ExceptionCodes.UNTRUSTED_URL_IN_DEFINITION.getErrorCode(), e.getErrorHandler().getErrorCode());
            }
        } finally {
            server.stop(0);
        }
    }
}
