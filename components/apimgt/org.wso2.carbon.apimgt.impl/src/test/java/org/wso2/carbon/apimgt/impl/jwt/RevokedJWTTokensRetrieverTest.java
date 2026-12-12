/*
 *  Copyright (c) 2026, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 *  WSO2 Inc. licenses this file to you under the Apache License,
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

package org.wso2.carbon.apimgt.impl.jwt;

import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.entity.StringEntity;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.impl.APIManagerConfiguration;
import org.wso2.carbon.apimgt.impl.APIManagerConfigurationService;
import org.wso2.carbon.apimgt.impl.dto.EventHubConfigurationDto;
import org.wso2.carbon.apimgt.impl.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;

@RunWith(PowerMockRunner.class)
@PrepareForTest({ServiceReferenceHolder.class, APIUtil.class})
public class RevokedJWTTokensRetrieverTest {

    @Test
    public void testRevokedJWTTokensLoadIsRetriedAfterFailure() throws Exception {

        PowerMockito.mockStatic(ServiceReferenceHolder.class);
        PowerMockito.mockStatic(APIUtil.class);
        ServiceReferenceHolder serviceReferenceHolder = Mockito.mock(ServiceReferenceHolder.class);
        APIManagerConfigurationService apiManagerConfigurationService =
                Mockito.mock(APIManagerConfigurationService.class);
        APIManagerConfiguration apiManagerConfiguration = Mockito.mock(APIManagerConfiguration.class);
        EventHubConfigurationDto eventHubConfigurationDto = new EventHubConfigurationDto();
        eventHubConfigurationDto.setServiceUrl("https://localhost:9443");
        eventHubConfigurationDto.setUsername("admin");
        eventHubConfigurationDto.setPassword("admin".toCharArray());
        eventHubConfigurationDto.setInitDelay(10);
        PowerMockito.when(ServiceReferenceHolder.getInstance()).thenReturn(serviceReferenceHolder);
        Mockito.when(serviceReferenceHolder.getAPIManagerConfigurationService())
                .thenReturn(apiManagerConfigurationService);
        Mockito.when(apiManagerConfigurationService.getAPIManagerConfiguration()).thenReturn(apiManagerConfiguration);
        Mockito.when(apiManagerConfiguration.getEventHubConfigurationDto()).thenReturn(eventHubConfigurationDto);

        String signature = "revokedSignatureAfterRetry";
        CloseableHttpResponse response = Mockito.mock(CloseableHttpResponse.class);
        Mockito.when(response.getEntity()).thenReturn(new StringEntity(
                "{\"revokedJWTList\":[{\"jwt_signature\":\"" + signature + "\",\"expiry_time\":"
                        + (System.currentTimeMillis() + 3600000) + "}]}"));
        PowerMockito.when(APIUtil.executeHTTPRequestWithRetries(Mockito.any(), Mockito.any()))
                .thenThrow(new APIManagementException("Control plane unreachable"))
                .thenReturn(response);

        new RevokedJWTTokensRetriever().run();
        Assert.assertFalse(RevokedJWTDataHolder.isJWTTokenSignatureExistsInRevokedMap(signature));

        long deadline = System.currentTimeMillis() + 5000;
        while (!RevokedJWTDataHolder.isJWTTokenSignatureExistsInRevokedMap(signature)
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(20);
        }
        Assert.assertTrue(RevokedJWTDataHolder.isJWTTokenSignatureExistsInRevokedMap(signature));
    }
}
