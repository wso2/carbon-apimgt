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
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.powermock.reflect.Whitebox;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.APIProvider;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.MCPServerDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.MCPServerOperationDTO;
import org.wso2.carbon.core.util.CryptoException;
import org.wso2.carbon.core.util.CryptoUtil;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tests MCP server update preparation for endpoint-security normalization and secret handling.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({APIMappingUtil.class, APIUtil.class, CryptoUtil.class, RestApiCommonUtil.class})
public class PublisherCommonUtilsMCPServerEndpointSecurityTest {

    private static final String PROVIDER = "admin";
    private static final String STOP_AFTER_MAPPING = "stop after endpoint security mapping";
    private static final String[] TOKEN_SCOPES = {"apim:mcp_server_manage"};

    private APIProvider apiProvider;
    private CryptoUtil cryptoUtil;

    @Before
    public void setUp() throws Exception {
        apiProvider = Mockito.mock(APIProvider.class);
        Mockito.when(apiProvider.getTiers()).thenReturn(Collections.emptySet());

        PowerMockito.mockStatic(APIUtil.class);
        PowerMockito.mockStatic(RestApiCommonUtil.class);
        PowerMockito.when(RestApiCommonUtil.getLoggedInUserTenantDomain()).thenReturn("carbon.super");

        cryptoUtil = Mockito.mock(CryptoUtil.class);
        Mockito.when(cryptoUtil.encryptAndBase64Encode(ArgumentMatchers.any(byte[].class)))
                .thenAnswer(invocation -> "encrypted-" +
                        new String(invocation.getArgument(0), StandardCharsets.UTF_8));
        PowerMockito.mockStatic(CryptoUtil.class);
        PowerMockito.when(CryptoUtil.getDefaultCryptoUtil()).thenReturn(cryptoUtil);
    }

