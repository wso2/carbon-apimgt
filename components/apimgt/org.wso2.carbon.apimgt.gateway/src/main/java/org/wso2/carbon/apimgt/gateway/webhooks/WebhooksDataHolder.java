/*
 * Copyright (c) 2021 WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package org.wso2.carbon.apimgt.gateway.webhooks;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * This class will hold webhooks per given node. All webhooks objects should refer values from this.
 */

public class WebhooksDataHolder {

    protected Map<String, SubscriptionDataStore> subscriptionStore =
            new ConcurrentHashMap<>();
    private static WebhooksDataHolder instance = new WebhooksDataHolder();

    public static WebhooksDataHolder getInstance() {

        return instance;
    }

    public void registerTenantSubscriptionStore(String tenantDomain) {

        SubscriptionDataStore tenantStore = subscriptionStore.get(tenantDomain);
        if (tenantStore == null) {
            tenantStore = new SubscriptionDataStore(tenantDomain);
        }
        subscriptionStore.put(tenantDomain, tenantStore);
    }

    public void unregisterTenantSubscriptionStore(String tenantDomain) {

        SubscriptionDataStore tenantStore = subscriptionStore.remove(tenantDomain);
        if (tenantStore != null) {
            tenantStore.shutdown();
        }
    }

    public void refreshTenantSubscriptionStores() {

        subscriptionStore.values().forEach(SubscriptionDataStore::refreshStore);
    }

    public SubscriptionDataStore getTenantSubscriptionStore(String tenantDomain) {

        return subscriptionStore.get(tenantDomain);
    }

}
