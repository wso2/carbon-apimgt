/*
 *  Copyright (c) 2019, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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

import com.google.gson.Gson;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.http.client.HttpClient;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpGet;
import org.apache.http.util.EntityUtils;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.dto.EventHubConfigurationDto;
import org.wso2.carbon.apimgt.impl.dto.RevokedEventsDTO;
import org.wso2.carbon.apimgt.impl.dto.RevokedJWTConsumerKeyDTO;
import org.wso2.carbon.apimgt.impl.dto.RevokedJWTSubjectEntityDTO;
import org.wso2.carbon.apimgt.impl.dto.RevokedJWTTokenDTO;
import org.wso2.carbon.apimgt.impl.gatewayartifactsynchronizer.exception.DataLoadingException;
import org.wso2.carbon.apimgt.impl.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Timer;
import java.util.TimerTask;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.wso2.carbon.apimgt.impl.APIConstants.DigestAuthConstants.CHARSET;

/**
 * Class which is responsible to fetch the revoked JWT signatures via webservice database during startup
 */
public class RevokedJWTTokensRetriever extends TimerTask {

    private static final Log log = LogFactory.getLog(RevokedJWTTokensRetriever.class);
    private static final long MAX_RETRY_DELAY = 300000;
    private static final long DEFAULT_RETRY_DELAY = 1000;
    private static final ScheduledExecutorService retryExecutor =
            Executors.newSingleThreadScheduledExecutor(runnable -> {
                Thread thread = new Thread(runnable, "RevokedJWTTokensRetriever");
                thread.setDaemon(true);
                return thread;
            });
    private static final AtomicBoolean retryScheduled = new AtomicBoolean(false);

    private final long retryDelay;

    public RevokedJWTTokensRetriever() {

        this(0);
    }

    private RevokedJWTTokensRetriever(long retryDelay) {

        this.retryDelay = retryDelay;
    }

    @Override
    public void run() {

        log.debug("Starting web service based revoked JWT tokens retrieving process.");
        if (retryDelay > 0) {
            retryScheduled.set(false);
        }
        loadRevokedJWTTokensFromWebService();
    }

    /**
     * This method will retrieve revoked JWT tokens by calling a web service.
     *
     * @return List of RevokedJWTTokensDTOs.
     */
    private RevokedEventsDTO retrieveRevokedJWTTokensData() {

        try {
            // The resource resides in the throttle web app. Hence reading throttle configs
            String url = getEventHubConfiguration().getServiceUrl().concat(APIConstants.INTERNAL_WEB_APP_EP).concat(
                    "/revokedjwt");
            HttpGet method = new HttpGet(url);
            byte[] credentials = Base64.encodeBase64((getEventHubConfiguration().getUsername() + ":" +
                    getEventHubConfiguration().getPassword()).getBytes(StandardCharsets.UTF_8));
            method.setHeader("Authorization", "Basic " + new String(credentials, StandardCharsets.UTF_8));
            URL keyMgtURL = new URL(url);
            int keyMgtPort = keyMgtURL.getPort();
            String keyMgtProtocol = keyMgtURL.getProtocol();
            HttpClient httpClient = APIUtil.getHttpClient(keyMgtPort, keyMgtProtocol);
            String responseString;
            try (CloseableHttpResponse httpResponse = APIUtil.executeHTTPRequestWithRetries(method, httpClient)) {
                responseString = EntityUtils.toString(httpResponse.getEntity(), CHARSET);
            } catch (APIManagementException e) {
                throw new DataLoadingException("Error while retrieving revoked JWT tokens", e);
            }

            if (responseString != null && !responseString.isEmpty()) {
                return new Gson().fromJson(responseString, RevokedEventsDTO.class);
            }
        } catch (IOException | DataLoadingException | RuntimeException e) {
            log.error("Exception when retrieving revoked JWT tokens from remote endpoint ", e);
        }
        return null;
    }

    private void loadRevokedJWTTokensFromWebService() {

        RevokedEventsDTO revokeConditionsDTO = retrieveRevokedJWTTokensData();
        if (revokeConditionsDTO == null) {
            log.error("Error while retrieving revoke conditions from web service");
            scheduleRetry();
            return;
        }
        if (log.isDebugEnabled()) {
            log.debug("Retrieved revoke conditions from web service");
        }
        loadRevokedJWTTokens(revokeConditionsDTO);
        loadRevokedConsumerKeys(revokeConditionsDTO);
        loadRevokedUsers(revokeConditionsDTO);
    }

