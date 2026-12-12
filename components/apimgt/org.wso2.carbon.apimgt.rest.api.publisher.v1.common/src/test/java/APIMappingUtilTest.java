/*
 * Copyright (c) 2024-2026, Choreo Labs LLC. (https://choreolabs.com).
 *
 * Choreo Labs licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.APIProvider;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.APIManagerConfiguration;
import org.wso2.carbon.apimgt.impl.APIManagerConfigurationService;
import org.wso2.carbon.apimgt.impl.APIManagerConfigurationServiceImpl;
import org.wso2.carbon.apimgt.impl.dto.OrgAccessControl;
import org.wso2.carbon.apimgt.impl.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.common.mappings.APIMappingUtil;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIInfoAdditionalPropertiesDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIInfoAdditionalPropertiesMapDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIInfoDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIListDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIOperationPoliciesDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIOperationsDTO;
import org.wso2.carbon.core.util.CryptoUtil;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RunWith(PowerMockRunner.class)
@PrepareForTest({APIManagerConfiguration.class, CryptoUtil.class, APIUtil.class, RestApiCommonUtil.class})
public class APIMappingUtilTest {

    private APIManagerConfiguration config;
    private static final String url = "http://maps.googleapis.com/maps/api/geocode/json?address=Colombo";
    private static final String PROTOTYPED = "prototyped";
    private static final String PROVIDER = "admin";
    private static final String ENABLE_API_POLICIES = "false";
    private static final String AUTHORIZATION_HEADER = "authorization";
    private static final String ALLOW_METHOD = "GET";
    private static final String ALLOW_ORIGIN = "*";
    private static final String TARGET = "/*";
    private final APIDTO apidto = new APIDTO();

    @Before
    public void setup() {

        apidto.setName("testPrototypedAPI");
        apidto.setContext("/test");
        apidto.setVersion("1.0.0");
        APIOperationsDTO apiOperationsDTO = new APIOperationsDTO();
        apiOperationsDTO.setId("");
        apiOperationsDTO.setTarget(TARGET);
        apiOperationsDTO.setVerb(ALLOW_METHOD);
        apiOperationsDTO.setAuthType(APIConstants.OASResourceAuthTypes.APPLICATION_OR_APPLICATION_USER);
        apiOperationsDTO.setThrottlingPolicy(APIConstants.UNLIMITED_TIER);
        APIOperationPoliciesDTO apiOperationPoliciesDTO = new APIOperationPoliciesDTO();
        apiOperationsDTO.setOperationPolicies(apiOperationPoliciesDTO);
        List<APIOperationsDTO> operationList = new ArrayList<>();
        operationList.add(apiOperationsDTO);
        apidto.setOperations(operationList);
        apidto.setLifeCycleStatus(APIConstants.CREATED);
        config = Mockito.mock(APIManagerConfiguration.class);
        OrgAccessControl orgAccessControl = Mockito.mock(OrgAccessControl.class);
        APIManagerConfigurationService apiManagerConfigurationService = new APIManagerConfigurationServiceImpl(config);
        ServiceReferenceHolder.getInstance().setAPIManagerConfigurationService(apiManagerConfigurationService);
        APIManagerConfiguration config = ServiceReferenceHolder.getInstance().getAPIManagerConfigurationService()
                .getAPIManagerConfiguration();
        Mockito.when(config.getFirstProperty(APIConstants.CORS_CONFIGURATION_ACCESS_CTL_ALLOW_HEADERS))
                .thenReturn(AUTHORIZATION_HEADER);
        Mockito.when(config.getFirstProperty(APIConstants.CORS_CONFIGURATION_ACCESS_CTL_ALLOW_METHODS))
                .thenReturn(ALLOW_METHOD);
        Mockito.when(config.getFirstProperty(APIConstants.CORS_CONFIGURATION_ACCESS_CTL_ALLOW_ORIGIN))
                .thenReturn(ALLOW_ORIGIN);
        Mockito.when(config.getOrgAccessControl()).thenReturn(orgAccessControl);
        Mockito.when(orgAccessControl.isEnabled()).thenReturn(false);
    }

    @Test
    public void testPrototypeEndpointConfig() throws Exception {

        LinkedHashMap<String, Object> endpointConfigObj = new LinkedHashMap<>();
        LinkedHashMap<String, String> endpointObj = new LinkedHashMap<>();
        endpointObj.put(APIConstants.ENDPOINT_URL, url);
        endpointConfigObj.put(APIConstants.API_ENDPOINT_CONFIG_PROTOCOL_TYPE,
                APIConstants.HTTP_TRANSPORT_PROTOCOL_NAME);
        endpointConfigObj.put(APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS, endpointObj);
        endpointConfigObj.put(APIConstants.ENDPOINT_SANDBOX_ENDPOINTS, endpointObj);
        endpointConfigObj.put(APIConstants.IMPLEMENTATION_STATUS, PROTOTYPED);
        apidto.setEndpointConfig(endpointConfigObj);
        API model = APIMappingUtil.fromDTOtoAPI(apidto, PROVIDER);
        JsonParser jsonParser = new JsonParser();
        JsonObject endpointConfig = jsonParser.parse(model.getEndpointConfig()).getAsJsonObject();
        Assert.assertFalse("implementation_status flag not found",
                endpointConfig.has(APIConstants.IMPLEMENTATION_STATUS));
    }

    /**
     * Context mapping of APIs owned by the API Platform gateway (issue 21228) next to the existing behaviour for
     * every other DTO. Columns: context, version, initiatedFromGateway, gatewayType, expected template, expected
     * context.
     */
    @Test
    public void testContextMappingTable() throws Exception {

        Object[][] rows = {
                // ordinary APIs: the version segment is always appended / kept (old behaviour, unchanged)
                {"/test", "1.0.0", null, null, "/test/{version}", "/test/1.0.0"},
                {"test", "1.0.0", null, null, "/test/{version}", "/test/1.0.0"},
                {"/x/v2", "v2.0.0", null, null, "/x/v2/{version}", "/x/v2/v2.0.0"},
                {"/x/{version}", "v1", null, null, "/x/{version}", "/x/v1"},
                {"/{version}/x", "v1", null, null, "/{version}/x", "/v1/x"},
                // claims of gateway ownership that are not complete keep the old behaviour
                {"/x/v2", "v2.0.0", true, "Synapse", "/x/v2/{version}", "/x/v2/v2.0.0"},
                {"/x/v2", "v2.0.0", true, null, "/x/v2/{version}", "/x/v2/v2.0.0"},
                {"/x/v2", "v2.0.0", false, "APIPlatform", "/x/v2/{version}", "/x/v2/v2.0.0"},
                {"/x/v2", "v2.0.0", null, "APIPlatform", "/x/v2/{version}", "/x/v2/v2.0.0"},
                // API Platform gateway APIs: the context is stored as sent, a {version} placeholder is kept
                {"/x/v2", "v2.0.0", true, "APIPlatform", "/x/v2", "/x/v2"},
                {"/shop", "v2", true, "APIPlatform", "/shop", "/shop"},
                {"shop", "v2", true, "apiplatform", "/shop", "/shop"},
                {"/x/{version}", "v1", true, "APIPlatform", "/x/{version}", "/x/v1"},
                {"/{version}/x", "v1", true, "APIPlatform", "/{version}/x", "/v1/x"},
        };
        for (Object[] row : rows) {
            APIDTO dto = new APIDTO();
            dto.setName("synctest-ctx");
            dto.setVersion((String) row[1]);
            dto.setContext((String) row[0]);
            dto.setInitiatedFromGateway((Boolean) row[2]);
            dto.setGatewayType((String) row[3]);
            dto.setLifeCycleStatus(APIConstants.CREATED);
            dto.setOperations(apidto.getOperations());
            API model = APIMappingUtil.fromDTOtoAPI(dto, PROVIDER);
            String label = java.util.Arrays.toString(row);
            Assert.assertEquals("template " + label, row[4], model.getContextTemplate());
            Assert.assertEquals("context " + label, row[5], model.getContext());
        }
    }

    /**
     * Context shown to clients (Publisher Try Out, export) for a stored template. A trailing {version} is removed
     * for every API except one owned by the API Platform gateway, which is served exactly as stored (issue 21228).
     * Columns: stored template, initiatedFromGateway, gatewayType, expected DTO context.
     */
    @Test
    public void testContextForDto() throws Exception {

        Object[][] rows = {
                // ordinary APIs: the trailing {version} is removed, as before
                {"/x/{version}", false, null, "/x"},
                {"/x/{version}", false, "Synapse", "/x"},
                {"/x/{version}", true, "Synapse", "/x"},
                {"/x/{version}", false, "APIPlatform", "/x"},
                {"/x", false, null, "/x"},
                {"/{version}/x", false, null, "/{version}/x"},
                // API Platform gateway APIs: the template is shown as stored
                {"/x/{version}", true, "APIPlatform", "/x/{version}"},
                {"/x/{version}", true, "apiplatform", "/x/{version}"},
                {"/x", true, "APIPlatform", "/x"},
                {"/x/v2", true, "APIPlatform", "/x/v2"},
                {"/{version}/x", true, "APIPlatform", "/{version}/x"},
        };
        for (Object[] row : rows) {
            Assert.assertEquals("context " + java.util.Arrays.toString(row), row[3],
                    APIMappingUtil.getContextForDto((String) row[0], (Boolean) row[1], (String) row[2]));
        }
    }

    /** What the DTO shows for a gateway-owned API imports back to the same stored context. */
    @Test
    public void testGatewayOwnedContextSurvivesDtoRoundTrip() throws Exception {

        for (String template : new String[]{"/x/{version}", "/x", "/x/v1"}) {
            APIDTO dto = new APIDTO();
            dto.setName("synctest-dto");
            dto.setVersion("v1");
            dto.setContext(APIMappingUtil.getContextForDto(template, true, "APIPlatform"));
            dto.setInitiatedFromGateway(true);
            dto.setGatewayType("APIPlatform");
            dto.setLifeCycleStatus(APIConstants.CREATED);
            dto.setOperations(apidto.getOperations());

            API reimported = APIMappingUtil.fromDTOtoAPI(dto, PROVIDER);

            Assert.assertEquals("template " + template, template, reimported.getContextTemplate());
            Assert.assertEquals("context " + template, template.replace("{version}", "v1"),
                    reimported.getContext());
        }
    }

    @Test
    public void testWsdlUrlMappingFromDtoToApiModel() throws APIManagementException {
        String expectedUrl = "http://example.com/service?wsdl";
        apidto.setWsdlUrl(expectedUrl);

        API apiModel = APIMappingUtil.fromDTOtoAPI(apidto, PROVIDER);
        Assert.assertEquals("WSDL URL not set on API model", expectedUrl, apiModel.getWsdlUrl());
    }

    /**
     * Builds a minimal API model with two additional properties - one plain and one carrying the
     * "__display" suffix - to exercise the expandProperties mapping path of the API listing.
     */
    private API createApiWithAdditionalProperties() {

        API api = new API(new APIIdentifier(PROVIDER, "PizzaShackAPI", "1.0.0"));
        api.setUUID("873a103f-684b-470e-a4cb-a4b2a3d87ea1");
        api.setContextTemplate("/pizzashack");
        api.setStatus(APIConstants.PUBLISHED);
        api.setType(APIConstants.API_TYPE_HTTP);

        JSONObject additionalProperties = new JSONObject();
        additionalProperties.put("dept", "finance");
        additionalProperties.put("owner" + APIConstants.API_RELATED_CUSTOM_PROPERTIES_SURFIX, "jane");
        api.setAdditionalProperties(additionalProperties);
        return api;
    }

    @Test
    public void testFromAPIToInfoDTOWithoutExpandPropertiesKeepsDefaults() {

        APIInfoDTO apiInfoDTO = APIMappingUtil.fromAPIToInfoDTO(createApiWithAdditionalProperties(), false);

        Assert.assertTrue("additionalProperties must stay empty when expandProperties is false",
                apiInfoDTO.getAdditionalProperties().isEmpty());
        Assert.assertTrue("additionalPropertiesMap must stay empty when expandProperties is false",
                apiInfoDTO.getAdditionalPropertiesMap().isEmpty());
    }

    @Test
    public void testFromAPIToInfoDTOSingleArgumentOverloadKeepsIncludingAvailableProperties() {

        APIInfoDTO apiInfoDTO = APIMappingUtil.fromAPIToInfoDTO(createApiWithAdditionalProperties());

        Assert.assertEquals("The single argument overload must keep including the additional properties it "
                + "has always included", 2, apiInfoDTO.getAdditionalProperties().size());
        Assert.assertEquals("The single argument overload must keep including the additional properties it "
                + "has always included", 2, apiInfoDTO.getAdditionalPropertiesMap().size());
    }

    @Test
    public void testFromAPIToInfoDTOSingleArgumentOverloadHandlesAbsentProperties() {

        API api = createApiWithAdditionalProperties();
        api.setAdditionalProperties(null);

        APIInfoDTO apiInfoDTO = APIMappingUtil.fromAPIToInfoDTO(api);

        Assert.assertTrue("An API without additional properties must map to an empty list",
                apiInfoDTO.getAdditionalProperties().isEmpty());
        Assert.assertTrue("An API without additional properties must map to an empty map",
                apiInfoDTO.getAdditionalPropertiesMap().isEmpty());
    }

    @Test
    public void testFromAPIListToDTOSingleArgumentOverloadKeepsIncludingAvailableProperties()
            throws APIManagementException {

        List<API> apiList = new ArrayList<>();
        apiList.add(createApiWithAdditionalProperties());

        APIListDTO apiListDTO = (APIListDTO) APIMappingUtil.fromAPIListToDTO(apiList);

        Assert.assertEquals(2, apiListDTO.getList().get(0).getAdditionalProperties().size());
        Assert.assertEquals(2, apiListDTO.getList().get(0).getAdditionalPropertiesMap().size());
    }

    @Test
    public void testFromAPIToInfoDTOWithExpandPropertiesPopulatesBothFields() {

        APIInfoDTO apiInfoDTO = APIMappingUtil.fromAPIToInfoDTO(createApiWithAdditionalProperties(), true);

        List<APIInfoAdditionalPropertiesDTO> additionalProperties = apiInfoDTO.getAdditionalProperties();
        Assert.assertEquals(2, additionalProperties.size());
        for (APIInfoAdditionalPropertiesDTO property : additionalProperties) {
            if ("dept".equals(property.getName())) {
                Assert.assertEquals("finance", property.getValue());
                Assert.assertFalse("A property without the __display suffix is not displayable",
                        property.isDisplay());
            } else if ("owner".equals(property.getName())) {
                Assert.assertEquals("jane", property.getValue());
                Assert.assertTrue("A property with the __display suffix is displayable", property.isDisplay());
            } else {
                Assert.fail("Unexpected additional property " + property.getName());
            }
        }

        Map<String, APIInfoAdditionalPropertiesMapDTO> additionalPropertiesMap =
                apiInfoDTO.getAdditionalPropertiesMap();
        Assert.assertEquals(2, additionalPropertiesMap.size());

        APIInfoAdditionalPropertiesMapDTO deptProperty = additionalPropertiesMap.get("dept");
        Assert.assertEquals("dept", deptProperty.getName());
        Assert.assertEquals("finance", deptProperty.getValue());
        Assert.assertFalse(deptProperty.isDisplay());

        // The map is keyed by the raw property name, so the __display suffix is carried by the key while the
        // name is stripped. display is intentionally always false here - fromDTOtoAPI rebuilds the stored key
        // as <mapKey> + "__display" whenever isDisplay() is true, so a true value would round-trip a
        // displayable property back as "owner__display__display".
        APIInfoAdditionalPropertiesMapDTO ownerProperty = additionalPropertiesMap
                .get("owner" + APIConstants.API_RELATED_CUSTOM_PROPERTIES_SURFIX);
        Assert.assertEquals("The map entry name is stripped of the __display suffix", "owner",
                ownerProperty.getName());
        Assert.assertEquals("jane", ownerProperty.getValue());
        Assert.assertFalse("display must stay false so that fromDTOtoAPI does not append __display twice",
                ownerProperty.isDisplay());
    }

    @Test
    public void testFromAPIListToDTOPropagatesExpandProperties() throws APIManagementException {

        List<API> apiList = new ArrayList<>();
        apiList.add(createApiWithAdditionalProperties());

        // This is the call McpServersApiServiceImpl makes, so it pins the MCP server listing to its
        // pre-existing response shape even though the API model now carries the additional properties.
        APIListDTO notExpanded = (APIListDTO) APIMappingUtil.fromAPIListToDTO(apiList, false);
        Assert.assertTrue(notExpanded.getList().get(0).getAdditionalProperties().isEmpty());
        Assert.assertTrue(notExpanded.getList().get(0).getAdditionalPropertiesMap().isEmpty());

        APIListDTO expanded = (APIListDTO) APIMappingUtil.fromAPIListToDTO(apiList, true);
        Assert.assertEquals(2, expanded.getList().get(0).getAdditionalProperties().size());
        Assert.assertEquals(2, expanded.getList().get(0).getAdditionalPropertiesMap().size());
    }

    @Test
    public void testFromAPItoDTOWithJsonObjectCustomParameters() throws Exception {

        // Endpoint config as stored by a WSDL import where customParameters was sent as a JSON object
        String endpointConfig = "{\"endpoint_type\":\"http\","
                + "\"production_endpoints\":{\"url\":\"http://localhost:8080/prod\"},"
                + "\"sandbox_endpoints\":{\"url\":\"http://localhost:8080/sand\"},"
                + "\"endpoint_security\":{"
                + "\"production\":{\"enabled\":true,\"type\":\"BASIC\",\"username\":\"user\",\"customParameters\":{}},"
                + "\"sandbox\":{\"enabled\":true,\"type\":\"BASIC\",\"username\":\"user\",\"customParameters\":{}}}}";
        API model = APIMappingUtil.fromDTOtoAPI(apidto, PROVIDER);
        model.setEndpointConfig(endpointConfig);
        model.setSwaggerDefinition(
                "{\"openapi\":\"3.0.1\",\"info\":{\"title\":\"test\",\"version\":\"1.0.0\"},\"paths\":{}}");

        PowerMockito.mockStatic(CryptoUtil.class);
        PowerMockito.when(CryptoUtil.getDefaultCryptoUtil()).thenReturn(Mockito.mock(CryptoUtil.class));
        APIProvider apiProvider = Mockito.mock(APIProvider.class);
        // fromAPItoDTO reads tenant-conf (expose endpoint password flag) via the cache, which needs a Carbon runtime
        PowerMockito.stub(PowerMockito.method(APIUtil.class, "getTenantConfig", String.class))
                .toReturn(new JSONObject());
        // Scope mapping looks up the logged-in user's tenant from CarbonContext
        PowerMockito.stub(PowerMockito.method(RestApiCommonUtil.class, "getLoggedInUserTenantDomain"))
                .toReturn("carbon.super");

        // Threw ClassCastException (JSONObject cannot be cast to String) before the fix
        APIDTO dto = APIMappingUtil.fromAPItoDTO(model, apiProvider);

        JSONObject dtoEndpointConfig = (JSONObject) new JSONParser()
                .parse(new com.google.gson.Gson().toJson(dto.getEndpointConfig()));
        JSONObject endpointSecurity = (JSONObject) dtoEndpointConfig.get("endpoint_security");
        for (String env : new String[]{"production", "sandbox"}) {
            Object customParameters = ((JSONObject) endpointSecurity.get(env)).get("customParameters");
            Assert.assertTrue(env + " customParameters should be a JSON object",
                    customParameters instanceof JSONObject);
            Assert.assertTrue(env + " customParameters should be empty", ((JSONObject) customParameters).isEmpty());
        }
    }
}
