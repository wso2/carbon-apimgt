/*
 * Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.carbon.apimgt.rest.api.publisher.v1.common.mappings;

import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.api.APIDefinition;
import org.wso2.carbon.apimgt.api.APIProvider;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.CORSConfiguration;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.MCPServerDTO;
import org.wso2.carbon.apimgt.spec.parser.definitions.OASParserUtil;
import org.wso2.carbon.core.util.CryptoUtil;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Regression tests for endpoint-security custom parameter representations in MCP server responses.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({APIUtil.class, CryptoUtil.class, OASParserUtil.class, RestApiCommonUtil.class})
public class APIMappingUtilMCPServerEndpointSecurityTest {

    private static final String PROVIDER = "admin";
    private static final String SWAGGER = "{\"openapi\":\"3.0.1\",\"info\":{\"title\":\"MCP\","
            + "\"version\":\"1.0.0\"},\"paths\":{}}";

    private APIProvider apiProvider;
    private CryptoUtil cryptoUtil;

    @Before
    public void setUp() throws Exception {
        apiProvider = Mockito.mock(APIProvider.class);
        Mockito.when(apiProvider.getAllSharedScopeKeys("carbon.super")).thenReturn(Collections.emptySet());

        PowerMockito.mockStatic(APIUtil.class);
        PowerMockito.when(APIUtil.replaceEmailDomainBack(PROVIDER)).thenReturn(PROVIDER);
        PowerMockito.when(APIUtil.replaceEmailDomain(PROVIDER)).thenReturn(PROVIDER);
        PowerMockito.when(APIUtil.isOrganizationAccessControlEnabled()).thenReturn(false);
        PowerMockito.when(APIUtil.getDefaultCorsConfiguration()).thenReturn(
                new CORSConfiguration(false, Collections.emptyList(), false,
                        Collections.emptyList(), Collections.emptyList()));

        cryptoUtil = Mockito.mock(CryptoUtil.class);
        Mockito.when(cryptoUtil.base64DecodeAndDecrypt(Mockito.anyString())).thenAnswer(invocation ->
                ("decrypted-" + invocation.getArgument(0)).getBytes(StandardCharsets.UTF_8));
        PowerMockito.mockStatic(CryptoUtil.class);
        PowerMockito.when(CryptoUtil.getDefaultCryptoUtil()).thenReturn(cryptoUtil);

        APIDefinition apiDefinition = Mockito.mock(APIDefinition.class);
        Mockito.when(apiDefinition.getScopes(SWAGGER)).thenReturn(Collections.emptySet());
        PowerMockito.mockStatic(OASParserUtil.class);
        PowerMockito.when(OASParserUtil.getOASParser(SWAGGER)).thenReturn(apiDefinition);

        PowerMockito.mockStatic(RestApiCommonUtil.class);
        PowerMockito.when(RestApiCommonUtil.getLoggedInUserTenantDomain()).thenReturn("carbon.super");
    }

    @Test
    public void testObjectCustomParametersInProductionEndpoint() throws Exception {
        String endpointConfig = endpointConfig(
                "\"production\":{\"enabled\":true,\"type\":\"BASIC\",\"customParameters\":{}}");

        MCPServerDTO dto = APIMappingUtil.fromAPItoMCPServerDTO(createMCPServer(endpointConfig), true, apiProvider);

        assertCustomParametersAreObject(dto, APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION);
    }

    @Test
    public void testObjectCustomParametersInSandboxEndpoint() throws Exception {
        String endpointConfig = endpointConfig(
                "\"sandbox\":{\"enabled\":true,\"type\":\"BASIC\",\"customParameters\":{}}");

        MCPServerDTO dto = APIMappingUtil.fromAPItoMCPServerDTO(createMCPServer(endpointConfig), true, apiProvider);

        assertCustomParametersAreObject(dto, APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX);
    }

    @Test
    public void testSerializedCustomParametersRemainSupported() throws Exception {
        String endpointConfig = endpointConfig(
                "\"production\":{\"enabled\":true,\"type\":\"BASIC\",\"customParameters\":\"{}\"}");

        MCPServerDTO dto = APIMappingUtil.fromAPItoMCPServerDTO(createMCPServer(endpointConfig), true, apiProvider);

        assertCustomParametersAreObject(dto, APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION);
    }

    @Test
    public void testOAuthClientSecretsForUppercaseProductionAndLowercaseSandbox() throws Exception {
        String endpointConfig = endpointConfig(
                "\"production\":{\"enabled\":true,\"type\":\"OAUTH\",\"clientSecret\":\"production-cipher\"},"
                        + "\"sandbox\":{\"enabled\":true,\"type\":\"oauth\","
                        + "\"clientSecret\":\"sandbox-cipher\"}");

        MCPServerDTO dto = APIMappingUtil.fromAPItoMCPServerDTO(createMCPServer(endpointConfig), true, apiProvider);

        assertClientSecret(dto, APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "decrypted-production-cipher");
        assertClientSecret(dto, APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "decrypted-sandbox-cipher");
        Mockito.verify(cryptoUtil, Mockito.times(2)).base64DecodeAndDecrypt(Mockito.anyString());
    }

    @Test
    public void testOAuthClientSecretsForLowercaseProductionAndUppercaseSandbox() throws Exception {
        String endpointConfig = endpointConfig(
                "\"production\":{\"enabled\":true,\"type\":\"oauth\",\"clientSecret\":\"production-cipher\"},"
                        + "\"sandbox\":{\"enabled\":true,\"type\":\"OAUTH\","
                        + "\"clientSecret\":\"sandbox-cipher\"}");

        MCPServerDTO dto = APIMappingUtil.fromAPItoMCPServerDTO(createMCPServer(endpointConfig), true, apiProvider);

        assertClientSecret(dto, APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "decrypted-production-cipher");
        assertClientSecret(dto, APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "decrypted-sandbox-cipher");
        Mockito.verify(cryptoUtil, Mockito.times(2)).base64DecodeAndDecrypt(Mockito.anyString());
    }

    @Test
    public void testMCPDTOEndpointSecurityTypesRemainUnchanged() throws Exception {
        Map<String, Object> production = oauthEndpointSecurity("OAUTH", "production-cipher");
        Map<String, Object> sandbox = oauthEndpointSecurity("oauth", "sandbox-cipher");
        Map<String, Object> endpointSecurity = new LinkedHashMap<>();
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION, production);
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX, sandbox);
        Map<String, Object> endpointConfig = new LinkedHashMap<>();
        endpointConfig.put(APIConstants.ENDPOINT_SECURITY, endpointSecurity);
        MCPServerDTO dto = createMCPServerDTO(endpointConfig);

        API api = APIMappingUtil.fromMCPServerDTOtoAPI(dto, PROVIDER);

        JSONObject storedEndpointConfig = (JSONObject) new JSONParser().parse(api.getEndpointConfig());
        Map storedEndpointSecurity = (Map) storedEndpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        Map storedProduction = (Map) storedEndpointSecurity.get(
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION);
        Map storedSandbox = (Map) storedEndpointSecurity.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX);
        Assert.assertEquals("OAUTH", storedProduction.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_TYPE));
        Assert.assertEquals("production-cipher",
                storedProduction.get(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET));
        Assert.assertEquals("oauth", storedSandbox.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_TYPE));
        Assert.assertEquals("sandbox-cipher", storedSandbox.get(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET));
    }

    private static API createMCPServer(String endpointConfig) {
        APIIdentifier identifier = new APIIdentifier(PROVIDER, "EndpointSecurityMCP", "1.0.0");
        API api = new API(identifier);
        api.setUUID("endpoint-security-mcp-id");
        api.setUuid("endpoint-security-mcp-id");
        api.setContextTemplate("/endpoint-security-mcp");
        api.setEndpointConfig(endpointConfig);
        api.setSwaggerDefinition(SWAGGER);
        api.setStatus(APIConstants.CREATED);
        api.setType(APIConstants.API_TYPE_MCP);
        api.setTransports(APIConstants.HTTP_PROTOCOL);
        api.setVisibility(APIConstants.PUBLIC_STORE_VISIBILITY);
        api.setGatewayVendor(APIConstants.WSO2_GATEWAY_ENVIRONMENT);
        api.setTags(Collections.emptySet());
        api.setAvailableTiers(Collections.emptySet());
        api.setUriTemplates(Collections.emptySet());
        api.setCorsConfiguration(new CORSConfiguration(false, Collections.emptyList(), false,
                Collections.emptyList(), Collections.emptyList()));
        return api;
    }

    private static MCPServerDTO createMCPServerDTO(Map<String, Object> endpointConfig) {
        MCPServerDTO dto = new MCPServerDTO();
        dto.setName("EndpointSecurityMCP");
        dto.setVersion("1.0.0");
        dto.setContext("/endpoint-security-mcp");
        dto.setEndpointConfig(endpointConfig);
        dto.setPolicies(Collections.emptyList());
        dto.setOperations(Collections.emptyList());
        dto.setCategories(Collections.emptyList());
        dto.setSecurityScheme(Collections.emptyList());
        return dto;
    }

    private static Map<String, Object> oauthEndpointSecurity(String type, String clientSecret) {
        Map<String, Object> endpointSecurity = new LinkedHashMap<>();
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_ENABLED, true);
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_TYPE, type);
        endpointSecurity.put(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET, clientSecret);
        return endpointSecurity;
    }

    private static String endpointConfig(String endpointSecurityEntry) {
        return "{\"endpoint_type\":\"http\",\"endpoint_security\":{" + endpointSecurityEntry + "}}";
    }

    private static void assertCustomParametersAreObject(MCPServerDTO dto, String environment) {
        Assert.assertTrue("Endpoint config should be represented as a map", dto.getEndpointConfig() instanceof Map);
        Map endpointConfig = (Map) dto.getEndpointConfig();
        Map endpointSecurity = (Map) endpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        Map environmentSecurity = (Map) endpointSecurity.get(environment);
        Object customParameters = environmentSecurity.get(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS);
        Assert.assertTrue(environment + " customParameters should be represented as a JSON object",
                customParameters instanceof Map);
    }

    private static void assertClientSecret(MCPServerDTO dto, String environment, String expectedClientSecret) {
        Map endpointConfig = (Map) dto.getEndpointConfig();
        Map endpointSecurity = (Map) endpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        Map environmentSecurity = (Map) endpointSecurity.get(environment);
        Assert.assertEquals(expectedClientSecret,
                environmentSecurity.get(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET));
    }
}
