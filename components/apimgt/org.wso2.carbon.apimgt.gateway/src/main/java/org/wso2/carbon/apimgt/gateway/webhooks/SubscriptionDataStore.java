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

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.http.HttpResponse;
import org.apache.http.HttpStatus;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.util.EntityUtils;
import org.wso2.carbon.apimgt.gateway.utils.WebhooksUtils;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.dto.WebhooksDTO;
import org.wso2.carbon.apimgt.impl.dto.WebhooksListDTO;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.base.MultitenantConstants;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/*
This class holds the subscribers map of the tenant
 */
public class SubscriptionDataStore {

    private String tenantDomain = MultitenantConstants.SUPER_TENANT_DOMAIN_NAME;
    public static final int retrievalRetries = 15;
    private static final Log log = LogFactory.getLog(SubscriptionDataStore.class);
    private volatile Map<String, Map<String, WebhooksDTO>> subscribersMap;
    private volatile Map<String, Boolean> throttlingStatusMap;
    private List<Consumer<Map<String, Map<String, WebhooksDTO>>>> pendingUpdates;
    private Map<String, Boolean> pendingThrottleUpdates;
    private ScheduledFuture<?> retryTask;
    private volatile boolean stopped;
    ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor();

    public SubscriptionDataStore(String tenantDomain) {

        this.tenantDomain = tenantDomain;
        initializeStore();
    }

    public SubscriptionDataStore() {
        initializeStore();
    }

    /**
     * This method is used to initilize a task to retrieve subscriptions.
     */
    private void initializeStore() {
        this.subscribersMap = new ConcurrentHashMap<>();
        this.throttlingStatusMap = new ConcurrentHashMap<>();
        this.pendingThrottleUpdates = new HashMap<>();
        // reloadStore reschedules itself until the subscriptions are retrieved successfully
        executor.submit(this::reloadStore);
    }

    /**
     * This method is used to reload the subscriptions from the event hub and replace the in memory maps.
     */
    public void refreshStore() {
        if (stopped) {
            return;
        }
        try {
            executor.submit(this::reloadStore);
        } catch (RejectedExecutionException e) {
            log.debug("Webhooks subscription store of tenant: " + tenantDomain + " is already stopped.");
        }
    }

    /**
     * This method is used to stop the store when the tenant is unloaded, so no further reloads are attempted.
     */
    public void shutdown() {
        stopped = true;
        executor.shutdownNow();
    }

    private void reloadStore() {
        if (stopped) {
            return;
        }
        if (retryTask != null) {
            retryTask.cancel(false);
            retryTask = null;
        }
        // Updates received while the snapshot is fetched are recorded and replayed onto the new map.
        // Throttle statuses are not part of the snapshot, so the ones received since the last successful
        // refresh are kept across failed attempts and the older ones are dropped for the event hub to decide again.
        synchronized (this) {
            pendingUpdates = new ArrayList<>();
            if (pendingThrottleUpdates == null) {
                pendingThrottleUpdates = new HashMap<>();
            }
        }
        List<WebhooksDTO> subscriptions = null;
        String responseString = invokeService();
        if (responseString != null && !responseString.isEmpty()) {
            try {
                WebhooksListDTO webhooksListDTO = new Gson().fromJson(responseString, WebhooksListDTO.class);
                if (webhooksListDTO != null) {
                    subscriptions = webhooksListDTO.getList() != null ? webhooksListDTO.getList() :
                            new ArrayList<>();
                }
            } catch (JsonParseException e) {
                log.error("Error while parsing webhooks subscription data for tenant: " + tenantDomain, e);
            }
        }
        if (subscriptions == null) {
            synchronized (this) {
                pendingUpdates = null;
            }
            if (stopped) {
                return;
            }
            log.warn("Webhooks subscriptions were not refreshed for tenant: " + tenantDomain + ". Retrying after "
                    + retrievalRetries + " seconds...");
            retryTask = executor.schedule(this::reloadStore, retrievalRetries, TimeUnit.SECONDS);
            return;
        }
        synchronized (this) {
            Map<String, Map<String, WebhooksDTO>> newSubscribersMap = new ConcurrentHashMap<>();
            Map<String, Boolean> newThrottlingStatusMap = new ConcurrentHashMap<>();
            for (WebhooksDTO subscriber : subscriptions) {
                String subscriptionKey = subscriber.getApiUUID() + "_" + subscriber.getTopicName();
                String throttleKey = subscriber.getAppID() + "_" + subscriber.getApiUUID();
                newSubscribersMap.computeIfAbsent(subscriptionKey, k -> new ConcurrentHashMap<>())
                        .put(subscriber.getCallbackURL(), subscriber);
                newThrottlingStatusMap.put(throttleKey, false);
            }
            // Replay before publishing so readers never see the snapshot without these updates.
            pendingUpdates.forEach(update -> update.accept(newSubscribersMap));
            pendingUpdates = null;
            newThrottlingStatusMap.putAll(pendingThrottleUpdates);
            pendingThrottleUpdates = null;
            this.subscribersMap = newSubscribersMap;
            this.throttlingStatusMap = newThrottlingStatusMap;
        }
    }