    @Test
    public void testUpdateNormalizesAndEncryptsProductionAndSandboxEndpointSecurity() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(
                endpointSecurityStage("plain-production-secret", "plain-production-parameter"),
                endpointSecurityStage("plain-sandbox-secret", "plain-sandbox-parameter")));
        AtomicReference<MCPServerDTO> mappedDTO = stopAfterMappingAndCaptureDTO();

        assertMappingStop(() -> PublisherCommonUtils.prepareForUpdateApi(
                createOriginalAPI(null), dto, apiProvider, TOKEN_SCOPES));

        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "encrypted-plain-production-secret", "encrypted-plain-production-parameter");
        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "encrypted-plain-sandbox-secret", "encrypted-plain-sandbox-parameter");
        Mockito.verify(cryptoUtil, Mockito.times(4))
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    @Test
    public void testUpdatePreservesLegacyCiphertextWhenNewValuesAreBlank() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(endpointSecurityStage("", ""), endpointSecurityStage("", "")));
        API originalAPI = createOriginalAPI(endpointConfig(
                endpointSecurityStage("legacy-cipher-production-secret", "legacy-cipher-production-parameter"),
                endpointSecurityStage("legacy-cipher-sandbox-secret", "legacy-cipher-sandbox-parameter")));
        Mockito.when(cryptoUtil.base64DecodeAndDecrypt(ArgumentMatchers.anyString()))
                .thenReturn("decrypted-value".getBytes(StandardCharsets.UTF_8));
        AtomicReference<MCPServerDTO> mappedDTO = stopAfterMappingAndCaptureDTO();

        assertMappingStop(() -> PublisherCommonUtils.prepareForUpdateApi(
                originalAPI, dto, apiProvider, TOKEN_SCOPES));

        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "legacy-cipher-production-secret", "legacy-cipher-production-parameter");
        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "legacy-cipher-sandbox-secret", "legacy-cipher-sandbox-parameter");
        assertOriginalEndpointSecurity(originalAPI, APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "legacy-cipher-production-secret", "legacy-cipher-production-parameter");
        assertOriginalEndpointSecurity(originalAPI, APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "legacy-cipher-sandbox-secret", "legacy-cipher-sandbox-parameter");
        assertProviderPreservesPreparedCredentials(mappedDTO.get(), originalAPI,
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "legacy-cipher-production-secret", "legacy-cipher-production-parameter");
        assertProviderPreservesPreparedCredentials(mappedDTO.get(), originalAPI,
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "legacy-cipher-sandbox-secret", "legacy-cipher-sandbox-parameter");
        Mockito.verify(cryptoUtil, Mockito.times(4))
                .base64DecodeAndDecrypt(ArgumentMatchers.anyString());
        Mockito.verify(cryptoUtil, Mockito.never())
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    @Test
    public void testBlankUpdateRejectsLegacyPlaintextClientSecret() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(endpointSecurityStage("", new LinkedHashMap<>()), null));
        API originalAPI = createOriginalAPI(endpointConfig(
                endpointSecurityStage("legacy-plaintext-secret", new LinkedHashMap<>()), null));
        Mockito.when(cryptoUtil.base64DecodeAndDecrypt("legacy-plaintext-secret"))
                .thenThrow(new CryptoException("decryption failed"));
        stopAfterMappingAndCaptureDTO();

        try {
            PublisherCommonUtils.prepareForUpdateApi(originalAPI, dto, apiProvider, TOKEN_SCOPES);
            Assert.fail("Expected legacy plaintext credentials to require explicit replacement");
        } catch (APIManagementException e) {
            Assert.assertEquals(902000, e.getErrorHandler().getErrorCode());
            Assert.assertFalse(e.getMessage().contains("legacy-plaintext-secret"));
        }
        Mockito.verify(cryptoUtil, Mockito.never())
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    @Test
    public void testBlankUpdateRejectsLegacyPlaintextCustomParameter() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(endpointSecurityStage("", ""), null));
        API originalAPI = createOriginalAPI(endpointConfig(
                endpointSecurityStage("stored-secret", "legacy-plaintext-parameter"), null));
        Mockito.when(cryptoUtil.base64DecodeAndDecrypt("legacy-plaintext-parameter"))
                .thenThrow(new CryptoException("decryption failed"));
        stopAfterMappingAndCaptureDTO();

        try {
            PublisherCommonUtils.prepareForUpdateApi(originalAPI, dto, apiProvider, TOKEN_SCOPES);
            Assert.fail("Expected legacy plaintext custom parameters to require explicit replacement");
        } catch (APIManagementException e) {
            Assert.assertEquals(902000, e.getErrorHandler().getErrorCode());
            Assert.assertFalse(e.getMessage().contains("legacy-plaintext-parameter"));
        }
        Mockito.verify(cryptoUtil, Mockito.never())
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    @Test
    public void testUpdatePreservesExistingEncryptedSecretsWhenNewValuesAreBlank() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(endpointSecurityStage("", ""), endpointSecurityStage("", "")));
        API originalAPI = createOriginalAPI(endpointConfig(
                endpointSecurityStage("cipher-production-secret", "cipher-production-parameter"),
                endpointSecurityStage("cipher-sandbox-secret", "cipher-sandbox-parameter")));
        Mockito.when(cryptoUtil.base64DecodeAndDecrypt(ArgumentMatchers.anyString()))
                .thenReturn("decrypted-value".getBytes(StandardCharsets.UTF_8));
        AtomicReference<MCPServerDTO> mappedDTO = stopAfterMappingAndCaptureDTO();

        assertMappingStop(() -> PublisherCommonUtils.prepareForUpdateApi(
                originalAPI, dto, apiProvider, TOKEN_SCOPES));

        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "cipher-production-secret", "cipher-production-parameter");
        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "cipher-sandbox-secret", "cipher-sandbox-parameter");
        Mockito.verify(cryptoUtil, Mockito.times(4))
                .base64DecodeAndDecrypt(ArgumentMatchers.anyString());
        Mockito.verify(cryptoUtil, Mockito.never())
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    @Test
    public void testExplicitReplacementsBypassOldSecretValidationAndCrossProviderBoundary() throws Exception {
        assertReplacementCredentialsCrossProviderBoundary(
                APIConstants.OAuthConstants.OAUTH, APIConstants.OAuthConstants.OAUTH,
                endpointSecurityStage("unclassifiable-production-secret", "unclassifiable-production-parameter"),
                endpointSecurityStage("unclassifiable-sandbox-secret", "unclassifiable-sandbox-parameter"));
    }

    @Test
    public void testLowercaseOAuthReplacementsCrossProviderBoundary() throws Exception {
        assertReplacementCredentialsCrossProviderBoundary(
                APIConstants.ENDPOINT_SECURITY_TYPE_OAUTH, APIConstants.ENDPOINT_SECURITY_TYPE_OAUTH,
                endpointSecurityStage(APIConstants.ENDPOINT_SECURITY_TYPE_OAUTH, true,
                        "old-production-secret", "old-production-parameter"),
                endpointSecurityStage(APIConstants.ENDPOINT_SECURITY_TYPE_OAUTH, true,
                        "old-sandbox-secret", "old-sandbox-parameter"));
    }

    @Test
    public void testOAuthReplacementsWithAbsentOldStagesCrossProviderBoundary() throws Exception {
        assertReplacementCredentialsCrossProviderBoundary(
                APIConstants.OAuthConstants.OAUTH, APIConstants.ENDPOINT_SECURITY_TYPE_OAUTH, null, null);
    }

    @Test
    public void testOAuthReplacementsWithDisabledOldStagesCrossProviderBoundary() throws Exception {
        assertReplacementCredentialsCrossProviderBoundary(
                APIConstants.ENDPOINT_SECURITY_TYPE_OAUTH, APIConstants.OAuthConstants.OAUTH,
                endpointSecurityStage(APIConstants.ENDPOINT_SECURITY_TYPE_OAUTH, false,
                        "old-production-secret", "old-production-parameter"),
                endpointSecurityStage(APIConstants.OAuthConstants.OAUTH, false,
                        "old-sandbox-secret", "old-sandbox-parameter"));
    }

    @Test
    public void testBlankUpdateRejectsUndecryptableStoredSecret() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(endpointSecurityStage("", new LinkedHashMap<>()), null));
        API originalAPI = createOriginalAPI(endpointConfig(
                endpointSecurityStage("undecryptable-secret", new LinkedHashMap<>()), null));
        Mockito.when(cryptoUtil.base64DecodeAndDecrypt("undecryptable-secret"))
                .thenThrow(new CryptoException("decryption failed"));
        stopAfterMappingAndCaptureDTO();

        try {
            PublisherCommonUtils.prepareForUpdateApi(originalAPI, dto, apiProvider, TOKEN_SCOPES);
            Assert.fail("Expected undecryptable stored credentials to be rejected");
        } catch (APIManagementException e) {
            Assert.assertEquals(902000, e.getErrorHandler().getErrorCode());
            Assert.assertFalse(e.getMessage().contains("undecryptable-secret"));
        }
        Mockito.verify(cryptoUtil, Mockito.never())
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    @Test
    public void testUpdateAcceptsSerializedCustomParameters() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        Map<String, Object> customParameters = customParameters("plain-custom-parameter");
        dto.setEndpointConfig(endpointConfig(
                endpointSecurityStage("plain-client-secret", (Object) JSONObject.toJSONString(customParameters)),
                null));
        AtomicReference<MCPServerDTO> mappedDTO = stopAfterMappingAndCaptureDTO();

        assertMappingStop(() -> PublisherCommonUtils.prepareForUpdateApi(
                createOriginalAPI(null), dto, apiProvider, TOKEN_SCOPES));

        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "encrypted-plain-client-secret", "encrypted-plain-custom-parameter");
        Mockito.verify(cryptoUtil, Mockito.times(2))
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    @Test
    public void testBasicUpdateNormalizesObjectCustomParameters() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(basicEndpointSecurityStage(new LinkedHashMap<>()), null));
        AtomicReference<MCPServerDTO> mappedDTO = stopAfterMappingAndCaptureDTO();

        assertMappingStop(() -> PublisherCommonUtils.prepareForUpdateApi(
                createOriginalAPI(null), dto, apiProvider, TOKEN_SCOPES));

        Map stage = getEndpointSecurityStage(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION);
        Assert.assertEquals("user", stage.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_USERNAME));
        Assert.assertEquals("pass", stage.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_PASSWORD));
        Assert.assertTrue(getSerializedCustomParameters(stage).isEmpty());
        Mockito.verify(cryptoUtil, Mockito.never())
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    @Test
    public void testUpdateNormalizesCorruptedOriginalBasicCustomParameters() throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(basicEndpointSecurityStage("{}"), null));
        API originalAPI = createOriginalAPI(endpointConfig(
                basicEndpointSecurityStage(new LinkedHashMap<>()), null));
        stopAfterMappingAndCaptureDTO();

        assertMappingStop(() -> PublisherCommonUtils.prepareForUpdateApi(
                originalAPI, dto, apiProvider, TOKEN_SCOPES));

        JSONObject originalEndpointConfig = (JSONObject) new JSONParser().parse(originalAPI.getEndpointConfig());
        Map originalEndpointSecurity = (Map) originalEndpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        Map originalProduction = (Map) originalEndpointSecurity.get(
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION);
        Assert.assertEquals("user",
                originalProduction.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_USERNAME));
        Assert.assertEquals("pass",
                originalProduction.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_PASSWORD));
        Assert.assertTrue(getSerializedCustomParameters(originalProduction).isEmpty());
        Mockito.verify(cryptoUtil, Mockito.never())
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    private static MCPServerDTO createMCPServerDTO() {
        MCPServerDTO dto = new MCPServerDTO();
        dto.setName("EndpointSecurityMCP");
        dto.setContext("/endpoint-security-mcp");
        dto.setPolicies(Collections.emptyList());
        dto.setSecurityScheme(Collections.emptyList());
        dto.setVisibility(MCPServerDTO.VisibilityEnum.PUBLIC);
        dto.setOperations(Collections.singletonList(new MCPServerOperationDTO()));
        return dto;
    }

    private static API createOriginalAPI(Map<String, Object> endpointConfig) {
        API api = new API(new APIIdentifier(PROVIDER, "EndpointSecurityMCP", "1.0.0"));
        api.setUUID("endpoint-security-mcp-id");
        api.setUuid("endpoint-security-mcp-id");
        api.setContextTemplate("/endpoint-security-mcp");
        api.setStatus(APIConstants.CREATED);
        api.setOrganization("carbon.super");
        api.setEndpointConfig(endpointConfig == null ? null : JSONObject.toJSONString(endpointConfig));
        return api;
    }

    private static Map<String, Object> endpointConfig(Map<String, Object> production,
                                                       Map<String, Object> sandbox) {
        Map<String, Object> endpointSecurity = new LinkedHashMap<>();
        if (production != null) {
            endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION, production);
        }
        if (sandbox != null) {
            endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX, sandbox);
        }
        Map<String, Object> endpointConfig = new LinkedHashMap<>();
        endpointConfig.put(APIConstants.ENDPOINT_SECURITY, endpointSecurity);
        return endpointConfig;
    }

    private static Map<String, Object> endpointSecurityStage(String clientSecret, String customParameterValue) {
        return endpointSecurityStage(APIConstants.OAuthConstants.OAUTH, true, clientSecret,
                customParameters(customParameterValue));
    }

    private static Map<String, Object> endpointSecurityStage(String type, boolean enabled, String clientSecret,
                                                              String customParameterValue) {
        return endpointSecurityStage(type, enabled, clientSecret, customParameters(customParameterValue));
    }

    private static Map<String, Object> customParameters(String customParameterValue) {
        Map<String, Object> customParameter = new LinkedHashMap<>();
        customParameter.put(APIConstants.OAuthConstants.CUSTOM_PARAMETERS_VALUE, customParameterValue);
        customParameter.put(APIConstants.OAuthConstants.CUSTOM_PARAMETERS_SECURED, true);
        Map<String, Object> customParameters = new LinkedHashMap<>();
        customParameters.put("token", customParameter);
        return customParameters;
    }

    private static Map<String, Object> endpointSecurityStage(String clientSecret, Object customParameters) {
        return endpointSecurityStage(APIConstants.OAuthConstants.OAUTH, true, clientSecret, customParameters);
    }

    private static Map<String, Object> endpointSecurityStage(String type, boolean enabled, String clientSecret,
                                                              Object customParameters) {
        Map<String, Object> endpointSecurity = new LinkedHashMap<>();
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_ENABLED, enabled);
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_TYPE, type);
        endpointSecurity.put(APIConstants.OAuthConstants.OAUTH_CLIENT_ID, "client-id");
        endpointSecurity.put(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET, clientSecret);
        endpointSecurity.put(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS, customParameters);
        return endpointSecurity;
    }

    private static Map<String, Object> basicEndpointSecurityStage(Object customParameters) {
        Map<String, Object> endpointSecurity = new LinkedHashMap<>();
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_ENABLED, true);
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_TYPE, "BASIC");
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_USERNAME, "user");
        endpointSecurity.put(APIConstants.OAuthConstants.ENDPOINT_SECURITY_PASSWORD, "pass");
        endpointSecurity.put(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS, customParameters);
        return endpointSecurity;
    }

    private static AtomicReference<MCPServerDTO> stopAfterMappingAndCaptureDTO() throws Exception {
        AtomicReference<MCPServerDTO> mappedDTO = new AtomicReference<>();
        PowerMockito.mockStatic(APIMappingUtil.class);
        PowerMockito.when(APIMappingUtil.fromMCPServerDTOtoAPI(
                ArgumentMatchers.any(MCPServerDTO.class), ArgumentMatchers.anyString())).thenAnswer(invocation -> {
                    mappedDTO.set(invocation.getArgument(0));
                    throw new APIManagementException(STOP_AFTER_MAPPING);
                });
        return mappedDTO;
    }

    private static void assertMappingStop(ThrowingRunnable action) throws Exception {
        try {
            action.run();
            Assert.fail("Expected the test mapper to stop update preparation");
        } catch (APIManagementException e) {
            Assert.assertEquals(STOP_AFTER_MAPPING, e.getMessage());
        }
    }

    private static void assertNormalizedAndEncrypted(MCPServerDTO dto, String environment,
                                                      String expectedClientSecret,
                                                      String expectedCustomParameterValue) throws Exception {
        Assert.assertNotNull("MCP server DTO should reach the mapper", dto);
        Map stage = getEndpointSecurityStage(dto, environment);
        Assert.assertEquals(expectedClientSecret,
                stage.get(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET));

        JSONObject customParameters = getSerializedCustomParameters(stage);
        Map customParameter = (Map) customParameters.get("token");
        Assert.assertEquals(expectedCustomParameterValue,
                customParameter.get(APIConstants.OAuthConstants.CUSTOM_PARAMETERS_VALUE));
    }

    private void assertReplacementCredentialsCrossProviderBoundary(String productionType, String sandboxType,
                                                                    Map<String, Object> oldProduction,
                                                                    Map<String, Object> oldSandbox) throws Exception {
        MCPServerDTO dto = createMCPServerDTO();
        dto.setEndpointConfig(endpointConfig(
                endpointSecurityStage(productionType, true, "replacement-production-secret",
                        "replacement-production-parameter"),
                endpointSecurityStage(sandboxType, true, "replacement-sandbox-secret",
                        "replacement-sandbox-parameter")));
        API originalAPI = createOriginalAPI(endpointConfig(oldProduction, oldSandbox));
        Mockito.when(cryptoUtil.base64DecodeAndDecrypt(ArgumentMatchers.anyString()))
                .thenThrow(new CryptoException("decryption failed"));
        AtomicReference<MCPServerDTO> mappedDTO = stopAfterMappingAndCaptureDTO();

        assertMappingStop(() -> PublisherCommonUtils.prepareForUpdateApi(
                originalAPI, dto, apiProvider, TOKEN_SCOPES));

        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "encrypted-replacement-production-secret", "encrypted-replacement-production-parameter");
        assertNormalizedAndEncrypted(mappedDTO.get(),
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "encrypted-replacement-sandbox-secret", "encrypted-replacement-sandbox-parameter");
        assertProviderPreservesPreparedCredentials(mappedDTO.get(), originalAPI,
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_PRODUCTION,
                "encrypted-replacement-production-secret", "encrypted-replacement-production-parameter");
        assertProviderPreservesPreparedCredentials(mappedDTO.get(), originalAPI,
                APIConstants.OAuthConstants.ENDPOINT_SECURITY_SANDBOX,
                "encrypted-replacement-sandbox-secret", "encrypted-replacement-sandbox-parameter");
        Mockito.verify(cryptoUtil, Mockito.never())
                .base64DecodeAndDecrypt(ArgumentMatchers.anyString());
        Mockito.verify(cryptoUtil, Mockito.times(4))
                .encryptAndBase64Encode(ArgumentMatchers.any(byte[].class));
    }

    private static void assertOriginalEndpointSecurity(API originalAPI, String environment,
                                                       String expectedClientSecret,
                                                       String expectedCustomParameterValue) throws Exception {
        JSONObject endpointConfig = (JSONObject) new JSONParser().parse(originalAPI.getEndpointConfig());
        Map endpointSecurity = (Map) endpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        Map stage = (Map) endpointSecurity.get(environment);
        Assert.assertEquals(expectedClientSecret,
                stage.get(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET));
        JSONObject customParameters = getSerializedCustomParameters(stage);
        Map customParameter = (Map) customParameters.get("token");
        Assert.assertEquals(expectedCustomParameterValue,
                customParameter.get(APIConstants.OAuthConstants.CUSTOM_PARAMETERS_VALUE));
    }

    private static void assertProviderPreservesPreparedCredentials(MCPServerDTO dto, API originalAPI,
                                                                   String environment, String expectedClientSecret,
                                                                   String expectedCustomParameterValue)
            throws Exception {
        JSONObject updatedEndpointConfig = (JSONObject) new JSONParser().parse(
                JSONObject.toJSONString((Map) dto.getEndpointConfig()));
        JSONObject oldEndpointConfig = (JSONObject) new JSONParser().parse(originalAPI.getEndpointConfig());
        Class<?> providerClass = Class.forName("org.wso2.carbon.apimgt.impl.APIProviderImpl");
        Object provider = Whitebox.newInstance(providerClass);
        Map endpointSecurity = (Map) updatedEndpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        Map stage = (Map) endpointSecurity.get(environment);
        String endpointSecurityType = (String) stage.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_TYPE);
        Map oldEndpointSecurity = (Map) oldEndpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        Map oldStage = (Map) oldEndpointSecurity.get(environment);
        if (oldStage != null) {
            Assert.assertEquals(expectedClientSecret,
                    oldStage.get(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET));
            JSONObject oldCustomParameters = getSerializedCustomParameters(oldStage);
            Map oldCustomParameter = (Map) oldCustomParameters.get("token");
            Assert.assertEquals(expectedCustomParameterValue,
                    oldCustomParameter.get(APIConstants.OAuthConstants.CUSTOM_PARAMETERS_VALUE));
        }

        Whitebox.invokeMethod(provider, "updateEndpointSecurity", updatedEndpointConfig, oldEndpointConfig);

        endpointSecurity = (Map) updatedEndpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        stage = (Map) endpointSecurity.get(environment);
        Assert.assertEquals(endpointSecurityType,
                stage.get(APIConstants.OAuthConstants.ENDPOINT_SECURITY_TYPE));
        Assert.assertEquals(expectedClientSecret,
                stage.get(APIConstants.OAuthConstants.OAUTH_CLIENT_SECRET));
        JSONObject customParameters = getSerializedCustomParameters(stage);
        Map customParameter = (Map) customParameters.get("token");
        Assert.assertEquals(expectedCustomParameterValue,
                customParameter.get(APIConstants.OAuthConstants.CUSTOM_PARAMETERS_VALUE));
    }

    private static Map getEndpointSecurityStage(MCPServerDTO dto, String environment) {
        Assert.assertNotNull("MCP server DTO should reach the mapper", dto);
        Map endpointConfig = (Map) dto.getEndpointConfig();
        Map endpointSecurity = (Map) endpointConfig.get(APIConstants.ENDPOINT_SECURITY);
        return (Map) endpointSecurity.get(environment);
    }

    private static JSONObject getSerializedCustomParameters(Map stage) throws Exception {
        Object customParametersValue = stage.get(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS);
        Assert.assertTrue("customParameters should use the serialized storage representation",
                customParametersValue instanceof String);
        return (JSONObject) new JSONParser().parse((String) customParametersValue);
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Exception;
    }
}
