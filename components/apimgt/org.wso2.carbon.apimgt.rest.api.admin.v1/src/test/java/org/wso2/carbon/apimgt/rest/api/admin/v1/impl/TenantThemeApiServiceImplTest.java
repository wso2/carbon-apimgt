/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.carbon.apimgt.rest.api.admin.v1.impl;

import org.apache.cxf.jaxrs.ext.MessageContext;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.core.classloader.annotations.SuppressStaticInitializationFor;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.impl.APIAdminImpl;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiConstants;
import org.wso2.carbon.apimgt.rest.api.util.exception.NotFoundException;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

/**
 * Tests for exporting the theme of a tenant.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({TenantThemeApiServiceImpl.class, RestApiCommonUtil.class, APIUtil.class})
@SuppressStaticInitializationFor("org.wso2.carbon.apimgt.impl.utils.APIUtil")
@PowerMockIgnore({"javax.management.*", "javax.net.ssl.*", "javax.xml.*", "org.xml.*", "org.w3c.*"})
public class TenantThemeApiServiceImplTest {

    private static final String TENANT_DOMAIN = "wso2.com";
    private static final int TENANT_ID = 1;

    private APIAdminImpl apiAdmin;

    @Before
    public void setUp() throws Exception {

        PowerMockito.mockStatic(RestApiCommonUtil.class);
        PowerMockito.when(RestApiCommonUtil.getLoggedInUserTenantDomain()).thenReturn(TENANT_DOMAIN);
        PowerMockito.mockStatic(APIUtil.class);
        PowerMockito.when(APIUtil.getTenantIdFromTenantDomain(TENANT_DOMAIN)).thenReturn(TENANT_ID);
        apiAdmin = Mockito.mock(APIAdminImpl.class);
        PowerMockito.whenNew(APIAdminImpl.class).withNoArguments().thenReturn(apiAdmin);
    }

    @Test
    public void testThemeIsStreamedWithoutStaging() throws Exception {

        InputStream theme = new ByteArrayInputStream("theme".getBytes(StandardCharsets.UTF_8));
        Mockito.when(apiAdmin.isTenantThemeExist(TENANT_ID)).thenReturn(true);
        Mockito.when(apiAdmin.getTenantTheme(TENANT_ID)).thenReturn(theme);

        Response response = new TenantThemeApiServiceImpl().exportTenantTheme(Mockito.mock(MessageContext.class));

        Assert.assertEquals(Response.Status.OK.getStatusCode(), response.getStatus());
        Assert.assertSame(theme, response.getEntity());
        Assert.assertEquals(MediaType.APPLICATION_OCTET_STREAM_TYPE, response.getMediaType());
        Assert.assertEquals("attachment; filename=\"" + TENANT_DOMAIN + ".zip\"",
                response.getHeaderString(RestApiConstants.HEADER_CONTENT_DISPOSITION));
    }

    @Test(expected = NotFoundException.class)
    public void testMissingThemeIsReportedAsNotFound() throws Exception {

        Mockito.when(apiAdmin.isTenantThemeExist(TENANT_ID)).thenReturn(false);

        new TenantThemeApiServiceImpl().exportTenantTheme(Mockito.mock(MessageContext.class));
    }

    @Test(expected = NotFoundException.class)
    public void testThemeWithoutContentIsReportedAsNotFound() throws Exception {

        Mockito.when(apiAdmin.isTenantThemeExist(TENANT_ID)).thenReturn(true);
        Mockito.when(apiAdmin.getTenantTheme(TENANT_ID)).thenReturn(null);

        new TenantThemeApiServiceImpl().exportTenantTheme(Mockito.mock(MessageContext.class));
    }
}
