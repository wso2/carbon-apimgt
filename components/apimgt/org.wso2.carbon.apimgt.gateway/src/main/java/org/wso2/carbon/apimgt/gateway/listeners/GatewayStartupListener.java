/*
 * Copyright (c) 2020, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
 * Version 2.0 (the "License"); you may not use this file except
 * in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

package org.wso2.carbon.apimgt.gateway.listeners;

import org.apache.axis2.context.ConfigurationContext;
import org.apache.commons.io.FileUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.synapse.config.xml.MultiXMLConfigurationBuilder;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.common.jms.JMSTransportHandler;
import org.wso2.carbon.apimgt.gateway.APILoggerManager;
import org.wso2.carbon.apimgt.gateway.EndpointCertificateDeployer;
import org.wso2.carbon.apimgt.gateway.GatewayPolicyDeployer;
import org.wso2.carbon.apimgt.gateway.GoogleAnalyticsConfigDeployer;
import org.wso2.carbon.apimgt.gateway.InMemoryAPIDeployer;
import org.wso2.carbon.apimgt.gateway.LLMProviderManager;
import org.wso2.carbon.apimgt.gateway.TenancyLoader;
import org.wso2.carbon.apimgt.gateway.apikey.APIKeysRetriever;
import org.wso2.carbon.apimgt.gateway.apikey.OpaqueApiKeyPublisher;
import org.wso2.carbon.apimgt.gateway.notifiers.DeploymentStatusNotifier;
import org.wso2.carbon.apimgt.gateway.notifiers.GatewayNotifier;
import org.wso2.carbon.apimgt.gateway.internal.DataHolder;
import org.wso2.carbon.apimgt.gateway.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.gateway.throttling.util.BlockingConditionRetriever;
import org.wso2.carbon.apimgt.gateway.throttling.util.KeyTemplateRetriever;
import org.wso2.carbon.apimgt.gateway.utils.GatewayUtils;
import org.wso2.carbon.apimgt.gateway.utils.InternalServiceCall;
import org.wso2.carbon.apimgt.gateway.utils.TenantUtils;
import org.wso2.carbon.apimgt.gateway.webhooks.WebhooksDataHolder;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.certificatemgt.exceptions.CertificateManagementException;
import org.wso2.carbon.apimgt.impl.certificatemgt.reloader.CertificateReLoaderUtil;
import org.wso2.carbon.apimgt.impl.dto.EventHubConfigurationDto;
import org.wso2.carbon.apimgt.impl.dto.GatewayArtifactSynchronizerProperties;
import org.wso2.carbon.apimgt.impl.dto.ThrottleProperties;
import org.wso2.carbon.apimgt.impl.gatewayartifactsynchronizer.exception.ArtifactSynchronizerException;
import org.wso2.carbon.apimgt.impl.jms.listener.JMSListenerShutDownService;
import org.wso2.carbon.apimgt.impl.utils.CertificateMgtUtils;
import org.wso2.carbon.apimgt.keymgt.SubscriptionDataHolder;
import org.wso2.carbon.apimgt.keymgt.model.SubscriptionDataLoader;
import org.wso2.carbon.apimgt.keymgt.model.entity.API;
import org.wso2.carbon.apimgt.keymgt.model.exception.DataLoadingException;
import org.wso2.carbon.apimgt.keymgt.model.impl.SubscriptionDataLoaderImpl;
import org.wso2.carbon.base.CarbonBaseUtils;
import org.wso2.carbon.context.PrivilegedCarbonContext;
import org.wso2.carbon.core.ServerShutdownHandler;
import org.wso2.carbon.core.ServerStartupObserver;
import org.wso2.carbon.utils.AbstractAxis2ConfigurationContextObserver;
import org.wso2.carbon.utils.CarbonUtils;
import org.wso2.carbon.utils.multitenancy.MultitenantConstants;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

/**
 * Class for loading synapse artifacts to memory on initial server startup
 */