    /**
     * This method is used to add subscriber to the in memeory map.
     *
     * @param key               the subscription key (api key + topic name).
     * @param subscriber        the subscriber.
     */
    public synchronized void addSubscriber(String key, WebhooksDTO subscriber) {
        Consumer<Map<String, Map<String, WebhooksDTO>>> update = map -> map.computeIfAbsent(key,
                k -> new ConcurrentHashMap<>()).put(subscriber.getCallbackURL(), subscriber);
        update.accept(subscribersMap);
        if (pendingUpdates != null) {
            pendingUpdates.add(update);
        }
    }

    /**
     * This method is used to update the throttling status in the in memeory map.
     *
     * @param key           the throttling key (appID + apiUUID).
     * @param status        the subscriber.
     */
    public synchronized void updateThrottleStatus(String key, boolean status) {
        throttlingStatusMap.put(key, status);
        if (pendingThrottleUpdates != null) {
            pendingThrottleUpdates.put(key, status);
        }
    }

    /**
     * This method is used to get the throttling status from the in memeory map.
     *
     * @param key           the throttling key (appID + apiUUID).
     * @return  status
     */
    public boolean getThrottleStatus(String key) {
        Boolean status = throttlingStatusMap.get(key);
        return status != null && status;
    }

    /**
     * remove subscriber from the in memmory map.
     *
     * @param key               the subscription key (api key + topic name).
     * @param subscriber        the subscriber.
     */
    public synchronized void removeSubscriber(String key, WebhooksDTO subscriber) {
        Consumer<Map<String, Map<String, WebhooksDTO>>> update = map -> {
            Map<String, WebhooksDTO> existingSubscribers = map.get(key);
            if (existingSubscribers != null) {
                existingSubscribers.values().removeIf(existingSubscriber -> existingSubscriber.getCallbackURL()
                        .equals(subscriber.getCallbackURL()));
            }
        };
        update.accept(subscribersMap);
        if (pendingUpdates != null) {
            pendingUpdates.add(update);
        }
    }

    /**
     * This method is used to call the eventhub rest API to retrieve subscribers.
     *
     * @return the response body.
     */
    private String invokeService() {
        try {
            // The resource resides in the throttle web app. Hence reading throttle configs
            String url = WebhooksUtils.getEventHubConfiguration().getServiceUrl().concat(APIConstants.
                    INTERNAL_WEB_APP_EP).concat(APIConstants.Webhooks.GET_SUBSCRIPTIONS_URL);
            HttpGet method = new HttpGet(url);
            byte[] credentials = Base64.encodeBase64((WebhooksUtils.getEventHubConfiguration().getUsername() + ":" +
                    WebhooksUtils.getEventHubConfiguration().getPassword()).getBytes(StandardCharsets.UTF_8));
            method.setHeader("Authorization", "Basic " + new String(credentials, StandardCharsets.UTF_8));
            method.setHeader(APIConstants.HEADER_TENANT, tenantDomain);
            URL eventHubURL = new URL(url);
            int eventHubPort = eventHubURL.getPort();
            String eventHubProtocol = eventHubURL.getProtocol();
            HttpClient httpClient = APIUtil.getHttpClient(eventHubPort, eventHubProtocol);
            HttpResponse httpResponse = null;
            int retryCount = 0;
            boolean retry;
            do {
                try {
                    httpResponse = httpClient.execute(method);
                    retry = false;
                } catch (IOException ex) {
                    retryCount++;
                    if (retryCount < retrievalRetries) {
                        retry = true;
                        log.warn("Failed retrieving webhooks subscription data from remote endpoint: " +
                                ex.getMessage() + ". Retrying after " + retrievalRetries + " seconds...");
                        Thread.sleep(retrievalRetries * 1000);
                    } else {
                        throw ex;
                    }
                }
            } while (retry);
            int statusCode = httpResponse.getStatusLine().getStatusCode();
            if (statusCode != HttpStatus.SC_OK) {
                log.error("Failed retrieving webhooks subscription data for tenant: " + tenantDomain
                        + ". Status code: " + statusCode);
                EntityUtils.consumeQuietly(httpResponse.getEntity());
                return null;
            }
            return EntityUtils.toString(httpResponse.getEntity(), "UTF-8");
        } catch (IOException | InterruptedException e) {
            log.error("Exception when retrieving webhooks subscription data from remote endpoint ", e);
            return null;
        }
    }

    /**
     * This method is used to get subscribers lists of a given API key.
     *
     * @param api the api key
     * @return the subscription list.
     */
    public List<WebhooksDTO> getSubscribers(String api) {
        Map<String, WebhooksDTO> existingSubscribers = subscribersMap.get(api);
        if (existingSubscribers != null) {
            long now = Instant.now().toEpochMilli();
            existingSubscribers.values().removeIf(existingSubscriber -> existingSubscriber.getExpiryTime() != 0 &&
                    existingSubscriber.getExpiryTime() < now);
            return new ArrayList<WebhooksDTO>(existingSubscribers.values());
        }
        return null;
    }
}
