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
package org.wso2.carbon.apimgt.devops.impl.logging;

import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.core.classloader.annotations.SuppressStaticInitializationFor;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.model.APIInfo;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.dao.ApiMgtDAO;
import org.wso2.carbon.apimgt.impl.dao.LoggingMgtDAO;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;

/**
 * Tests that a successful per-API log level change is recorded in the audit log.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({APIUtil.class, ApiMgtDAO.class, LoggingMgtDAO.class, RestApiCommonUtil.class})
@SuppressStaticInitializationFor("org.wso2.carbon.apimgt.impl.utils.APIUtil")
@PowerMockIgnore({"javax.security.*", "javax.naming.*"})
public class APILoggingImplTest {

    private static final String TENANT = "carbon.super";
    private static final String API_ID = "00000000-0000-0000-0000-000000000001";
    private static final String API_NAME = "TestAPI";
    private static final String API_VERSION = "1.0.0";
    private static final String API_CONTEXT = "/testapi/1.0.0";
    private static final String USERNAME = "admin";

    private ApiMgtDAO apiMgtDAO;
    private LoggingMgtDAO loggingMgtDAO;
    private APILoggingImpl apiLoggingImpl;

    @Before
    public void init() throws Exception {
        apiMgtDAO = Mockito.mock(ApiMgtDAO.class);
        PowerMockito.mockStatic(ApiMgtDAO.class);
        Mockito.when(ApiMgtDAO.getInstance()).thenReturn(apiMgtDAO);
        APIInfo apiInfo = new APIInfo.Builder().id(API_ID).name(API_NAME).version(API_VERSION).context(API_CONTEXT)
                .build();
        Mockito.when(apiMgtDAO.getAPIInfoByUUID(API_ID)).thenReturn(apiInfo);
        Mockito.when(apiMgtDAO.getAPIContext(API_ID)).thenReturn(API_CONTEXT);

        loggingMgtDAO = Mockito.mock(LoggingMgtDAO.class);
        PowerMockito.mockStatic(LoggingMgtDAO.class);
        Mockito.when(LoggingMgtDAO.getInstance()).thenReturn(loggingMgtDAO);

        PowerMockito.mockStatic(RestApiCommonUtil.class);
        Mockito.when(RestApiCommonUtil.getLoggedInUsername()).thenReturn(USERNAME);
        PowerMockito.mockStatic(APIUtil.class);
        Mockito.when(APIUtil.hasPermission(Mockito.eq(USERNAME), Mockito.anyString())).thenReturn(true);

        apiLoggingImpl = new APILoggingImpl();
    }

    /**
     * An API-level change writes one log-level-changed audit entry with the API details, the organization and the
     * new log level, and without resource fields. The API details are read from the database only once.
     */
    @Test
    public void testAPILevelLogLevelChangeIsAudited() throws Exception {
        Mockito.when(loggingMgtDAO.checkIfAPIExists(TENANT, API_ID)).thenReturn(true);

        apiLoggingImpl.addUpdateAPILogger(TENANT, API_ID, "FULL", null, null);

        Mockito.verify(loggingMgtDAO).addAPILogger(TENANT, API_ID, "FULL");
        Mockito.verify(apiMgtDAO, Mockito.times(1)).getAPIInfoByUUID(API_ID);
        JSONObject info = getAuditInfo();
        Assert.assertEquals("FULL", info.get(APIConstants.AuditLogConstants.API_LOG_LEVEL));
        Assert.assertEquals(TENANT, info.get(APIConstants.AuditLogConstants.API_ORGANIZATION));
        Assert.assertEquals(API_ID, info.get(APIConstants.AuditLogConstants.API_ID));
        Assert.assertEquals(API_NAME, info.get(APIConstants.AuditLogConstants.NAME));
        Assert.assertEquals(API_VERSION, info.get(APIConstants.AuditLogConstants.VERSION));
        Assert.assertEquals(API_CONTEXT, info.get(APIConstants.AuditLogConstants.CONTEXT));
        Assert.assertFalse(info.containsKey(APIConstants.AuditLogConstants.API_RESOURCE_METHOD));
        Assert.assertFalse(info.containsKey(APIConstants.AuditLogConstants.API_RESOURCE_PATH));
    }

    /**
     * A resource-level change also records the resource method, in upper case, and the resource path.
     */
    @Test
    public void testResourceLevelLogLevelChangeIsAudited() throws Exception {
        Mockito.when(loggingMgtDAO.checkAPILoggerPerResourceAvailable(TENANT, API_ID, "GET", "/pets"))
                .thenReturn(true);

        apiLoggingImpl.addUpdateAPILogger(TENANT, API_ID, "STANDARD", "get", "/pets");

        Mockito.verify(loggingMgtDAO).addAPILoggerPerResource(TENANT, API_ID, "STANDARD", "GET", "/pets");
        JSONObject info = getAuditInfo();
        Assert.assertEquals("STANDARD", info.get(APIConstants.AuditLogConstants.API_LOG_LEVEL));
        Assert.assertEquals("GET", info.get(APIConstants.AuditLogConstants.API_RESOURCE_METHOD));
        Assert.assertEquals("/pets", info.get(APIConstants.AuditLogConstants.API_RESOURCE_PATH));
        Assert.assertEquals(API_ID, info.get(APIConstants.AuditLogConstants.API_ID));
        Assert.assertEquals(API_NAME, info.get(APIConstants.AuditLogConstants.NAME));
    }

    /**
     * A change for a resource that does not exist is rejected, and neither saved nor audited.
     */
    @Test
    public void testChangeForMissingResourceIsNotAudited() throws Exception {
        Mockito.when(loggingMgtDAO.checkAPILoggerPerResourceAvailable(TENANT, API_ID, "GET", "/missing"))
                .thenReturn(false);
        try {
            apiLoggingImpl.addUpdateAPILogger(TENANT, API_ID, "FULL", "GET", "/missing");
            Assert.fail("A change for a missing resource should be rejected");
        } catch (APIManagementException e) {
            // expected
        }
        Mockito.verify(loggingMgtDAO, Mockito.never()).addAPILoggerPerResource(Mockito.anyString(),
                Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString());
        verifyNotAudited();
    }

    /**
     * A change that cannot be saved fails and is not audited.
     */
    @Test
    public void testChangeThatCannotBeSavedIsNotAudited() throws Exception {
        Mockito.when(loggingMgtDAO.checkIfAPIExists(TENANT, API_ID)).thenReturn(true);
        Mockito.doThrow(new APIManagementException("Database error")).when(loggingMgtDAO)
                .addAPILogger(TENANT, API_ID, "FULL");
        try {
            apiLoggingImpl.addUpdateAPILogger(TENANT, API_ID, "FULL", null, null);
            Assert.fail("A failure to save the log level should fail the change");
        } catch (APIManagementException e) {
            // expected
        }
        verifyNotAudited();
    }

    /**
     * Verifies that exactly one log-level-changed audit entry was written for the logged-in user, and returns its
     * info JSON. The JSON is parsed because the key order is not fixed.
     */
    private JSONObject getAuditInfo() throws Exception {
        ArgumentCaptor<String> infoCaptor = ArgumentCaptor.forClass(String.class);
        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.logAuditMessage(Mockito.eq(APIConstants.AuditLogConstants.API), infoCaptor.capture(),
                Mockito.eq(APIConstants.AuditLogConstants.LOG_LEVEL_CHANGED), Mockito.eq(USERNAME));
        return (JSONObject) new JSONParser().parse(infoCaptor.getValue());
    }

    private void verifyNotAudited() {
        PowerMockito.verifyStatic(APIUtil.class, Mockito.never());
        APIUtil.logAuditMessage(Mockito.any(), Mockito.any(), Mockito.any(), Mockito.any());
    }
}
