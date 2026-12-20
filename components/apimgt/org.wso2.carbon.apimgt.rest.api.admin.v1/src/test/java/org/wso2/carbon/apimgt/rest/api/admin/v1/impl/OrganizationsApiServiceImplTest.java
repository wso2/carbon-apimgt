/*
 *  Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com).
 *
 *  WSO2 LLC. licenses this file to you under the Apache License,
 *  Version 2.0 (the "License"); you may not use this file except
 *  in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.carbon.apimgt.rest.api.admin.v1.impl;

import org.apache.cxf.jaxrs.ext.MessageContext;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.api.dto.OrganizationDetailsDTO;
import org.wso2.carbon.apimgt.api.model.OrganizationInfo;
import org.wso2.carbon.apimgt.impl.APIAdminImpl;
import org.wso2.carbon.apimgt.rest.api.admin.v1.dto.OrganizationDTO;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.util.utils.RestApiUtil;

import javax.ws.rs.core.Response;

/**
 * Unit tests for {@link OrganizationsApiServiceImpl}'s organization creation.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({RestApiUtil.class, RestApiCommonUtil.class, OrganizationsApiServiceImpl.class,
        APIAdminImpl.class})
public class OrganizationsApiServiceImplTest {

    /**
     * The Location header of a created organization must point at the organization that was created, not at the
     * caller's own organization. A client that follows the header otherwise lands on a different resource than the
     * one it just created.
     */
    @Test
    public void testCreatedLocationPointsAtCreatedOrganization() throws Exception {

        MessageContext messageContext = Mockito.mock(MessageContext.class);

        OrganizationInfo callerOrganization = new OrganizationInfo();
        callerOrganization.setId("caller-org-id");
        callerOrganization.setOrganizationId("caller-org-id");

        PowerMockito.mockStatic(RestApiUtil.class);
        PowerMockito.when(RestApiUtil.getOrganizationInfo(messageContext)).thenReturn(callerOrganization);
        PowerMockito.when(RestApiUtil.getValidatedOrganization(messageContext)).thenReturn("carbon.super");

        PowerMockito.mockStatic(RestApiCommonUtil.class);
        PowerMockito.when(RestApiCommonUtil.getLoggedInUsername()).thenReturn("admin");

        APIAdminImpl apiAdmin = PowerMockito.mock(APIAdminImpl.class);
        PowerMockito.whenNew(APIAdminImpl.class).withNoArguments().thenReturn(apiAdmin);

        OrganizationDetailsDTO createdOrganization = new OrganizationDetailsDTO();
        createdOrganization.setOrganizationId("created-org-id");
        createdOrganization.setName("created-org");
        PowerMockito.when(apiAdmin.addOrganization(Mockito.any(OrganizationDetailsDTO.class), Mockito.anyString(),
                Mockito.anyString())).thenReturn(createdOrganization);

        Response response = new OrganizationsApiServiceImpl().organizationsPost(new OrganizationDTO(), messageContext);

        Assert.assertNotNull("Creating an organization must return a Location header", response.getLocation());
        Assert.assertEquals("The Location header must point at the created organization",
                "/organizations/created-org-id", response.getLocation().getPath());
    }
}
