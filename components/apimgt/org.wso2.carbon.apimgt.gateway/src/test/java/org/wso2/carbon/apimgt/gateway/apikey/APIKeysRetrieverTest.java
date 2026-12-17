/*
 * Copyright (c) 2026, WSO2 LLC. (https://www.wso2.com/).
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

package org.wso2.carbon.apimgt.gateway.apikey;

import org.junit.Assert;
import org.junit.Test;
import org.wso2.carbon.apimgt.impl.dto.EventHubConfigurationDto;

/**
 * Tests for {@link APIKeysRetriever}.
 */
public class APIKeysRetrieverTest {

    /**
     * A retriever that records the tenant it loads keys for, and is never run by its timer during the test.
     */
    private static class RecordingAPIKeysRetriever extends APIKeysRetriever {

        private String loadedTenantDomain;

        @Override
        public void retrieveAPIKeysDataFromWebService(String tenantDomain) {
            loadedTenantDomain = tenantDomain;
        }

        @Override
        protected EventHubConfigurationDto getEventHubConfiguration() {
            EventHubConfigurationDto eventHubConfigurationDto = new EventHubConfigurationDto();
            eventHubConfigurationDto.setInitDelay(Integer.MAX_VALUE);
            return eventHubConfigurationDto;
        }
    }

    @Test
    public void testEachRetrieverLoadsKeysOfItsOwnTenant() {

        RecordingAPIKeysRetriever firstTenantRetriever = new RecordingAPIKeysRetriever();
        RecordingAPIKeysRetriever secondTenantRetriever = new RecordingAPIKeysRetriever();
        try {
            // Two tenants start within the init delay, so both loads are scheduled before either one runs.
            firstTenantRetriever.startWebServiceApiKeyRetriever("t1.com");
            secondTenantRetriever.startWebServiceApiKeyRetriever("t2.com");

            firstTenantRetriever.run();
            secondTenantRetriever.run();

            Assert.assertEquals("t1.com", firstTenantRetriever.loadedTenantDomain);
            Assert.assertEquals("t2.com", secondTenantRetriever.loadedTenantDomain);
        } finally {
            firstTenantRetriever.cancel();
            secondTenantRetriever.cancel();
        }
    }
}
