/*
 * Copyright (c) 2026, WSO2 LLC. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 LLC. licenses this file to you under the Apache License,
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

import org.apache.http.HttpEntity;
import org.apache.http.HttpStatus;
import org.apache.http.HttpVersion;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.entity.BasicHttpEntity;
import org.apache.http.message.BasicStatusLine;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.BDDMockito;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.gateway.utils.WebhooksUtils;
import org.wso2.carbon.apimgt.impl.dto.EventHubConfigurationDto;
import org.wso2.carbon.apimgt.impl.dto.WebhooksDTO;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

@RunWith(PowerMockRunner.class)
@PrepareForTest({APIUtil.class, WebhooksUtils.class})
public class SubscriptionDataStoreTest {

    @Test
    public void testFailedInitialLoadIsRetried() throws Exception {
        String content = "{\"list\":[{\"apiUUID\":\"api1\",\"appID\":\"app1\",\"topicName\":\"topic1\"," +
                "\"callbackURL\":\"http://localhost/callback\"}]}";
        EventHubConfigurationDto eventHubConfigurationDto = new EventHubConfigurationDto();
        eventHubConfigurationDto.setUsername("admin");
        eventHubConfigurationDto.setPassword("admin".toCharArray());
        eventHubConfigurationDto.setEnabled(true);
        eventHubConfigurationDto.setServiceUrl("http://localhost:18084");
        PowerMockito.mockStatic(WebhooksUtils.class);
        BDDMockito.given(WebhooksUtils.getEventHubConfiguration()).willReturn(eventHubConfigurationDto);

        // The first retrieval returns a server error, the second one fails while reading the response and the
        // third one succeeds
        BasicHttpEntity errorEntity = new BasicHttpEntity();
        errorEntity.setContent(new ByteArrayInputStream("{\"code\":500,\"message\":\"error\"}".getBytes()));
        CloseableHttpResponse errorResponse = Mockito.mock(CloseableHttpResponse.class);
        Mockito.when(errorResponse.getStatusLine()).thenReturn(
                new BasicStatusLine(HttpVersion.HTTP_1_1, HttpStatus.SC_INTERNAL_SERVER_ERROR, "error"));
        Mockito.when(errorResponse.getEntity()).thenReturn(errorEntity);
        HttpEntity failingEntity = Mockito.mock(HttpEntity.class);
        Mockito.when(failingEntity.getContent()).thenThrow(new IOException("connection reset"));
        CloseableHttpResponse failedResponse = Mockito.mock(CloseableHttpResponse.class);
        Mockito.when(failedResponse.getStatusLine()).thenReturn(
                new BasicStatusLine(HttpVersion.HTTP_1_1, HttpStatus.SC_OK, "OK"));
        Mockito.when(failedResponse.getEntity()).thenReturn(failingEntity);
        BasicHttpEntity httpEntity = new BasicHttpEntity();
        httpEntity.setContent(new ByteArrayInputStream(content.getBytes()));
        CloseableHttpResponse httpResponse = Mockito.mock(CloseableHttpResponse.class);
        Mockito.when(httpResponse.getStatusLine()).thenReturn(
                new BasicStatusLine(HttpVersion.HTTP_1_1, HttpStatus.SC_OK, "OK"));
        Mockito.when(httpResponse.getEntity()).thenReturn(httpEntity);
        HttpClient httpClient = Mockito.mock(HttpClient.class);
        Mockito.when(httpClient.execute(Mockito.any(HttpGet.class))).thenReturn(errorResponse)
                .thenReturn(failedResponse).thenReturn(httpResponse);
        PowerMockito.mockStatic(APIUtil.class);
        BDDMockito.given(APIUtil.getHttpClient(Mockito.anyInt(), Mockito.anyString())).willReturn(httpClient);

        SubscriptionDataStore subscriptionDataStore = new SubscriptionDataStore("carbon.super");
        subscriptionDataStore.updateThrottleStatus("app1_api1", true);
        Assert.assertTrue(subscriptionDataStore.getThrottleStatus("app1_api1"));

        List<WebhooksDTO> subscribers = null;
        long deadline = System.currentTimeMillis() + (2 * SubscriptionDataStore.retrievalRetries + 15) * 1000L;
        while (subscribers == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(500);
            subscribers = subscriptionDataStore.getSubscribers("api1_topic1");
        }
        subscriptionDataStore.shutdown();
        Assert.assertNotNull(subscribers);
        Assert.assertEquals(1, subscribers.size());
        Assert.assertEquals("http://localhost/callback", subscribers.get(0).getCallbackURL());
        Assert.assertTrue(subscriptionDataStore.getThrottleStatus("app1_api1"));
    }

    @Test
    public void testRefreshDropsThrottleStatusSetBeforeRefresh() throws Exception {
        String content = "{\"list\":[{\"apiUUID\":\"api1\",\"appID\":\"app1\",\"topicName\":\"topic1\"," +
                "\"callbackURL\":\"http://localhost/callback\"}]}";
        EventHubConfigurationDto eventHubConfigurationDto = new EventHubConfigurationDto();
        eventHubConfigurationDto.setUsername("admin");
        eventHubConfigurationDto.setPassword("admin".toCharArray());
        eventHubConfigurationDto.setEnabled(true);
        eventHubConfigurationDto.setServiceUrl("http://localhost:18084");
        PowerMockito.mockStatic(WebhooksUtils.class);
        BDDMockito.given(WebhooksUtils.getEventHubConfiguration()).willReturn(eventHubConfigurationDto);

        // The initial load returns one subscription and the refresh returns none, as it was removed elsewhere
        BasicHttpEntity httpEntity = new BasicHttpEntity();
        httpEntity.setContent(new ByteArrayInputStream(content.getBytes()));
        CloseableHttpResponse httpResponse = Mockito.mock(CloseableHttpResponse.class);
        Mockito.when(httpResponse.getStatusLine()).thenReturn(
                new BasicStatusLine(HttpVersion.HTTP_1_1, HttpStatus.SC_OK, "OK"));
        Mockito.when(httpResponse.getEntity()).thenReturn(httpEntity);
        BasicHttpEntity emptyEntity = new BasicHttpEntity();
        emptyEntity.setContent(new ByteArrayInputStream("{\"list\":[]}".getBytes()));
        CloseableHttpResponse emptyResponse = Mockito.mock(CloseableHttpResponse.class);
        Mockito.when(emptyResponse.getStatusLine()).thenReturn(
                new BasicStatusLine(HttpVersion.HTTP_1_1, HttpStatus.SC_OK, "OK"));
        Mockito.when(emptyResponse.getEntity()).thenReturn(emptyEntity);
        HttpClient httpClient = Mockito.mock(HttpClient.class);
        Mockito.when(httpClient.execute(Mockito.any(HttpGet.class))).thenReturn(httpResponse)
                .thenReturn(emptyResponse);
        PowerMockito.mockStatic(APIUtil.class);
        BDDMockito.given(APIUtil.getHttpClient(Mockito.anyInt(), Mockito.anyString())).willReturn(httpClient);

        SubscriptionDataStore subscriptionDataStore = new SubscriptionDataStore("carbon.super");
        long deadline = System.currentTimeMillis() + 15000L;
        while (subscriptionDataStore.getSubscribers("api1_topic1") == null
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(100);
        }
        Assert.assertNotNull(subscriptionDataStore.getSubscribers("api1_topic1"));
        subscriptionDataStore.updateThrottleStatus("app2_api1", true);
        Assert.assertTrue(subscriptionDataStore.getThrottleStatus("app2_api1"));

        subscriptionDataStore.refreshStore();
        deadline = System.currentTimeMillis() + 15000L;
        while ((subscriptionDataStore.getSubscribers("api1_topic1") != null
                || subscriptionDataStore.getThrottleStatus("app2_api1"))
                && System.currentTimeMillis() < deadline) {
            Thread.sleep(100);
        }
        subscriptionDataStore.shutdown();
        Assert.assertNull(subscriptionDataStore.getSubscribers("api1_topic1"));
        Assert.assertFalse(subscriptionDataStore.getThrottleStatus("app2_api1"));
    }
}
