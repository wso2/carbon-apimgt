/*
 * Copyright (c) 2026, Choreo Labs LLC. (https://choreolabs.com).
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

package org.wso2.carbon.apimgt.impl.restapi;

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
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.Scope;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;

import java.util.Arrays;
import java.util.LinkedHashSet;

@RunWith(PowerMockRunner.class)
@PrepareForTest({APIUtil.class})
public class CommonUtilsTest {

    private static final String USERNAME = "admin";
    private static final String ORGANIZATION = "carbon.super";

    private APIProvider apiProvider;

    @Before
    public void init() throws Exception {
        apiProvider = Mockito.mock(APIProvider.class);
        PowerMockito.mockStatic(APIUtil.class);
        PowerMockito.when(APIUtil.getInternalOrganizationId(ORGANIZATION)).thenReturn(-1234);
        PowerMockito.when(APIUtil.getTenantDomainFromTenantId(-1234)).thenReturn(ORGANIZATION);
    }

    @Test
    public void testValidateScopesLooksUpEachRoleOnce() throws Exception {
        PowerMockito.when(APIUtil.isRoleNameExist(Mockito.anyString(), Mockito.anyString())).thenReturn(true);

        CommonUtils.validateScopes(apiWithScopes(scope("scope1", "admin,creator"), scope("scope2", "admin"),
                scope("scope3", "creator, admin")), apiProvider, USERNAME);

        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.isRoleNameExist(USERNAME, "admin");
        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.isRoleNameExist(USERNAME, "creator");
        PowerMockito.verifyStatic(APIUtil.class, Mockito.never());
        APIUtil.isRoleNameExist(USERNAME, " admin");
    }

    @Test
    public void testValidateScopesRejectsMissingRole() throws Exception {
        PowerMockito.when(APIUtil.isRoleNameExist(USERNAME, "admin")).thenReturn(true);
        PowerMockito.when(APIUtil.isRoleNameExist(USERNAME, "missing_role")).thenReturn(false);

        try {
            CommonUtils.validateScopes(apiWithScopes(scope("scope1", "admin"), scope("scope2", "admin,missing_role")),
                    apiProvider, USERNAME);
            Assert.fail("Expected the scope with a missing role to be rejected");
        } catch (APIManagementException e) {
            Assert.assertEquals(ExceptionCodes.ROLE_DOES_NOT_EXIST.getErrorCode(),
                    e.getErrorHandler().getErrorCode());
            Assert.assertTrue(e.getMessage().contains("missing_role"));
        }
    }

    @Test
    public void testValidateScopesDoesNotValidateRolesOfSharedScopes() throws Exception {
        PowerMockito.when(APIUtil.isRoleNameExist(Mockito.anyString(), Mockito.anyString())).thenReturn(true);
        Mockito.when(apiProvider.isSharedScopeNameExists("shared_scope", -1234)).thenReturn(true);

        CommonUtils.validateScopes(apiWithScopes(scope("shared_scope", "shared_role"), scope("scope1", "admin")),
                apiProvider, USERNAME);

        PowerMockito.verifyStatic(APIUtil.class, Mockito.never());
        APIUtil.isRoleNameExist(USERNAME, "shared_role");
        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.isRoleNameExist(USERNAME, "admin");
    }

    private API apiWithScopes(Scope... scopes) {
        API api = new API(new APIIdentifier(USERNAME, "TestAPI", "1.0.0"));
        api.setOrganization(ORGANIZATION);
        api.setScopes(new LinkedHashSet<>(Arrays.asList(scopes)));
        return api;
    }

    private Scope scope(String key, String roles) {
        Scope scope = new Scope();
        scope.setKey(key);
        scope.setName(key);
        scope.setRoles(roles);
        return scope;
    }
}
