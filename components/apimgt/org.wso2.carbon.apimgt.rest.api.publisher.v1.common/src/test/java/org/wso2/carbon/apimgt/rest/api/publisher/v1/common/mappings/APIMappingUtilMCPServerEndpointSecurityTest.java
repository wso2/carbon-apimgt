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

import java.util.Collections;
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

    @Before
    public void setUp() throws Exception {
        apiProvider = Mockito.mock(APIProvider.class);
        Mockito.when(apiProvider.getAllSharedScopeKeys("carbon.super")).thenReturn(Collections.emptySet());

        PowerMockito.mockStatic(APIUtil.class);
        PowerMockito.when(APIUtil.replaceEmailDomainBack(PROVIDER)).thenReturn(PROVIDER);
        PowerMockito.when(APIUtil.isOrganizationAccessControlEnabled()).thenReturn(false);

        CryptoUtil cryptoUtil = Mockito.mock(CryptoUtil.class);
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
}
