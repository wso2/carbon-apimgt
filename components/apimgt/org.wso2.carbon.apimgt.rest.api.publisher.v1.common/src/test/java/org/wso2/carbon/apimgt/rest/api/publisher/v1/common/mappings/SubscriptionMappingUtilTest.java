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

package org.wso2.carbon.apimgt.rest.api.publisher.v1.common.mappings;

import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.api.APIProvider;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.Application;
import org.wso2.carbon.apimgt.api.model.SubscribedAPI;
import org.wso2.carbon.apimgt.api.model.Subscriber;
import org.wso2.carbon.apimgt.api.model.Tier;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.SubscriptionDTO;

@RunWith(PowerMockRunner.class)
@PrepareForTest({RestApiCommonUtil.class})
public class SubscriptionMappingUtilTest {

    private static final String APPLICATION_UUID = "application-uuid";
    private static final String CREATED_TIME = "1700000000000";

    @Test
    public void testFromSubscriptionToDTOSetsCreatedTime() throws Exception {

        // fromSubscriptionToDTO looks up the subscription's application through the logged-in user's provider
        Application application = new Application("DefaultApplication", new Subscriber("admin"));
        application.setUUID(APPLICATION_UUID);
        APIProvider apiProvider = Mockito.mock(APIProvider.class);
        Mockito.when(apiProvider.getLightweightApplicationByUUID(APPLICATION_UUID)).thenReturn(application);
        PowerMockito.mockStatic(RestApiCommonUtil.class);
        PowerMockito.when(RestApiCommonUtil.getLoggedInUserProvider()).thenReturn(apiProvider);

        SubscribedAPI subscription = new SubscribedAPI(new Subscriber("admin"),
                new APIIdentifier("admin", "PizzaShackAPI", "1.0.0"));
        subscription.setUUID("subscription-uuid");
        subscription.setApplication(new Application(APPLICATION_UUID));
        subscription.setSubStatus("UNBLOCKED");
        subscription.setTier(new Tier("Unlimited"));
        subscription.setCreatedTime(CREATED_TIME);

        SubscriptionDTO subscriptionDTO = SubscriptionMappingUtil.fromSubscriptionToDTO(subscription);

        Assert.assertEquals("Expected the subscription's created time to be copied to the DTO",
                CREATED_TIME, subscriptionDTO.getCreatedTime());
    }
}
