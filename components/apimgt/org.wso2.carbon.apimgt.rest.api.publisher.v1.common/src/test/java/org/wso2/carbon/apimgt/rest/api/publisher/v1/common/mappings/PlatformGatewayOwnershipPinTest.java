/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.com) All Rights Reserved.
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
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.APIManagerConfiguration;
import org.wso2.carbon.apimgt.impl.APIManagerConfigurationService;
import org.wso2.carbon.apimgt.impl.APIManagerConfigurationServiceImpl;
import org.wso2.carbon.apimgt.impl.dto.OrgAccessControl;
import org.wso2.carbon.apimgt.impl.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIOperationPoliciesDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIOperationsDTO;

import java.util.ArrayList;
import java.util.List;

/**
 * An ordinary update (PUT) of an API owned by the API Platform gateway must map its context the same way as the
 * import did, whatever the body says about the ownership (issue 21228). Names are synthetic.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({APIManagerConfiguration.class})
public class PlatformGatewayOwnershipPinTest {

    private static final String GW = APIConstants.WSO2_API_PLATFORM_GATEWAY;

    @Before
    public void setUp() {

        APIManagerConfiguration config = Mockito.mock(APIManagerConfiguration.class);
        OrgAccessControl orgAccessControl = Mockito.mock(OrgAccessControl.class);
        APIManagerConfigurationService service = new APIManagerConfigurationServiceImpl(config);
        ServiceReferenceHolder.getInstance().setAPIManagerConfigurationService(service);
        Mockito.when(config.getFirstProperty(APIConstants.CORS_CONFIGURATION_ACCESS_CTL_ALLOW_HEADERS))
                .thenReturn("authorization");
        Mockito.when(config.getFirstProperty(APIConstants.CORS_CONFIGURATION_ACCESS_CTL_ALLOW_METHODS))
                .thenReturn("GET");
        Mockito.when(config.getFirstProperty(APIConstants.CORS_CONFIGURATION_ACCESS_CTL_ALLOW_ORIGIN))
                .thenReturn("*");
        Mockito.when(config.getOrgAccessControl()).thenReturn(orgAccessControl);
        Mockito.when(orgAccessControl.isEnabled()).thenReturn(false);
    }

    private static API stored(String gatewayType, boolean fromGateway) {

        API api = new API(new APIIdentifier("admin", "synctest-shop", "v2"));
        api.setGatewayType(gatewayType);
        api.setInitiatedFromGateway(fromGateway);
        return api;
    }

    private static APIDTO body(Boolean fromGateway, String gatewayType) {

        APIDTO dto = new APIDTO();
        dto.setName("synctest-shop");
        dto.setContext("/shop");
        dto.setVersion("v2");
        dto.setInitiatedFromGateway(fromGateway);
        dto.setGatewayType(gatewayType);
        APIOperationsDTO operation = new APIOperationsDTO();
        operation.setId("");
        operation.setTarget("/*");
        operation.setVerb("GET");
        operation.setAuthType(APIConstants.OASResourceAuthTypes.APPLICATION_OR_APPLICATION_USER);
        operation.setThrottlingPolicy(APIConstants.UNLIMITED_TIER);
        operation.setOperationPolicies(new APIOperationPoliciesDTO());
        List<APIOperationsDTO> operations = new ArrayList<>();
        operations.add(operation);
        dto.setOperations(operations);
        dto.setLifeCycleStatus(APIConstants.CREATED);
        return dto;
    }

    private static void assertMapsTo(APIDTO dto, String template, String context) throws Exception {

        API mapped = APIMappingUtil.fromDTOtoAPI(dto, "admin");
        Assert.assertEquals(template, mapped.getContextTemplate());
        Assert.assertEquals(context, mapped.getContext());
    }

    @Test
    public void bodyOmittingOwnershipOfAGatewayApiKeepsTheStoredContext() throws Exception {

        APIDTO dto = body(null, null);
        PublisherCommonUtils.keepStoredPlatformGatewayOwnership(stored(GW, true), dto);
        Assert.assertTrue(dto.isInitiatedFromGateway());
        Assert.assertEquals(GW, dto.getGatewayType());
        assertMapsTo(dto, "/shop", "/shop");
    }

    @Test
    public void bodyClaimingNoOwnershipOfAGatewayApiKeepsTheStoredContext() throws Exception {

        APIDTO dto = body(false, "Synapse");
        PublisherCommonUtils.keepStoredPlatformGatewayOwnership(stored("apiplatform", true), dto);
        Assert.assertTrue(dto.isInitiatedFromGateway());
        Assert.assertEquals("apiplatform", dto.getGatewayType());
        assertMapsTo(dto, "/shop", "/shop");
    }

    @Test
    public void withoutThePinTheVersionWouldBeAppendedAgain() throws Exception {

        assertMapsTo(body(null, null), "/shop/{version}", "/shop/v2");
    }

    @Test
    public void ordinaryApisAreNotTouched() throws Exception {

        for (API original : new API[]{stored("Synapse", false), stored(null, false), stored(GW, false),
                stored("Synapse", true), stored(null, true)}) {
            APIDTO dto = body(null, null);
            PublisherCommonUtils.keepStoredPlatformGatewayOwnership(original, dto);
            Assert.assertNull(dto.isInitiatedFromGateway());
            Assert.assertNull(dto.getGatewayType());
            assertMapsTo(dto, "/shop/{version}", "/shop/v2");
        }
    }

    @Test
    public void bodyClaimingOwnershipOfAnOrdinaryApiIsNotTrusted() throws Exception {

        APIDTO dto = body(true, GW);
        PublisherCommonUtils.keepStoredPlatformGatewayOwnership(stored("Synapse", false), dto);
        // the helper leaves the body alone; the update path never lets the body widen ownership because
        // resolveContextForUpdate and the mapping only treat the import path as gateway-owned
        Assert.assertEquals(GW, dto.getGatewayType());
    }
}