public class GatewayStartupListener extends AbstractAxis2ConfigurationContextObserver
        implements ServerStartupObserver, ServerShutdownHandler, JMSListenerShutDownService {

    private static final Log log = LogFactory.getLog(GatewayStartupListener.class);
    private final boolean debugEnabled = log.isDebugEnabled();
    private JMSTransportHandler jmsTransportHandlerForTrafficManager;
    private JMSTransportHandler jmsTransportHandlerForEventHub;
    private ThrottleProperties throttleProperties;
    private ExecutorService service = Executors.newFixedThreadPool(3, new InternalServiceCall());
    private GatewayArtifactSynchronizerProperties gatewayArtifactSynchronizerProperties;
    private boolean isAPIsDeployedInSyncMode = false;
    private boolean isGatewayPoliciesDeployedInSyncMode = false;
    private int syncModeDeploymentCount = 0;
    private int syncModeGatewayPolicyDeploymentCount = 0;
    private int retryCount = 10;
    private String securedWebSocketInboundEp = "SecureWebSocketInboundEndpoint";
    private String webHookServerHTTPS = "SecureWebhookServer";
    private String synapseConfigRootPath = CarbonBaseUtils.getCarbonHome() + File.separator + "repository"
            + File.separator + "resources" + File.separator + "apim-synapse-config" + File.separator;
    private String tenantsRootPath = CarbonBaseUtils.getCarbonHome() + File.separator + "repository" + File.separator
            + "tenants" + File.separator;
    private String synapseDeploymentPath = "synapse-configs" + File.separator + "default";
    private GatewayNotifier gatewayNotifier;
    private DeploymentStatusNotifier deploymentStatusNotifier;
    private OpaqueApiKeyPublisher opaqueApiKeyPublisher;

    public GatewayStartupListener() {

        gatewayArtifactSynchronizerProperties =
                ServiceReferenceHolder.getInstance().getAPIManagerConfiguration()
                        .getGatewayArtifactSynchronizerProperties();
        gatewayNotifier = GatewayNotifier.getInstance();
        deploymentStatusNotifier = DeploymentStatusNotifier.getInstance();
        throttleProperties = ServiceReferenceHolder.getInstance().getAPIManagerConfiguration().getThrottleProperties();
        ThrottleProperties.JMSConnectionProperties jmsConnectionProperties =
                throttleProperties.getJmsConnectionProperties();
        this.jmsTransportHandlerForTrafficManager =
                new JMSTransportHandler(jmsConnectionProperties.getJmsConnectionProperties(), null);
        EventHubConfigurationDto.EventHubReceiverConfiguration eventHubReceiverConfiguration =
                ServiceReferenceHolder.getInstance().getAPIManagerConfiguration().getEventHubConfigurationDto()
                        .getEventHubReceiverConfiguration();
        ThrottleProperties.JMSConnectionProperties.JMSTaskManagerProperties jmsTaskManagerProperties =
                ServiceReferenceHolder.getInstance().getAPIManagerConfiguration().getThrottleProperties()
                        .getJmsConnectionProperties().getJmsTaskManagerProperties();
        if (eventHubReceiverConfiguration != null) {
            this.jmsTransportHandlerForEventHub = new JMSTransportHandler(
                    eventHubReceiverConfiguration.getJmsConnectionParameters(), jmsTaskManagerProperties);
        }
        opaqueApiKeyPublisher = OpaqueApiKeyPublisher.getInstance();
    }

    @Override
    public void completingServerStartup() {
        String migrationEnabled = System.getProperty(APIConstants.MIGRATE);
        if (migrationEnabled == null) {
            try {
                CertificateMgtUtils.backupOriginalTrustStore();
                CertificateMgtUtils.startListenerCertificateReLoader();
            } catch (CertificateManagementException e) {
                log.error("Error while Backup Truststore", e);
            }
            log.debug("Registering ServerStartupListener for SubscriptionStore for the tenant domain : " +
                    MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            SubscriptionDataHolder.getInstance()
                    .registerTenantSubscriptionStore(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            log.debug("Registered ServerStartupListener for SubscriptionStore for the tenant domain : " +
                    MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            SubscriptionDataHolder.getInstance()
                    .initializeSubscriptionStore(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            cleanDeployment(CarbonUtils.getCarbonRepository());
        } else {
            log.info("Running on migration enabled mode: Stopped at gateway startup listener completing");
        }
    }

    private boolean deployArtifactsAtStartup(String tenantDomain) throws ArtifactSynchronizerException {

        GatewayArtifactSynchronizerProperties gatewayArtifactSynchronizerProperties =
                ServiceReferenceHolder.getInstance()
                        .getAPIManagerConfiguration().getGatewayArtifactSynchronizerProperties();
        boolean flag = false;
        if (gatewayArtifactSynchronizerProperties.isRetrieveFromStorageEnabled()) {
            InMemoryAPIDeployer inMemoryAPIDeployer = new InMemoryAPIDeployer();
            flag = inMemoryAPIDeployer.deployAllAPIsAtGatewayStartup(
                    gatewayArtifactSynchronizerProperties.getGatewayLabels(), tenantDomain);
        }
        return flag;
    }

    /**
     * Deploy gateway policy artifacts at server startup.
     *
     * @param tenantDomain tenant domain
     * @return true if deployment is successful
     * @throws ArtifactSynchronizerException if an error occurs while deploying gateway policy artifacts
     */
    private boolean deployGatewayPolicyArtifactsAtStartup(String tenantDomain) throws ArtifactSynchronizerException {

        GatewayArtifactSynchronizerProperties gatewayArtifactSynchronizerProperties =
                ServiceReferenceHolder.getInstance()
                        .getAPIManagerConfiguration().getGatewayArtifactSynchronizerProperties();
        boolean globalPolicyDeploymentFlag = false;
        if (gatewayArtifactSynchronizerProperties.isRetrieveFromStorageEnabled()) {
            GatewayPolicyDeployer gatewayPolicyDeployer = new GatewayPolicyDeployer();
            globalPolicyDeploymentFlag = gatewayPolicyDeployer.deployGlobalPoliciesAtGatewayStartup(
                    gatewayArtifactSynchronizerProperties.getGatewayLabels(), tenantDomain);
        }
        return globalPolicyDeploymentFlag;
    }

    private void cleanDeployment(String artifactRepositoryPath) {

        InMemoryAPIDeployer inMemoryAPIDeployer = new InMemoryAPIDeployer();
        inMemoryAPIDeployer.cleanDeployment(artifactRepositoryPath);
    }

    @Override
    public void completedServerStartup() {
        String migrationEnabled = System.getProperty(APIConstants.MIGRATE);
        if (migrationEnabled == null) {
            Thread certSyncThread = new Thread(() -> {
                // Tenant Loading
                if (GatewayUtils.isTenantLoadingEnable()) {
                    try {
                        new TenancyLoader().retrieveAndLoadAllTenants();
                        DataHolder.getInstance().setTenantsProvisioned(true);
                    } catch (APIManagementException e) {
                        log.error("Failed to load tenants during gateway startup.", e);
                    }
                } else {
                    DataHolder.getInstance().setTenantsProvisioned(true);
                }

                try {
                    new EndpointCertificateDeployer(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME)
                            .deployCertificatesAtStartup();
                    new GoogleAnalyticsConfigDeployer(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME).deploy();
                } catch (APIManagementException e) {
                    log.error(e);
                }
            });
            certSyncThread.start();
            SubscriptionDataHolder.getInstance()
                    .registerTenantSubscriptionStore(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            service.execute(() -> {
                try {
                    retrieveAllAPIMetadata();
                } catch (DataLoadingException e) {
                    log.error("Error while loading All API Metadata", e);
                }
            });
            if (GatewayUtils.isOnDemandLoading()) {
                try {
                    new EndpointCertificateDeployer().deployAllCertificatesAtStartup();
                } catch (APIManagementException e) {
                    log.error("Error while loading All certificate", e);
                }
            }
            gatewayNotifier.registerGateway();
            gatewayNotifier.startHeartbeat();

            // Wait for the certificate resync above to finish before deploying APIs and triggering the dynamic
            // SSL profile reload, so the reload does not read the trust store while it is still being rewritten.
            // No explicit timeout here: the resync's own certificate-retrieval call already bounds itself via
            // its configured retry/timeout policy (see APIUtil#executeHTTPRequestWithRetries), so this always
            // returns once that finishes rather than guessing at an outer duration.
            try {
                certSyncThread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Interrupted while waiting for the certificate resync to complete before deploying "
                        + "artifacts.", e);
            }

            ServiceReferenceHolder.getInstance().addLoadedTenant(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            retrieveAndDeployArtifacts(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            retrieveBlockConditionsAndKeyTemplates();
            retrieveApiKeys();
            WebhooksDataHolder.getInstance()
                    .registerTenantSubscriptionStore(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            jmsTransportHandlerForTrafficManager
                    .subscribeForJmsEvents(APIConstants.TopicNames.TOPIC_THROTTLE_DATA, new JMSMessageListener());
            jmsTransportHandlerForEventHub.subscribeForJmsEvents(APIConstants.TopicNames.TOPIC_CACHE_INVALIDATION,
                    new APIMgtGatewayCacheMessageListener());
            jmsTransportHandlerForEventHub
                    .subscribeForJmsEvents(APIConstants.TopicNames.TOPIC_NOTIFICATION,
                            new GatewayJMSMessageListener(true));
            jmsTransportHandlerForEventHub
                    .subscribeForJmsEvents(APIConstants.TopicNames.TOPIC_THROTTLE_DATA, new JMSMessageListener());
            jmsTransportHandlerForEventHub.subscribeForJmsEvents(APIConstants.TopicNames.TOPIC_ASYNC_WEBHOOKS_DATA,
                    new GatewayJMSMessageListener());
            copyTenantArtifacts();
            service.execute(() -> {
                APILoggerManager.getInstance().initializeAPILoggerList(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            });
            service.execute(() -> {
                LLMProviderManager.getInstance()
                        .initializeLLMProviderConfigurations(MultitenantConstants.SUPER_TENANT_DOMAIN_NAME);
            });
        } else {
            log.info("Running on migration enabled mode: Stopped at Gateway Startup listener completed");
        }
    }

    private void retrieveAllAPIMetadata() throws DataLoadingException {
        SubscriptionDataLoader subscriptionDataLoader = new SubscriptionDataLoaderImpl();
        List<API> apis = subscriptionDataLoader.loadAllTenantApiMetadata();
        if (apis != null && !apis.isEmpty()) {
            apis.forEach(api -> {
                if (TenantUtils.isTenantAvailable(api.getOrganization())) {
                    DataHolder.getInstance().addAPIMetaData(api);
                }
            });
        }
    }

    private void copyTenantArtifacts() {

        Path directory = Paths.get(tenantsRootPath);

        try (Stream<Path> files = Files.walk(directory, 1)) {
            files.filter(entry -> !entry.equals(directory))
                    .filter(Files::isDirectory).forEach(subdirectory ->
                    {
                        try {
                            FileUtils.copyFile(new File(synapseConfigRootPath + securedWebSocketInboundEp + ".xml"),
                                    new File(subdirectory.toAbsolutePath().toString() + File.separator +
                                            synapseDeploymentPath + File.separator + MultiXMLConfigurationBuilder.
                                            INBOUND_ENDPOINT_DIR + File.separator + securedWebSocketInboundEp + ".xml"
                                    ));
                            FileUtils.copyFile(new File(synapseConfigRootPath + webHookServerHTTPS + ".xml"),
                                    new File(subdirectory.toAbsolutePath().toString() + File.separator +
                                            synapseDeploymentPath + File.separator + MultiXMLConfigurationBuilder.
                                            INBOUND_ENDPOINT_DIR + File.separator + webHookServerHTTPS + ".xml"));
                        } catch (IOException e) {
                            log.error("Error while copying tenant artifacts", e);
                        }
                    });
        } catch (IOException e) {
            log.error("Error while retrieving tenants root folders ", e);
        }
    }

    private void retrieveAndDeployArtifacts(String tenantDomain) {

        if (gatewayArtifactSynchronizerProperties.isRetrieveFromStorageEnabled()) {
            if (APIConstants.GatewayArtifactSynchronizer.GATEWAY_STARTUP_SYNC
                    .equals(gatewayArtifactSynchronizerProperties.getGatewayStartup())) {
                try {
                    deployAPIsInSyncMode(tenantDomain);
                } catch (ArtifactSynchronizerException e) {
                    log.error("Error in Deploying APIs to gateway", e);
                }
                // Logic becomes too complex and less readable if we consolidated, better to keep the blocks separate,
                // especially since it enhances code clarity and maintainability
                try {
                    deployGatewayPoliciesInSyncMode(tenantDomain);
                } catch (ArtifactSynchronizerException e) {
                    log.error("Error in Deploying gateway policies to gateway", e);
                }
            } else {
                deployAPIsInAsyncMode(tenantDomain);
                deployGatewayPoliciesInAsyncMode(tenantDomain);
            }
        }
    }

    private void deployAPIsInSyncMode(String tenantDomain) throws ArtifactSynchronizerException {

        if (debugEnabled) {
            log.debug("Deploying Artifacts in synchronous mode");
        }
        syncModeDeploymentCount++;
        isAPIsDeployedInSyncMode = deployArtifactsAtStartup(tenantDomain);
        if (!isAPIsDeployedInSyncMode) {
            String logMessage = "Deployment attempt : " + syncModeDeploymentCount
                    + " was unsuccessful, Next retry in 1 second";
            if (syncModeDeploymentCount >= 4) {
                log.error(logMessage);
            } else if (syncModeDeploymentCount == 3) {
                log.warn(logMessage);
            }
            if (!(syncModeDeploymentCount > retryCount)) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    // Ignore
                }
                deployAPIsInSyncMode(tenantDomain);
            } else {
                log.error("Maximum retry limit exceeded. Server is starting without deploying all synapse artifacts");
            }
        } else {
            DataHolder.getInstance().setTenantDeployStatus(tenantDomain);
            log.info("Deployment attempt : " + syncModeDeploymentCount + " was successful");
        }
    }

    /**
     * Deploy all gateway policy artifacts in synchronous mode
     *
     * @param tenantDomain tenant domain
     * @throws ArtifactSynchronizerException if an error occurs while deploying gateway policy artifacts
     */
    private void deployGatewayPoliciesInSyncMode(String tenantDomain) throws ArtifactSynchronizerException {

        log.debug("Deploying gateway policy artifacts in synchronous mode");

        syncModeGatewayPolicyDeploymentCount++;
        isGatewayPoliciesDeployedInSyncMode = deployGatewayPolicyArtifactsAtStartup(tenantDomain);
        DataHolder.getInstance().setAllGatewayPoliciesDeployed(isGatewayPoliciesDeployedInSyncMode);
        if (!isGatewayPoliciesDeployedInSyncMode) {
            String logMessage = "Gateway policy deployment attempt : " + syncModeGatewayPolicyDeploymentCount +
                    " was unsuccessful, Next retry in 1 second";
            if (syncModeGatewayPolicyDeploymentCount >= 4) {
                log.error(logMessage);
            } else if (syncModeGatewayPolicyDeploymentCount == 3) {
                log.warn(logMessage);
            }
            if (!(syncModeGatewayPolicyDeploymentCount > retryCount)) {
                try {
                    Thread.sleep(1000);
                } catch (InterruptedException e) {
                    // Ignore
                }
                deployGatewayPoliciesInSyncMode(tenantDomain);
            } else {
                log.error(
                        "Maximum retry limit exceeded. Server is starting without deploying all gateway policy " +
                                "artifacts");
            }
        } else {
            log.info("Gateway policy deployment attempt : " + syncModeGatewayPolicyDeploymentCount + " was successful");
        }
    }

    @Override
    public void invoke() {

        CertificateReLoaderUtil.shutDownCertificateReLoader();
        if (jmsTransportHandlerForTrafficManager != null) {
            // This method will make shutdown the Listener.
            log.debug("Unsubscribe from JMS Events...");
            jmsTransportHandlerForTrafficManager.unSubscribeFromEvents();
        }
        if (jmsTransportHandlerForEventHub != null) {
            log.debug("Unsubscribe from JMS Events...");
            jmsTransportHandlerForEventHub.unSubscribeFromEvents();
        }
        if (gatewayNotifier != null) {
            gatewayNotifier.stopHeartbeat();
        }
        if (deploymentStatusNotifier != null) {
            deploymentStatusNotifier.shutdown();
        }
        if (opaqueApiKeyPublisher != null){
            if (log.isDebugEnabled()){
                log.debug("Shutting down OpaqueApiKeyPublisher instance");
            }
            opaqueApiKeyPublisher.shutdownInstance();
        }
    }

    public void deployAPIsInAsyncMode(String tenantDomain) {

        new Thread(new AsyncAPIDeployment(tenantDomain)).start();
    }

    public void deployGatewayPoliciesInAsyncMode(String tenantDomain) {

        new Thread(new AsyncGatewayPolicyDeployment(tenantDomain)).start();
    }

    private void deployArtifactsInGateway(String tenantDomain) throws ArtifactSynchronizerException {

        if (debugEnabled) {
            log.debug("Deploying Artifacts in asynchronous mode");
        }

        long retryDuration = gatewayArtifactSynchronizerProperties.getRetryDuartion();
        int maxRetryCount = gatewayArtifactSynchronizerProperties.getMaxRetryCount();
        double reconnectionProgressionFactor = gatewayArtifactSynchronizerProperties.getRetryProgressionFactor();
        long maxReconnectDuration = 1000 * 60 * 60; // 1 hour
        int retryCount = 0;
        boolean retry = true;
        while (retry) {
            try {
                boolean isArtifactsDeployed = deployArtifactsAtStartup(tenantDomain);
                if (isArtifactsDeployed) {
                    DataHolder.getInstance().setTenantDeployStatus(tenantDomain);
                    log.info("Synapse Artifacts deployed Successfully in the Gateway");
                    retry = false;
                } else {
                    throw new ArtifactSynchronizerException("Unable to deploy synapse artifacts at gateway");
                }
            } catch (ArtifactSynchronizerException e) {
                if (!ExceptionCodes.ARTIFACT_SYNC_HTTP_REQUEST_FAILED.equals(e.getErrorHandler())) {
                    retryCount++;
                    if (retryCount <= maxRetryCount) {
                        String logMessage = "Unable to deploy synapse artifacts at gateway. Retry Attempt " + retryCount
                                + " in " + (retryDuration / 1000) + " seconds";
                        if (retryCount >= 4) {
                            log.error(logMessage);
                        } else if (retryCount == 3) {
                            log.warn(logMessage);
                        }
                        try {
                            Thread.sleep(retryDuration);
                            retryDuration = (long) (retryDuration * reconnectionProgressionFactor);
                            if (retryDuration > maxReconnectDuration) {
                                retryDuration = maxReconnectDuration;
                            }
                        } catch (InterruptedException ignore) {
                            // Ignore
                        }
                    } else {
                        log.error("Unable to deploy synapse artifacts at gateway. Maximum retry count exceeded.");
                        throw e;
                    }
                } else {
                    throw e;
                }
            }
        }
    }

    private void deployGatewayPolicyArtifactsInGateway(String tenantDomain) throws ArtifactSynchronizerException {

        log.debug("Deploying gateway policy artifacts in asynchronous mode");

        long retryDuration = gatewayArtifactSynchronizerProperties.getRetryDuartion();
        int maxRetryCount = gatewayArtifactSynchronizerProperties.getMaxRetryCount();
        double reconnectionProgressionFactor = gatewayArtifactSynchronizerProperties.getRetryProgressionFactor();
        long maxReconnectDuration = 1000 * 60 * 60; // 1 hour
        int retryCount = 0;
        boolean retry = true;
        while (retry) {
            try {
                boolean isArtifactsDeployed = deployGatewayPolicyArtifactsAtStartup(tenantDomain);
                DataHolder.getInstance().setAllGatewayPoliciesDeployed(isArtifactsDeployed);
                if (isArtifactsDeployed) {
                    log.info("Gateway policy artifacts deployed Successfully in the Gateway");
                    retry = false;
                } else {
                    throw new ArtifactSynchronizerException("Unable to deploy gateway policy artifacts at gateway");
                }
            } catch (ArtifactSynchronizerException e) {
                if (!ExceptionCodes.ARTIFACT_SYNC_HTTP_REQUEST_FAILED.equals(e.getErrorHandler())) {
                    retryCount++;
                    if (retryCount <= maxRetryCount) {
                        String logMessage = "Unable to deploy gateway policy artifacts at gateway. Retry Attempt "
                                + retryCount + " in " + (retryDuration / 1000) + " seconds";
                        if (retryCount >= 4) {
                            log.error(logMessage);
                        } else if (retryCount == 3) {
                            log.warn(logMessage);
                        }
                        try {
                            Thread.sleep(retryDuration);
                            retryDuration = (long) (retryDuration * reconnectionProgressionFactor);
                            if (retryDuration > maxReconnectDuration) {
                                retryDuration = maxReconnectDuration;
                            }
                        } catch (InterruptedException ignore) {
                            // Ignore
                        }
                    } else {
                        log.error(
                                "Unable to deploy gateway policy artifacts at gateway. Maximum retry count exceeded.");
                        throw e;
                    }
                } else {
                    throw e;
                }
            }
        }
    }

    private void retrieveBlockConditionsAndKeyTemplates() {

        if (throttleProperties.getBlockCondition().isEnabled()) {
            BlockingConditionRetriever webServiceThrottleDataRetriever = new BlockingConditionRetriever();
            webServiceThrottleDataRetriever.startWebServiceThrottleDataRetriever();
            KeyTemplateRetriever webServiceBlockConditionsRetriever = new KeyTemplateRetriever();
            webServiceBlockConditionsRetriever.startKeyTemplateDataRetriever();
        }
    }

    private void retrieveApiKeys() {

        String tenantDomain = PrivilegedCarbonContext.getThreadLocalCarbonContext().getTenantDomain();
        APIKeysRetriever webServiceAPIKeysRetriever = new APIKeysRetriever();
        webServiceAPIKeysRetriever.startWebServiceApiKeyRetriever(tenantDomain);
    }

    @Override
    public void createdConfigurationContext(ConfigurationContext configContext) {

        String tenantDomain = PrivilegedCarbonContext.getThreadLocalCarbonContext().getTenantDomain();
        log.debug("Registering ServerStartupListener for SubscriptionStore for the tenant domain : " + tenantDomain);
        SubscriptionDataHolder.getInstance().registerTenantSubscriptionStore(tenantDomain);
        log.debug("Registered ServerStartupListener for SubscriptionStore for the tenant domain : " + tenantDomain);
        log.debug("Initializing ServerStartupListener for SubscriptionStore for the tenant domain : " + tenantDomain);
        SubscriptionDataHolder.getInstance().initializeSubscriptionStore(tenantDomain);
        log.debug("Initialized ServerStartupListener for SubscriptionStore for the tenant domain : " + tenantDomain);
        WebhooksDataHolder.getInstance().registerTenantSubscriptionStore(tenantDomain);
        service.execute(() -> {
            APILoggerManager.getInstance().initializeAPILoggerList(tenantDomain);
        });

        cleanDeployment(configContext.getAxisConfiguration().getRepository().getPath());
        new Thread(() -> {
            try {
                new EndpointCertificateDeployer(tenantDomain).deployAllTenantCertificatesAtStartup();
                new GoogleAnalyticsConfigDeployer(tenantDomain).deploy();
                LLMProviderManager.getInstance().initializeLLMProviderConfigurations(tenantDomain);
            } catch (APIManagementException e) {
                log.error(e);
            }
        }).start();
        retrieveAndDeployArtifacts(tenantDomain);
        retrieveApiKeys();
        ServiceReferenceHolder.getInstance().addLoadedTenant(tenantDomain);
    }

    @Override
    public void terminatedConfigurationContext(ConfigurationContext configCtx) {

        String tenantDomain = PrivilegedCarbonContext.getThreadLocalCarbonContext().getTenantDomain();
        ServiceReferenceHolder.getInstance().removeUnloadedTenant(tenantDomain);
        DataHolder.getInstance().markApisAsUnDeployedInTenant(tenantDomain);
        log.debug("UNRegistering ServerStartupListener for SubscriptionStore for the tenant domain : " + tenantDomain);
        SubscriptionDataHolder.getInstance().unregisterTenantSubscriptionStore(tenantDomain);
        log.debug("UNRegistered ServerStartupListener for SubscriptionStore for the tenant domain : " + tenantDomain);
        WebhooksDataHolder.getInstance().unregisterTenantSubscriptionStore(tenantDomain);
    }

    @Override
    public void terminatingConfigurationContext(ConfigurationContext configCtx) {

        cleanDeployment(configCtx.getAxisConfiguration().getRepository().getPath());
    }

    @Override
    public void shutDownListener() {

        if (jmsTransportHandlerForTrafficManager != null) {
            // This method will make shutdown the Listener.
            log.debug("Unsubscribe from JMS Events...");
            jmsTransportHandlerForTrafficManager.unSubscribeFromEvents();
        }
        if (jmsTransportHandlerForEventHub != null) {
            log.debug("Unsubscribe from JMS Events...");
            jmsTransportHandlerForEventHub.unSubscribeFromEvents();
        }
    }

    class AsyncAPIDeployment implements Runnable {

        private String tenantDomain;

        public AsyncAPIDeployment(String tenantDomain) {

            this.tenantDomain = tenantDomain;
        }

        @Override
        public void run() {

            try {
                deployArtifactsInGateway(tenantDomain);
            } catch (ArtifactSynchronizerException e) {
                log.error("Error in Deploying APIs to gateway", e);
            }
        }
    }

    class AsyncGatewayPolicyDeployment implements Runnable {

        private String tenantDomain;

        public AsyncGatewayPolicyDeployment(String tenantDomain) {

            this.tenantDomain = tenantDomain;
        }

        @Override
        public void run() {

            try {
                deployGatewayPolicyArtifactsInGateway(tenantDomain);
            } catch (ArtifactSynchronizerException e) {
                log.error("Error in deploying gateway policies to gateway", e);
            }
        }
    }
}