    /**
     * Schedules another load with exponential backoff, since revocations missed here are not delivered again.
     * Only one retry is kept pending at a time.
     */
    private void scheduleRetry() {

        if (!retryScheduled.compareAndSet(false, true)) {
            return;
        }
        try {
            long nextDelay = retryDelay > 0 ? Math.min(retryDelay * 2, MAX_RETRY_DELAY)
                    : Math.min(Math.max(getInitialRetryDelay(), 1), MAX_RETRY_DELAY);
            log.info("Retrying revoked JWT tokens retrieval in " + nextDelay + " ms");
            retryExecutor.schedule(new RevokedJWTTokensRetriever(nextDelay), nextDelay, TimeUnit.MILLISECONDS);
        } catch (RuntimeException e) {
            retryScheduled.set(false);
            log.error("Error while scheduling revoked JWT tokens retrieval retry", e);
        }
    }

    /**
     * Reads the configured initial delay, falling back to a default so a missing configuration does not stop
     * the retries.
     */
    private long getInitialRetryDelay() {

        try {
            return getEventHubConfiguration().getInitDelay();
        } catch (RuntimeException e) {
            log.warn("Could not read the event hub init delay, using " + DEFAULT_RETRY_DELAY + " ms", e);
            return DEFAULT_RETRY_DELAY;
        }
    }

    private void loadRevokedJWTTokens(RevokedEventsDTO revokedEventsDTO) {

        if (revokedEventsDTO.getRevokedJWTList() != null && !revokedEventsDTO.getRevokedJWTList().isEmpty()) {
            for (RevokedJWTTokenDTO revokedJWTToken : revokedEventsDTO.getRevokedJWTList()) {
                RevokedJWTDataHolder.getInstance().addRevokedJWTToMap(revokedJWTToken.getSignature(),
                        revokedJWTToken.getExpiryTime());
                if (log.isDebugEnabled()) {
                    log.debug("JWT signature : " + revokedJWTToken.getSignature() + " added to the revoke map.");
                }
            }
        } else {
            log.debug("No revoked JWT tokens are retrieved via web service");
        }
    }

    private void loadRevokedConsumerKeys(RevokedEventsDTO revokedEventsDTO) {

        if (revokedEventsDTO.getRevokedConsumerKeyList() != null && !revokedEventsDTO.getRevokedConsumerKeyList()
                .isEmpty()) {
            for (RevokedJWTConsumerKeyDTO revokedConKeyDTO : revokedEventsDTO.getRevokedConsumerKeyList()) {
                RevokedJWTDataHolder.getInstance().addRevokedConsumerKeyToMap(
                        revokedConKeyDTO.getConsumerKey(), revokedConKeyDTO.getRevocationTime());
                if (log.isDebugEnabled()) {
                    log.debug("Client ID : " + revokedConKeyDTO.getConsumerKey() + " added to the revoke map.");
                }
            }
        } else {
            log.debug("No revoked consumer keys are retrieved via web service");
        }
    }

    private void loadRevokedUsers(RevokedEventsDTO revokedEventsDTO) {

        if (revokedEventsDTO.getRevokedSubjectEntityList() != null
                && !revokedEventsDTO.getRevokedSubjectEntityList().isEmpty()) {
            for (RevokedJWTSubjectEntityDTO revokedSubjectEntity : revokedEventsDTO.getRevokedSubjectEntityList()) {
                if ("USER_ID".equals(revokedSubjectEntity.getEntityType())) {
                    RevokedJWTDataHolder.getInstance().addRevokedSubjectEntityUserToMap(
                            revokedSubjectEntity.getEntityId(), revokedSubjectEntity.getRevocationTime());
                    if (log.isDebugEnabled()) {
                        log.debug("Subject Entity ID : " + revokedSubjectEntity.getEntityId()
                                + " added to the revoke map.");
                    }
                } else if ("CLIENT_ID".equals(revokedSubjectEntity.getEntityType())) {
                    RevokedJWTDataHolder.getInstance().addRevokedSubjectEntityConsumerAppToMap(
                            revokedSubjectEntity.getEntityId(), revokedSubjectEntity.getRevocationTime());
                    if (log.isDebugEnabled()) {
                        log.debug("Client ID : " + revokedSubjectEntity.getEntityId() + " added to the revoke map.");
                    }
                }
            }
        } else {
            log.debug("No revoked users are retrieved via web service");
        }
    }

    /**
     *  Initiates the timer task to fetch data from the web service.
     *  Timer task will not run after the retry count is completed.
     */
    public void startRevokedJWTTokensRetriever() {
        //using same initDelay as in key-templates,blocking conditions retriever
        new Timer().schedule(this, getEventHubConfiguration().getInitDelay());
    }

    protected EventHubConfigurationDto getEventHubConfiguration() {

        return ServiceReferenceHolder.getInstance().getAPIManagerConfigurationService()
                .getAPIManagerConfiguration().getEventHubConfigurationDto();
    }

}
