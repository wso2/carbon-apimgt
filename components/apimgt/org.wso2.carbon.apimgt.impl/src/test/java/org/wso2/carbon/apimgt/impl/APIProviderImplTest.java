/*
 * Copyright (c) 2017-2026, Choreo Labs LLC. (https://choreolabs.com).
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

package org.wso2.carbon.apimgt.impl;

import org.apache.axiom.om.OMElement;
import org.apache.axiom.om.impl.builder.StAXOMBuilder;
import org.apache.axis2.util.JavaUtils;
import org.apache.commons.io.IOUtils;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InOrder;
import org.mockito.Mockito;
import org.mockito.stubbing.Answer;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PowerMockIgnore;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.core.classloader.annotations.SuppressStaticInitializationFor;
import org.powermock.modules.junit4.PowerMockRunner;
import org.powermock.reflect.Whitebox;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.BlockConditionNotFoundException;
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.api.FaultGatewaysException;
import org.wso2.carbon.apimgt.api.doc.model.APIResource;
import org.wso2.carbon.apimgt.api.dto.CertificateMetadataDTO;
import org.wso2.carbon.apimgt.api.dto.UserApplicationAPIUsage;
import org.wso2.carbon.apimgt.api.model.AIConfiguration;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.APIProduct;
import org.wso2.carbon.apimgt.api.model.APIProductIdentifier;
import org.wso2.carbon.apimgt.api.model.APIPublisher;
import org.wso2.carbon.apimgt.api.model.APIRevision;
import org.wso2.carbon.apimgt.api.model.APISearchResult;
import org.wso2.carbon.apimgt.api.model.APIStateChangeResponse;
import org.wso2.carbon.apimgt.api.model.APIStore;
import org.wso2.carbon.apimgt.api.model.ApiTypeWrapper;
import org.wso2.carbon.apimgt.api.model.BlockConditionsDTO;
import org.wso2.carbon.apimgt.api.model.CORSConfiguration;
import org.wso2.carbon.apimgt.api.model.Documentation;
import org.wso2.carbon.apimgt.api.model.Documentation.DocumentSourceType;
import org.wso2.carbon.apimgt.api.model.Documentation.DocumentVisibility;
import org.wso2.carbon.apimgt.api.model.DocumentationType;
import org.wso2.carbon.apimgt.api.model.KeyManager;
import org.wso2.carbon.apimgt.api.model.LLMProvider;
import org.wso2.carbon.apimgt.api.model.OperationPolicy;
import org.wso2.carbon.apimgt.api.model.OperationPolicyData;
import org.wso2.carbon.apimgt.api.model.OperationPolicySpecification;
import org.wso2.carbon.apimgt.api.model.Scope;
import org.wso2.carbon.apimgt.api.model.SubscribedAPI;
import org.wso2.carbon.apimgt.api.model.Subscriber;
import org.wso2.carbon.apimgt.api.model.URITemplate;
import org.wso2.carbon.apimgt.api.model.policy.APIPolicy;
import org.wso2.carbon.apimgt.api.model.policy.ApplicationPolicy;
import org.wso2.carbon.apimgt.api.model.policy.Condition;
import org.wso2.carbon.apimgt.api.model.policy.GlobalPolicy;
import org.wso2.carbon.apimgt.api.model.policy.HTTPVerbCondition;
import org.wso2.carbon.apimgt.api.model.policy.Pipeline;
import org.wso2.carbon.apimgt.api.model.policy.PolicyConstants;
import org.wso2.carbon.apimgt.api.model.policy.QuotaPolicy;
import org.wso2.carbon.apimgt.api.model.policy.RequestCountLimit;
import org.wso2.carbon.apimgt.api.model.policy.SubscriptionPolicy;
import org.wso2.carbon.apimgt.impl.certificatemgt.CertificateManagerImpl;
import org.wso2.carbon.apimgt.impl.dao.ApiMgtDAO;
import org.wso2.carbon.apimgt.impl.dao.GatewayArtifactsMgtDAO;
import org.wso2.carbon.apimgt.impl.dao.ScopesDAO;
import org.wso2.carbon.apimgt.impl.dto.GatewayArtifactSynchronizerProperties;
import org.wso2.carbon.apimgt.impl.dto.KeyManagerDto;
import org.wso2.carbon.apimgt.impl.dto.WorkflowDTO;
import org.wso2.carbon.apimgt.impl.dto.WorkflowProperties;
import org.wso2.carbon.apimgt.impl.factory.KeyManagerHolder;
import org.wso2.carbon.apimgt.impl.gatewayartifactsynchronizer.ArtifactSaver;
import org.wso2.carbon.apimgt.impl.gatewayartifactsynchronizer.exception.ArtifactSynchronizerException;
import org.wso2.carbon.apimgt.impl.importexport.APIImportExportException;
import org.wso2.carbon.apimgt.impl.importexport.ImportExportAPI;
import org.wso2.carbon.apimgt.impl.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.impl.notifier.events.Event;
import org.wso2.carbon.apimgt.impl.notifier.events.KeyTemplateEvent;
import org.wso2.carbon.apimgt.impl.notifier.events.ScopeEvent;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.impl.utils.MCPUtils;
import org.wso2.carbon.apimgt.impl.workflow.WorkflowConstants;
import org.wso2.carbon.apimgt.impl.workflow.WorkflowException;
import org.wso2.carbon.apimgt.impl.workflow.WorkflowExecutor;
import org.wso2.carbon.apimgt.impl.workflow.WorkflowExecutorFactory;
import org.wso2.carbon.apimgt.impl.workflow.WorkflowStatus;
import org.wso2.carbon.apimgt.persistence.APIPersistence;
import org.wso2.carbon.apimgt.persistence.dto.MediationInfo;
import org.wso2.carbon.apimgt.persistence.dto.Organization;
import org.wso2.carbon.apimgt.persistence.dto.PublisherAPI;
import org.wso2.carbon.apimgt.api.APIMgtResourceNotFoundException;
import org.wso2.carbon.apimgt.api.model.APIInfo;
import org.wso2.carbon.apimgt.persistence.dto.PublisherAPIInfo;
import org.wso2.carbon.apimgt.persistence.dto.PublisherAPISearchResult;
import org.wso2.carbon.apimgt.persistence.dto.UserContext;
import org.wso2.carbon.apimgt.persistence.exceptions.APIPersistenceException;
import org.wso2.carbon.apimgt.persistence.exceptions.MediationPolicyPersistenceException;
import org.wso2.carbon.apimgt.persistence.utils.RegistryPersistenceUtil;
import org.wso2.carbon.apimgt.spec.parser.definitions.OASParserUtil;
import org.wso2.carbon.context.PrivilegedCarbonContext;
import org.wso2.carbon.governance.api.generic.GenericArtifactManager;
import org.wso2.carbon.governance.api.generic.dataobjects.GenericArtifact;
import org.wso2.carbon.governance.api.util.GovernanceUtils;
import org.wso2.carbon.registry.core.Collection;
import org.wso2.carbon.registry.core.Registry;
import org.wso2.carbon.registry.core.Resource;
import org.wso2.carbon.registry.core.exceptions.RegistryException;
import org.wso2.carbon.registry.core.pagination.PaginationContext;
import org.wso2.carbon.registry.core.service.RegistryService;
import org.wso2.carbon.registry.core.session.UserRegistry;
import org.wso2.carbon.registry.core.utils.RegistryUtils;
import org.wso2.carbon.user.api.UserRealm;
import org.wso2.carbon.user.api.UserStoreException;
import org.wso2.carbon.user.core.UserStoreManager;
import org.wso2.carbon.user.core.service.RealmService;
import org.wso2.carbon.user.core.tenant.TenantManager;
import org.wso2.carbon.utils.multitenancy.MultitenantUtils;

import java.io.File;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import javax.cache.Caching;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.wso2.carbon.apimgt.impl.token.ClaimsRetriever.DEFAULT_DIALECT_URI;

@RunWith(PowerMockRunner.class)
@SuppressStaticInitializationFor("org.wso2.carbon.context.PrivilegedCarbonContext")
@PrepareForTest({ ServiceReferenceHolder.class, ApiMgtDAO.class, APIUtil.class, APIGatewayManager.class,
        GovernanceUtils.class, PrivilegedCarbonContext.class, WorkflowExecutorFactory.class, JavaUtils.class,
        APIProviderImpl.class, APIManagerFactory.class, RegistryUtils.class,
        Caching.class, PaginationContext.class, MultitenantUtils.class, AbstractAPIManager.class, OASParserUtil.class,
        KeyManagerHolder.class, CertificateManagerImpl.class , PublisherAPI.class, Organization.class,
        APIPersistence.class, GatewayArtifactsMgtDAO.class, RegistryPersistenceUtil.class, MCPUtils.class})
@PowerMockIgnore({"javax.security.*", "javax.naming.*"})
public class APIProviderImplTest {

    private ApiMgtDAO apimgtDAO;
    private GatewayArtifactsMgtDAO gatewayArtifactsMgtDAO;
    private ScopesDAO scopesDAO;
    private KeyManager keyManager;
    private Registry registry;
    private GenericArtifactManager artifactManager;
    private APIGatewayManager gatewayManager;
    private GenericArtifact artifact;
    private CertificateManagerImpl certificateManager;
    private APIManagerConfiguration config;
    private APIPersistence apiPersistenceInstance;
    private String superTenantDomain;
    private String apiUUID = "12640983654";
    private final String artifactPath = "artifact/path";

    @Before
    public void init() throws Exception {
        System.setProperty("carbon.home", APIProviderImplTest.class.getResource("/").getFile());
        PowerMockito.mockStatic(ApiMgtDAO.class);
        PowerMockito.mockStatic(GatewayArtifactsMgtDAO.class);
        PowerMockito.mockStatic(PrivilegedCarbonContext.class);
        PowerMockito.mockStatic(RegistryUtils.class);
        PowerMockito.mockStatic(GovernanceUtils.class);
        PowerMockito.mockStatic(WorkflowExecutorFactory.class);
        PowerMockito.mockStatic(KeyManagerHolder.class);
        PowerMockito.mockStatic(Caching.class);
        PowerMockito.mockStatic(PaginationContext.class);
        PowerMockito.mockStatic(APIUtil.class);
        PowerMockito.mockStatic(APIGatewayManager.class);
        PowerMockito.mockStatic(CertificateManagerImpl.class);
        PowerMockito.mockStatic(RegistryPersistenceUtil.class);
        apimgtDAO = Mockito.mock(ApiMgtDAO.class);
        gatewayArtifactsMgtDAO = Mockito.mock(GatewayArtifactsMgtDAO.class);
        scopesDAO = Mockito.mock(ScopesDAO.class);
        keyManager = Mockito.mock(KeyManager.class);
        apiPersistenceInstance = Mockito.mock(APIPersistence.class);
        certificateManager = Mockito.mock(CertificateManagerImpl.class);
        Mockito.when(keyManager.getResourceByApiId(Mockito.anyString())).thenReturn(null);
        Mockito.when(keyManager.registerNewResource(Mockito.any(API.class), Mockito.any(Map.class))).thenReturn(true);
        KeyManagerDto keyManagerDto = new KeyManagerDto();
        keyManagerDto.setName("default");
        keyManagerDto.setKeyManager(keyManager);
        keyManagerDto.setIssuer("https://localhost");
        Map<String, KeyManagerDto> tenantKeyManagerDtoMap = new HashMap<>();
        tenantKeyManagerDtoMap.put("default", keyManagerDto);
        PowerMockito.when(KeyManagerHolder.getTenantKeyManagers("carbon.super")).thenReturn(tenantKeyManagerDtoMap);
        PowerMockito.when(CertificateManagerImpl.getInstance()).thenReturn(certificateManager);

        PowerMockito.when(APIUtil.isAPIManagementEnabled()).thenReturn(false);
        PowerMockito.when(APIUtil.replaceEmailDomainBack(Mockito.anyString())).thenReturn("admin");
        Mockito.when(APIUtil.replaceEmailDomain(Mockito.anyString())).thenReturn("admin");

        PrivilegedCarbonContext prcontext = Mockito.mock(PrivilegedCarbonContext.class);
        PowerMockito.when(PrivilegedCarbonContext.getThreadLocalCarbonContext()).thenReturn(prcontext);

        PowerMockito.doNothing().when(prcontext).setUsername(Mockito.anyString());
        PowerMockito.doNothing().when(prcontext).setTenantDomain(Mockito.anyString(), Mockito.anyBoolean());

        artifactManager = Mockito.mock(GenericArtifactManager.class);
        registry = Mockito.mock(Registry.class);
        PowerMockito.when(APIUtil.getArtifactManager(any(Registry.class), Mockito.anyString()))
                .thenReturn(artifactManager);
        artifact = Mockito.mock(GenericArtifact.class);
        gatewayManager = Mockito.mock(APIGatewayManager.class);
        Mockito.when(APIGatewayManager.getInstance()).thenReturn(gatewayManager);

        TestUtils.mockRegistryAndUserRealm(-1234);
        TestUtils.mockAPICacheClearence();
        TestUtils.mockAPIMConfiguration();
        mockDocumentationCreation();

        config = Mockito.mock(APIManagerConfiguration.class);
        APIManagerConfigurationService apiManagerConfigurationService = new APIManagerConfigurationServiceImpl(config);
        ServiceReferenceHolder.getInstance().setAPIManagerConfigurationService(apiManagerConfigurationService);
        APIManagerConfiguration config = ServiceReferenceHolder.getInstance().getAPIManagerConfigurationService()
                .getAPIManagerConfiguration();
        GatewayArtifactSynchronizerProperties synchronizerProperties = new GatewayArtifactSynchronizerProperties();
        Mockito.when(config.getGatewayArtifactSynchronizerProperties()).thenReturn(synchronizerProperties);
        Mockito.when(config.getApiRecommendationEnvironment()).thenReturn(null);

        PowerMockito.when(APIUtil.replaceSystemProperty(Mockito.anyString())).thenAnswer((Answer<String>) invocation -> {
            Object[] args = invocation.getArguments();
            return (String) args[0];
        });
        TestUtils.initConfigurationContextService(true);
        superTenantDomain = "carbon.super";
    }



    @Test
    public void testGetSubscribersOfProvider() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Set<Subscriber> subscriberSet = new HashSet<Subscriber>();
        Mockito.when(apimgtDAO.getSubscribersOfProvider("testID")).thenReturn(subscriberSet);
        Assert.assertNotNull(apiProvider.getSubscribersOfProvider("testID"));
        Mockito.when(apimgtDAO.getSubscribersOfProvider("testID")).thenThrow(APIManagementException.class);
        try {
            apiProvider.getSubscribersOfProvider("testID");
            assertTrue(false);
        } catch (APIManagementException e) {
            Assert.assertEquals("Failed to get Subscribers for : testID", e.getMessage());
        }
    }

    @Test
    public void testGetAllAPIUsageByProvider() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        UserApplicationAPIUsage[] userApplicationAPIUsages = new UserApplicationAPIUsage[]{};
        Mockito.when(apimgtDAO.getAllAPIUsageByProvider("testProvider")).
                thenReturn((userApplicationAPIUsages));
        assertNotNull(apiProvider.getAllAPIUsageByProvider(("testProvider")));
    }

    @Test
    public void testGetSubscribersOfAPI() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Set<Subscriber> subscriberSet = new HashSet<Subscriber>();
        APIIdentifier apiId = new APIIdentifier("admin", "API1", "1.0.1");
        Mockito.when(apimgtDAO.getSubscribersOfAPI(apiId)).thenReturn(subscriberSet);
        Assert.assertNotNull(apiProvider.getSubscribersOfAPI(apiId));
        Mockito.when(apimgtDAO.getSubscribersOfAPI(apiId)).thenThrow(APIManagementException.class);
        try {
            apiProvider.getSubscribersOfAPI(apiId);
            assertTrue(false);
        } catch (APIManagementException e) {
            Assert.assertEquals("Failed to get subscribers for API : API1", e.getMessage());
        }
    }

    @Test
    public void testGetAPISubscriptionCountByAPI() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Long count = Long.parseLong("10");
        APIIdentifier apiId = new APIIdentifier("admin", "API1", "1.0.1");
        Mockito.when(apimgtDAO.getAPISubscriptionCountByAPI(apiId)).thenReturn(count);
        assertEquals(count, (Long) apiProvider.getAPISubscriptionCountByAPI(apiId));
        Mockito.when(apimgtDAO.getAPISubscriptionCountByAPI(apiId)).thenThrow(APIManagementException.class);
        try {
            apiProvider.getAPISubscriptionCountByAPI(apiId);
            assertTrue(false);
        } catch (APIManagementException e) {
            Assert.assertEquals("Failed to get APISubscriptionCount for: API1", e.getMessage());
        }
    }

    @Test
    public void testUpdateAPIsInExternalAPIStores() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        APIIdentifier apiId = new APIIdentifier("admin", "API1", "1.0.1");
        API api = new API(apiId);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);
        api.setUuid(UUID.randomUUID().toString());
        APIPublisher publisher = Mockito.mock(APIPublisher.class);

        Set<APIStore> apiStores = new HashSet<APIStore>();
        APIStore apiStore = new APIStore();
        apiStore.setDisplayName("testName");
        apiStore.setName("testStoreName");
        apiStore.setPublisher(publisher);
        apiStore.setEndpoint("testEndpoint");
        apiStore.setType("testType");
        apiStores.add(apiStore);
        APIStore apiStore1 = new APIStore();
        apiStore1.setDisplayName("testName1");
        apiStore1.setName("testStoreName1");
        apiStore1.setEndpoint("testEndpoint");
        apiStore1.setType("testType");
        apiStore1.setPublisher(publisher);
        apiStores.add(apiStore1);

        PowerMockito.when(APIUtil.getExternalStores(-1)).thenReturn(apiStores);
        PowerMockito.when(APIUtil.isAPIsPublishToExternalAPIStores(-1)).thenReturn(true);
        Mockito.when(apimgtDAO.getExternalAPIStoresDetails(api.getUuid())).thenReturn(apiStores);
        Mockito.when(publisher.isAPIAvailable(api, apiStore)).thenReturn(true);
        Mockito.when(publisher.isAPIAvailable(api, apiStore1)).thenReturn(true);
        Mockito.when(APIUtil.getExternalAPIStore(apiStore.getName(), -1)).thenReturn(apiStore);
        Mockito.when(APIUtil.getExternalAPIStore(apiStore1.getName(), -1)).thenReturn(apiStore1);
        Assert.assertTrue(apiProvider.updateAPIsInExternalAPIStores(api, apiStores, true));
    }

    @Test
    public void testGetExternalAPIStores() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        APIIdentifier apiId = new APIIdentifier("admin", "API1", "1.0.1");
        String uuid = UUID.randomUUID().toString();
        PowerMockito.when(APIUtil.isAPIsPublishToExternalAPIStores(-1)).thenReturn(true, false);
        Set<APIStore> apiStores = new HashSet<APIStore>();
        APIStore apiStore = new APIStore();
        apiStore.setDisplayName("testName");
        apiStore.setName("testStoreName");
        apiStores.add(apiStore);

        APIStore apiStore1 = new APIStore();
        apiStore1.setDisplayName("testName1");
        apiStore1.setName("testStoreName1");
        apiStores.add(apiStore1);
        Mockito.when(apimgtDAO.getExternalAPIStoresDetails(uuid)).thenReturn(apiStores);
        Assert.assertNotNull(apiProvider.getExternalAPIStores(uuid));
        // return null
        Assert.assertNull(apiProvider.getExternalAPIStores(uuid));
    }

    @Test
    public void testIsSynapseGateway() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        ServiceReferenceHolder sh = PowerMockito.mock(ServiceReferenceHolder.class);
        APIManagerConfigurationService apiManagerConfigurationService =
                Mockito.mock(APIManagerConfigurationService.class);
        APIManagerConfiguration apiManagerConfiguration = Mockito.mock(APIManagerConfiguration.class);
        PowerMockito.when(ServiceReferenceHolder.getInstance()).thenReturn(sh);
        Mockito.when(sh.getAPIManagerConfigurationService()).thenReturn(apiManagerConfigurationService);
        Mockito.when(apiManagerConfigurationService.getAPIManagerConfiguration()).thenReturn(apiManagerConfiguration);
        Mockito.when(apiManagerConfiguration.getFirstProperty(Mockito.anyString())).thenReturn("synapse");
        assertTrue(apiProvider.isSynapseGateway());
    }

    @Test
    public void testGetPolicyNames() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        String[] test = new String[]{};
        Mockito.when(apimgtDAO.getPolicyNames("testLevel", "testName")).thenReturn(test);
        assertNotNull(apiProvider.getPolicyNames("testName", "testLevel"));
    }

    @Test
    public void testIsGlobalPolicyKeyTemplateExists() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        GlobalPolicy globalPolicy = Mockito.mock(GlobalPolicy.class);
        Mockito.when(apimgtDAO.isKeyTemplatesExist(globalPolicy)).thenReturn(true);
        assertTrue(apiProvider.isGlobalPolicyKeyTemplateExists(globalPolicy));
    }

    @Test
    public void testHasAttachments() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.hasApplicationPolicyAttachedToApplication("testId","carbon.super")).thenReturn(true);
        assertTrue(apiProvider.hasAttachments("testName", "testId", PolicyConstants.POLICY_LEVEL_APP, "carbon.super"));
    }
    @Test
    public void testHasAttachmentsForAPI() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.hasAPIPolicyAttached("testId","carbon.super")).thenReturn(true);
        assertTrue(apiProvider.hasAttachments("testName", "testId", PolicyConstants.POLICY_LEVEL_API, "carbon.super"));
    }
    @Test
    public void testHasAttachmentsForSubscription() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.hasSubscriptionPolicyAttached("testId","carbon.super")).thenReturn(true);
        assertTrue(apiProvider.hasAttachments("testName", "testId", PolicyConstants.POLICY_LEVEL_SUB, "carbon.super"));
    }

    @Test
    public void testGetBlockConditions() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        List<BlockConditionsDTO> list = new ArrayList<BlockConditionsDTO>();
        Mockito.when(apimgtDAO.getBlockConditions(Mockito.anyString())).thenReturn(list);
        assertNotNull(apiProvider.getBlockConditions());
    }

    @Test
    public void testGetBlockCondition() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        BlockConditionsDTO blockConditionsDTO = new BlockConditionsDTO();
        Mockito.when(apimgtDAO.getBlockCondition(Mockito.anyInt())).thenReturn(blockConditionsDTO);
        assertNotNull(apiProvider.getBlockCondition(Mockito.anyInt()));
    }

    @Test
    public void testGetBlockConditionByUUID() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        BlockConditionsDTO blockConditionsDTO = new BlockConditionsDTO();
        Mockito.when(apimgtDAO.getBlockConditionByUUID("testUUID")).thenReturn(blockConditionsDTO);
        // Normal Path
        assertNotNull(apiProvider.getBlockConditionByUUID("testUUID"));
        Mockito.when(apimgtDAO.getBlockConditionByUUID("testUUID")).thenThrow(BlockConditionNotFoundException.class);
        // BlockConditionNotFound exception
        try {
            assertNull(apiProvider.getBlockConditionByUUID("testUUID"));
        } catch (APIManagementException e) {
            Assert.assertEquals(null, e.getMessage());
        }
    }

    @Test
    public void testGetBlockConditionsByConditionTypeAndValue() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        List<BlockConditionsDTO> list = new ArrayList<>();
        Mockito.when(apimgtDAO.getBlockConditionsByConditionTypeAndValue(Mockito.anyString(), Mockito.anyString(),
                Mockito.anyString())).thenReturn(list);
        assertNotNull(apiProvider.getLightweightBlockConditions("conditionType", "conditionValue"));
    }

    @Test
    public void testUpdateBlockCondition() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.updateBlockConditionState(1, "testState")).thenReturn(false, true);
        BlockConditionsDTO blockConditionsDTO = new BlockConditionsDTO();
        blockConditionsDTO.setConditionType("testType");
        blockConditionsDTO.setConditionValue("USER");
        PowerMockito.mockStatic(MultitenantUtils.class);
        PowerMockito.when(MultitenantUtils.getTenantAwareUsername("User")).thenReturn("testValue");
        Mockito.when(apimgtDAO.getBlockCondition(1)).thenReturn(blockConditionsDTO);
        //updateState false
        assertFalse(apiProvider.updateBlockCondition(1, "testState"));
        //updateState true
        assertTrue(apiProvider.updateBlockCondition(1, "testState"));
    }

    @Test
    public void testUpdateBlockConditionByUUID() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.updateBlockConditionStateByUUID("testID", "testState")).
                thenReturn(false, true);
        BlockConditionsDTO blockConditionsDTO = new BlockConditionsDTO();
        blockConditionsDTO.setConditionType("testType");
        blockConditionsDTO.setConditionValue("USER");
        Mockito.when(apimgtDAO.getBlockConditionByUUID("testState")).thenReturn(blockConditionsDTO);
        //updateState false
        assertFalse(apiProvider.updateBlockConditionByUUID("testID", "testState"));
        //updateState true
        assertTrue(apiProvider.updateBlockConditionByUUID("testID", "testState"));
    }

    @Test
    public void testAddBlockCondition() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        BlockConditionsDTO blockConditionsDTO = new BlockConditionsDTO();
        blockConditionsDTO.setUUID("12345");
        Mockito.when(apimgtDAO.addBlockConditions(Mockito.any(BlockConditionsDTO.class))).thenReturn(blockConditionsDTO);
        //condition type IP
        assertEquals("12345", apiProvider.addBlockCondition("IP", "testValue"));
        //condition type User
        assertEquals("12345", apiProvider.addBlockCondition("USER", "testValue"));
    }

    @Test
    public void testDeleteBlockCondition() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        BlockConditionsDTO blockConditionsDTO = new BlockConditionsDTO();
        Mockito.when(apimgtDAO.getBlockCondition(1111)).thenReturn(blockConditionsDTO);
        Mockito.when(apimgtDAO.deleteBlockCondition(1111)).thenReturn(false, true);
        //deleteState false
        assertFalse(apiProvider.deleteBlockCondition(1111));
        //deleteState true
        assertTrue(apiProvider.deleteBlockCondition(1111));
    }

    @Test
    public void testDeleteBlockConditionByUUID() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        BlockConditionsDTO blockConditionsDTO = new BlockConditionsDTO();
        blockConditionsDTO.setConditionType("testType");
        blockConditionsDTO.setConditionValue("USER");
        blockConditionsDTO.setConditionId(1111);
        Mockito.when(apimgtDAO.getBlockConditionByUUID("testId")).thenReturn(blockConditionsDTO);
        Mockito.when(apimgtDAO.deleteBlockCondition(1111)).thenReturn(false, true);
        PowerMockito.mockStatic(MultitenantUtils.class);
        PowerMockito.when(MultitenantUtils.getTenantAwareUsername("User")).thenReturn("testValue");
        //deleteState false
        assertFalse(apiProvider.deleteBlockConditionByUUID("testId"));
        //deleteState true
        assertTrue(apiProvider.deleteBlockConditionByUUID("testId"));
    }

    @Test
    public void testGetSubscriberClaims() throws APIManagementException, UserStoreException, XMLStreamException {
        String configuredClaims = "http://wso2.org/claim1,http://wso2.org/claim2";
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        // Mock retrieving the tenant domain
        PowerMockito.mockStatic(MultitenantUtils.class);
        PowerMockito.mockStatic(APIUtil.class);
        Mockito.when(MultitenantUtils.getTenantDomain("admin")).thenReturn("carbon.super");
        ServiceReferenceHolder serviceReferenceHolder = TestUtils.getServiceReferenceHolder();
        RealmService realmService = Mockito.mock(RealmService.class);
        TenantManager tenantManager = Mockito.mock(TenantManager.class);
        PowerMockito.when(ServiceReferenceHolder.getInstance()).thenReturn(serviceReferenceHolder);
        Mockito.when(serviceReferenceHolder.getRealmService()).thenReturn(realmService);
        Mockito.when(realmService.getTenantManager()).thenReturn(tenantManager);
        PowerMockito.when(tenantManager.getTenantId(ArgumentMatchers.anyString())).thenReturn(-1234);

        UserStoreManager userStoreManager = Mockito.mock(UserStoreManager.class);
        UserRealm userRealm = Mockito.mock(UserRealm.class);
        PowerMockito.when(realmService.getTenantUserRealm(-1234)).thenReturn(userRealm);
        PowerMockito.when(userRealm.getUserStoreManager()).thenReturn(userStoreManager);
        PowerMockito.when(userStoreManager.isExistingUser("admin")).thenReturn(true);
        PowerMockito.when(MultitenantUtils.getTenantAwareUsername("admin")).thenReturn("admin");

        SortedMap<String, String> claimValues = new TreeMap<String, String>();
        claimValues.put("claim1", "http://wso2.org/claim1");
        claimValues.put("claim2", "http://wso2.org/claim2");
        claimValues.put("claim3", "http://wso2.org/claim3");
        PowerMockito.when(APIUtil.getClaims("admin", -1234, DEFAULT_DIALECT_URI))
                .thenReturn(claimValues);
        APIManagerConfiguration configuration = Mockito.mock(APIManagerConfiguration.class);
        APIManagerConfigurationService configurationService = Mockito.mock(APIManagerConfigurationService.class);
        PowerMockito.when(serviceReferenceHolder.getAPIManagerConfigurationService()).thenReturn(configurationService);
        PowerMockito.when(configurationService.getAPIManagerConfiguration()).thenReturn(configuration);
        Mockito.when(configuration.getFirstProperty(APIConstants.API_PUBLISHER_SUBSCRIBER_CLAIMS)).
                thenReturn(configuredClaims);
        Map subscriberClaims = apiProvider.getSubscriberClaims("admin");
        assertNotNull(subscriberClaims);
        assertEquals(configuredClaims.split(",").length, subscriberClaims.size());
    }



    @Test
    public void testGetExternalWorkflowReferenceId() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getExternalWorkflowReferenceForSubscription(Mockito.anyInt())).thenReturn("testValue");
        assertNotNull("testValue", apiProvider.getExternalWorkflowReferenceId(Mockito.anyInt()));
    }

    @Test
    public void testGetAPIPolicy() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        PowerMockito.when(APIUtil.getTenantId("testUser")).thenReturn(1111);
        APIPolicy apiPolicy = Mockito.mock(APIPolicy.class);
        Mockito.when(apimgtDAO.getAPIPolicy("testPolicy", 1111)).thenReturn(apiPolicy);
        assertNotNull(apiProvider.getAPIPolicy("testUser", "testPolicy"));
    }

    @Test
    public void testGetAPIPolicyByUUID() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        APIPolicy apiPolicy = Mockito.mock(APIPolicy.class);
        Mockito.when(apimgtDAO.getAPIPolicyByUUID("1111")).thenReturn(apiPolicy, null);
        apiProvider.getAPIPolicyByUUID("1111");
        try {
            assertNotNull(apiProvider.getAPIPolicyByUUID("1111"));
        } catch (APIManagementException e) {
            assertEquals("Advanced Policy: 1111 was not found.", e.getMessage());
        }
    }

    @Test
    public void testGetApplicationPolicy() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        PowerMockito.when(APIUtil.getTenantId("testUser")).thenReturn(1111);
        ApplicationPolicy applicationPolicy = Mockito.mock(ApplicationPolicy.class);
        Mockito.when(apimgtDAO.getApplicationPolicy("testPolicy", 1111)).
                thenReturn(applicationPolicy);
        assertNotNull(apiProvider.getApplicationPolicy("testUser", "testPolicy"));
    }

    @Test
    public void testGetApplicationPolicyByUUID() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        ApplicationPolicy applicationPolicy = Mockito.mock(ApplicationPolicy.class);
        Mockito.when(apimgtDAO.getApplicationPolicyByUUID("1111")).thenReturn(applicationPolicy, null);
        apiProvider.getApplicationPolicyByUUID("1111");
        try {
            assertNotNull(apiProvider.getApplicationPolicyByUUID("1111"));
        } catch (APIManagementException e) {
            assertEquals("Application Policy: 1111 was not found.", e.getMessage());
        }
    }

    @Test
    public void testGetSubscriptionPolicy() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        PowerMockito.when(APIUtil.getTenantId("testUser")).thenReturn(1111);
        SubscriptionPolicy subscriptionPolicy = Mockito.mock(SubscriptionPolicy.class);
        Mockito.when(apimgtDAO.getSubscriptionPolicy("testPolicy", 1111)).
                thenReturn(subscriptionPolicy);
        assertNotNull(apiProvider.getSubscriptionPolicy("testUser", "testPolicy"));
    }

    @Test
    public void testGetSubscriptionPolicyByUUID() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        SubscriptionPolicy subscriptionPolicy = Mockito.mock(SubscriptionPolicy.class);
        Mockito.when(apimgtDAO.getSubscriptionPolicyByUUID("1111")).thenReturn(subscriptionPolicy, null);
        apiProvider.getSubscriptionPolicyByUUID("1111");
        try {
            assertNotNull(apiProvider.getSubscriptionPolicyByUUID("1111"));
        } catch (APIManagementException e) {
            assertEquals("Subscription Policy: 1111 was not found.", e.getMessage());
        }
    }

    @Test
    public void testGetGlobalPolicy() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        GlobalPolicy globalPolicy = Mockito.mock(GlobalPolicy.class);
        Mockito.when(apimgtDAO.getGlobalPolicy("testName")).
                thenReturn(globalPolicy);
        assertNotNull(apiProvider.getGlobalPolicy("testName"));
    }

    @Test
    public void testDeleteGlobalPolicyKeepsKeyTemplateUsedByOtherPolicies() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getGlobalPolicy("policy1"))
                .thenReturn(createGlobalPolicy("policy1", "$appId:$resourceKey"));
        Mockito.when(apimgtDAO.getGlobalPolicies(ArgumentMatchers.anyInt()))
                .thenReturn(new GlobalPolicy[]{createGlobalPolicy("policy2", "$appId:$resourceKey")});

        apiProvider.deletePolicy("admin", PolicyConstants.POLICY_LEVEL_GLOBAL, "policy1");

        // policy2 still uses the key template, so gateways must not be asked to remove it.
        PowerMockito.verifyStatic(APIUtil.class, Mockito.never());
        APIUtil.sendNotification(any(), ArgumentMatchers.eq(APIConstants.NotifierType.KEY_TEMPLATE.name()));
    }

    @Test
    public void testDeleteGlobalPolicyRemovesKeyTemplateNotUsedByOtherPolicies() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getGlobalPolicy("policy1"))
                .thenReturn(createGlobalPolicy("policy1", "$appId:$resourceKey"));
        Mockito.when(apimgtDAO.getGlobalPolicies(ArgumentMatchers.anyInt())).thenReturn(new GlobalPolicy[0]);

        apiProvider.deletePolicy("admin", PolicyConstants.POLICY_LEVEL_GLOBAL, "policy1");

        KeyTemplateEvent event = captureKeyTemplateEvent();
        assertEquals(APIConstants.EventType.CUSTOM_POLICY_DELETE.name(), event.getType());
        assertEquals("$appId:$resourceKey", event.getKeyTemplate());
    }

    @Test
    public void testUpdateGlobalPolicyKeyTemplateKeepsOldTemplateUsedByOtherPolicies() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getGlobalPolicy("policy1"))
                .thenReturn(createGlobalPolicy("policy1", "$appId:$resourceKey"));
        Mockito.when(apimgtDAO.getGlobalPolicies(ArgumentMatchers.anyInt())).thenReturn(new GlobalPolicy[]{
                createGlobalPolicy("policy1", "$appId:$resourceKey:$userId"),
                createGlobalPolicy("policy2", "$appId:$resourceKey")});

        apiProvider.updatePolicy(createGlobalPolicy("policy1", "$appId:$resourceKey:$userId"));

        // policy2 still uses the old key template, so only the new key template is added.
        KeyTemplateEvent event = captureKeyTemplateEvent();
        assertEquals(APIConstants.EventType.CUSTOM_POLICY_ADD.name(), event.getType());
        assertEquals("$appId:$resourceKey:$userId", event.getKeyTemplate());
    }

    @Test
    public void testUpdateGlobalPolicyKeyTemplateReplacesTemplateNotUsedByOtherPolicies()
            throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getGlobalPolicy("policy1"))
                .thenReturn(createGlobalPolicy("policy1", "$appId:$resourceKey"));
        Mockito.when(apimgtDAO.getGlobalPolicies(ArgumentMatchers.anyInt())).thenReturn(new GlobalPolicy[]{
                createGlobalPolicy("policy1", "$appId:$resourceKey:$userId")});

        apiProvider.updatePolicy(createGlobalPolicy("policy1", "$appId:$resourceKey:$userId"));

        // No other policy uses the old key template, so it is replaced as before.
        KeyTemplateEvent event = captureKeyTemplateEvent();
        assertEquals(APIConstants.EventType.CUSTOM_POLICY_UPDATE.name(), event.getType());
        assertEquals("$appId:$resourceKey", event.getOldKeyTemplate());
        assertEquals("$appId:$resourceKey:$userId", event.getNewKeyTemplate());
    }

    @Test
    public void testUpdateGlobalPolicyWithSameKeyTemplate() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getGlobalPolicy("policy1"))
                .thenReturn(createGlobalPolicy("policy1", "$appId:$resourceKey"));

        apiProvider.updatePolicy(createGlobalPolicy("policy1", "$appId:$resourceKey"));

        // The key template did not change, so there is no usage check and the update is sent as before.
        Mockito.verify(apimgtDAO, Mockito.never()).getGlobalPolicies(ArgumentMatchers.anyInt());
        KeyTemplateEvent event = captureKeyTemplateEvent();
        assertEquals(APIConstants.EventType.CUSTOM_POLICY_UPDATE.name(), event.getType());
        assertEquals("$appId:$resourceKey", event.getOldKeyTemplate());
        assertEquals("$appId:$resourceKey", event.getNewKeyTemplate());
    }

    @Test
    public void testDeleteGlobalPolicyKeepsKeyTemplateWhenUsageCheckFails() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getGlobalPolicy("policy1"))
                .thenReturn(createGlobalPolicy("policy1", "$appId:$resourceKey"));
        Mockito.when(apimgtDAO.getGlobalPolicies(ArgumentMatchers.anyInt()))
                .thenThrow(new APIManagementException("Error while retrieving global policies"));

        apiProvider.deletePolicy("admin", PolicyConstants.POLICY_LEVEL_GLOBAL, "policy1");

        // The delete does not fail, and the key template is kept on the gateways.
        PowerMockito.verifyStatic(APIUtil.class, Mockito.never());
        APIUtil.sendNotification(any(), ArgumentMatchers.eq(APIConstants.NotifierType.KEY_TEMPLATE.name()));
    }

    @Test
    public void testUpdateGlobalPolicyKeyTemplateAddsNewTemplateWhenUsageCheckFails()
            throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getGlobalPolicy("policy1"))
                .thenReturn(createGlobalPolicy("policy1", "$appId:$resourceKey"));
        Mockito.when(apimgtDAO.getGlobalPolicies(ArgumentMatchers.anyInt()))
                .thenThrow(new APIManagementException("Error while retrieving global policies"));

        apiProvider.updatePolicy(createGlobalPolicy("policy1", "$appId:$resourceKey:$userId"));

        // The update does not fail. The new key template is added and the old one is kept on the gateways.
        KeyTemplateEvent event = captureKeyTemplateEvent();
        assertEquals(APIConstants.EventType.CUSTOM_POLICY_ADD.name(), event.getType());
        assertEquals("$appId:$resourceKey:$userId", event.getKeyTemplate());
    }

    private GlobalPolicy createGlobalPolicy(String name, String keyTemplate) {
        GlobalPolicy globalPolicy = new GlobalPolicy(name);
        globalPolicy.setKeyTemplate(keyTemplate);
        return globalPolicy;
    }

    private KeyTemplateEvent captureKeyTemplateEvent() {
        ArgumentCaptor<Event> eventCaptor = ArgumentCaptor.forClass(Event.class);
        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.sendNotification(eventCaptor.capture(),
                ArgumentMatchers.eq(APIConstants.NotifierType.KEY_TEMPLATE.name()));
        return (KeyTemplateEvent) eventCaptor.getValue();
    }

    @Test
    public void testGetGlobalPolicyByUUID() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        GlobalPolicy globalPolicy = Mockito.mock(GlobalPolicy.class);
        Mockito.when(apimgtDAO.getGlobalPolicyByUUID("1111")).thenReturn(globalPolicy, null);
        apiProvider.getGlobalPolicyByUUID("1111");
        try {
            assertNotNull(apiProvider.getGlobalPolicyByUUID("1111"));
        } catch (APIManagementException e) {
            assertEquals("Global Policy: 1111 was not found.", e.getMessage());
        }
    }


    @Test
    public void testDeleteWorkflowTask() throws APIManagementException, WorkflowException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getAPIID(apiUUID)).thenReturn(1111);
        WorkflowExecutorFactory wfe = PowerMockito.mock(WorkflowExecutorFactory.class);
        Mockito.when(WorkflowExecutorFactory.getInstance()).thenReturn(wfe);
        WorkflowExecutor apiStateChangeWFExecutor = Mockito.mock(WorkflowExecutor.class);
        Mockito.when(wfe.getWorkflowExecutor(WorkflowConstants.WF_TYPE_AM_API_STATE)).
                thenReturn(apiStateChangeWFExecutor);
        WorkflowDTO workflowDTO = Mockito.mock(WorkflowDTO.class);
        Mockito.when(apimgtDAO.retrieveWorkflowFromInternalReference(Integer.toString(1111),
                WorkflowConstants.WF_TYPE_AM_API_STATE)).thenReturn(workflowDTO);
        APIIdentifier identifier = new APIIdentifier("admin", "API1", "1.0.0", apiUUID);
        apiProvider.deleteWorkflowTask(identifier);
        Mockito.verify(apimgtDAO, Mockito.times(1)).getAPIID(apiUUID);
    }

    @Test
    public void testDeleteAPIProductWorkflowTask() throws APIManagementException, WorkflowException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        Mockito.when(apimgtDAO.getAPIID(apiUUID)).thenReturn(1111);
        WorkflowExecutorFactory wfe = PowerMockito.mock(WorkflowExecutorFactory.class);
        Mockito.when(WorkflowExecutorFactory.getInstance()).thenReturn(wfe);
        WorkflowExecutor productStateChangeWorkflowExecutor = Mockito.mock(WorkflowExecutor.class);
        Mockito.when(wfe.getWorkflowExecutor(WorkflowConstants.WF_TYPE_AM_API_PRODUCT_STATE))
                .thenReturn(productStateChangeWorkflowExecutor);
        WorkflowDTO workflowDTO = Mockito.mock(WorkflowDTO.class);
        Mockito.when(apimgtDAO.retrieveWorkflowFromInternalReference(Integer.toString(1111),
                WorkflowConstants.WF_TYPE_AM_API_PRODUCT_STATE)).thenReturn(workflowDTO);
        APIProductIdentifier identifier = new APIProductIdentifier("admin", "APIProduct", "1.0.0",
                apiUUID);
        apiProvider.deleteWorkflowTask(identifier);
        Mockito.verify(apimgtDAO, Mockito.times(1)).getAPIID(apiUUID);
    }


    @Test
    public void testGetAPIUsageByAPIId() throws APIManagementException, RegistryException, UserStoreException {
        String uuid = UUID.randomUUID().toString();
        SubscribedAPI subscribedAPI1 = new SubscribedAPI(new Subscriber("user1"),
                new APIIdentifier("admin", "API1", "1.0.0"));
        SubscribedAPI subscribedAPI2 = new SubscribedAPI(new Subscriber("user1"),
                new APIIdentifier("admin", "API2", "1.0.0"));

        UserApplicationAPIUsage apiResult1 = new UserApplicationAPIUsage();
        apiResult1.addApiSubscriptions(subscribedAPI1);
        apiResult1.addApiSubscriptions(subscribedAPI2);

        SubscribedAPI subscribedAPI3 = new SubscribedAPI(new Subscriber("user2"),
                new APIIdentifier("admin", "API1", "1.0.0"));
        SubscribedAPI subscribedAPI4 = new SubscribedAPI(new Subscriber("user2"),
                new APIIdentifier("admin", "API2", "1.0.0"));

        UserApplicationAPIUsage apiResult2 = new UserApplicationAPIUsage();
        apiResult2.addApiSubscriptions(subscribedAPI3);
        apiResult2.addApiSubscriptions(subscribedAPI4);

        UserApplicationAPIUsage[] apiResults = {apiResult1, apiResult2};

        Mockito.when(apimgtDAO.getAllAPIUsageByProviderAndApiId(uuid, "org1"))
                .thenReturn(apiResults);
        Mockito.when(apimgtDAO.getAPIIdentifierFromUUID(uuid)).thenReturn(new APIIdentifier("admin", "API1", "1.0.0"));

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);

        List<SubscribedAPI> subscribedAPIs = apiProvider.getAPIUsageByAPIId(uuid, "org1");

        Assert.assertEquals(2, subscribedAPIs.size());
        Assert.assertEquals("user1", subscribedAPIs.get(0).getSubscriber().getName());
        Assert.assertEquals("user2", subscribedAPIs.get(1).getSubscriber().getName());
    }


    /**
     * Mock a state change workflow executor for which the state change request stays pending approval.
     */
    private WorkflowExecutor mockPendingStateChangeWorkflow(String workflowType, int apiOrApiProductId)
            throws APIManagementException, WorkflowException {

        WorkflowExecutorFactory wfe = PowerMockito.mock(WorkflowExecutorFactory.class);
        Mockito.when(WorkflowExecutorFactory.getInstance()).thenReturn(wfe);
        WorkflowExecutor stateChangeWFExecutor = Mockito.mock(WorkflowExecutor.class);
        Mockito.when(wfe.getWorkflowExecutor(workflowType)).thenReturn(stateChangeWFExecutor);
        APIManagerConfiguration apimConfig = ServiceReferenceHolder.getInstance()
                .getAPIManagerConfigurationService().getAPIManagerConfiguration();
        Mockito.when(apimConfig.getWorkflowProperties()).thenReturn(new WorkflowProperties());

        // No workflow exists before the state change. Once the executor runs, the request is pending approval.
        WorkflowDTO pendingWorkflowDTO = new WorkflowDTO();
        pendingWorkflowDTO.setStatus(WorkflowStatus.CREATED);
        Mockito.when(apimgtDAO.retrieveWorkflowFromInternalReference(Integer.toString(apiOrApiProductId),
                workflowType)).thenReturn(null, pendingWorkflowDTO);
        return stateChangeWFExecutor;
    }

    private Object getChecklistStoredInWorkflow(WorkflowExecutor stateChangeWFExecutor) throws WorkflowException {

        ArgumentCaptor<WorkflowDTO> captor = ArgumentCaptor.forClass(WorkflowDTO.class);
        Mockito.verify(stateChangeWFExecutor).execute(captor.capture());
        return captor.getValue().getMetadata().get(WorkflowConstants.WF_METADATA_LIFECYCLE_CHECKLIST);
    }

    private APIProduct createMockAPIProduct(String provider) {

        APIProductIdentifier productIdentifier = new APIProductIdentifier(provider, APIConstants.API_PRODUCT,
                APIConstants.API_PRODUCT_VERSION_1_0_0);
        APIProduct apiProduct = new APIProduct(productIdentifier);
        apiProduct.setContext("/test");
        apiProduct.setState(APIConstants.CREATED);
        apiProduct.setType(APIConstants.API_PRODUCT);
        apiProduct.setOrganization(APIConstants.SUPER_TENANT_DOMAIN);
        return apiProduct;
    }

    private void mockSequences(String seqLoc, String apiSeqLoc, APIIdentifier apiId) throws Exception {
        ServiceReferenceHolder sh = PowerMockito.mock(ServiceReferenceHolder.class);
        PowerMockito.when(ServiceReferenceHolder.getInstance()).thenReturn(sh);
        RegistryService registryService = Mockito.mock(RegistryService.class);
        PowerMockito.when(sh.getRegistryService()).thenReturn(registryService);
        UserRegistry registry = Mockito.mock(UserRegistry.class);
        PowerMockito.when(registryService.getGovernanceSystemRegistry(ArgumentMatchers.anyInt())).thenReturn(registry);
        Mockito.when(registry.resourceExists(seqLoc)).thenReturn(true);
        Collection seqCollection = Mockito.mock(Collection.class);
        Mockito.when(registry.get(seqLoc)).thenReturn(
                seqCollection);
        String[] seqChildPaths = {"path1"};
        Mockito.when(seqCollection.getChildren()).thenReturn(seqChildPaths);
        Resource sequence = Mockito.mock(Resource.class);
        Mockito.when(registry.get(seqChildPaths[0])).thenReturn(sequence);
        InputStream responseStream = IOUtils.toInputStream("<sequence name=\"fault-seq\"></sequence>", "UTF-8");
        OMElement seqElment = buildOMElement(responseStream);
        PowerMockito.when(APIUtil.buildOMElement(responseStream)).thenReturn(seqElment);
        Mockito.when(sequence.getContentStream()).thenReturn(responseStream);
        String customSeqFileLocation = "/custom/fault";
        Mockito.when(APIUtil.getSequencePath(apiId, apiSeqLoc)).thenReturn(
                customSeqFileLocation);
        Mockito.when(registry.resourceExists(customSeqFileLocation)).thenReturn(true);
        Collection customSeqCollection = Mockito.mock(Collection.class);
        Mockito.when(registry.get(customSeqFileLocation)).thenReturn(
                customSeqCollection);
        String[] customSeqChildPaths = {"path2"};
        Mockito.when(customSeqCollection.getChildren()).thenReturn(customSeqChildPaths);
        Resource customSequence = Mockito.mock(Resource.class);
        Mockito.when(registry.get(customSeqChildPaths[0])).thenReturn(customSequence);
        InputStream responseStream1 = IOUtils.toInputStream("<sequence name=\"custom-fault-seq\"></sequence>", "UTF-8");
        OMElement seqElment1 = buildOMElement(responseStream1);
        PowerMockito.when(APIUtil.buildOMElement(responseStream1)).thenReturn(seqElment1);
        Mockito.when(customSequence.getContentStream()).thenReturn(responseStream1);
    }

    private GlobalPolicy getPolicyGlobalLevel(){
        GlobalPolicy policy = new GlobalPolicy("1");

        policy.setDescription("Description");
        String siddhiQuery =
                "FROM RequestStream\n"
                        + "SELECT 'global_1' AS rule, messageID, true AS isEligible, (cast(map:get(propertiesMap,’ip’),’string’)"
                        + " == 3232235778) as isLocallyThrottled,"
                        + " 'global_1_key' AS throttle_key\n"
                        + "INSERT INTO EligibilityStream;";
        policy.setSiddhiQuery(siddhiQuery);
        return policy;
    }

    private static OMElement buildOMElement(InputStream inputStream) throws APIManagementException {
        XMLStreamReader parser;
        StAXOMBuilder builder;
        try {
            XMLInputFactory factory = XMLInputFactory.newInstance();
            factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
            parser = factory.createXMLStreamReader(inputStream);
            builder = new StAXOMBuilder(parser);
        } catch (XMLStreamException e) {
            String msg = "Error in initializing the parser.";
            throw new APIManagementException(msg, e);
        }

        return builder.getDocumentElement();
    }

    private APIPolicy getPolicyAPILevelPerUser(){
        APIPolicy policy = new APIPolicy("custom1");
        policy.setUserLevel(PolicyConstants.PER_USER);
        policy.setDescription("Description");
        //policy.setPolicyLevel("api");
        policy.setTenantDomain("carbon.super");

        RequestCountLimit defaultLimit = new RequestCountLimit();
        defaultLimit.setTimeUnit("min");
        defaultLimit.setUnitTime(5);
        defaultLimit.setRequestCount(400);

        QuotaPolicy defaultQuotaPolicy = new QuotaPolicy();
        defaultQuotaPolicy.setLimit(defaultLimit);
        defaultQuotaPolicy.setType("RequestCount");
        policy.setDefaultQuotaPolicy(defaultQuotaPolicy);

        List<Pipeline> pipelines;
        Pipeline p;
        QuotaPolicy quotaPolicy;
        List<Condition> condition;
        RequestCountLimit countlimit;
        Condition cond;
        pipelines = new ArrayList<Pipeline>();

        ///////////pipeline item start//////
        p = new Pipeline();
        quotaPolicy = new QuotaPolicy();
        quotaPolicy.setType("RequestCount");
        countlimit = new RequestCountLimit();
        countlimit.setTimeUnit("min");
        countlimit.setUnitTime(5);
        countlimit.setRequestCount(100);
        quotaPolicy.setLimit(countlimit);

        condition =  new ArrayList<Condition>();
        HTTPVerbCondition verbCond = new HTTPVerbCondition();
        verbCond.setHttpVerb("POST");
        condition.add(verbCond);
        p.setQuotaPolicy(quotaPolicy);
        p.setConditions(condition);
        pipelines.add(p);
        ///////////pipeline item end//////

        policy.setPipelines(pipelines);
        return policy;
    }

    private ApplicationPolicy getPolicyAppLevel(){
        ApplicationPolicy policy = new ApplicationPolicy("gold");
        policy.setDescription("Description");
        policy.setTenantDomain("carbon.super");
        RequestCountLimit defaultLimit = new RequestCountLimit();
        defaultLimit.setTimeUnit("min");
        defaultLimit.setUnitTime(5);
        defaultLimit.setRequestCount(1000);

        QuotaPolicy defaultQuotaPolicy = new QuotaPolicy();
        defaultQuotaPolicy.setLimit(defaultLimit);
        defaultQuotaPolicy.setType("RequestCount");
        policy.setDefaultQuotaPolicy(defaultQuotaPolicy);
        return policy;
    }

    private SubscriptionPolicy getPolicySubscriptionLevelperUser(){
        SubscriptionPolicy policy = new SubscriptionPolicy("gold");
        policy.setDescription("Description");

        RequestCountLimit defaultLimit = new RequestCountLimit();
        defaultLimit.setTimeUnit("min");
        defaultLimit.setUnitTime(5);
        defaultLimit.setRequestCount(200);

        QuotaPolicy defaultQuotaPolicy = new QuotaPolicy();
        defaultQuotaPolicy.setLimit(defaultLimit);
        defaultQuotaPolicy.setType("RequestCount");
        policy.setDefaultQuotaPolicy(defaultQuotaPolicy);
        return policy;
    }

    private byte[] getTenantConfigContent() {
        String tenantConf = "{\"EnableMonetization\":false,\"IsUnlimitedTierPaid\":false,\"ExtensionHandlerPosition\":\"bottom\","
                + "\"RESTAPIScopes\":{\"Scope\":[{\"Name\":\"apim:api_publish\",\"Roles\":\"admin,Internal/publisher\"},"
                + "{\"Name\":\"apim:api_create\",\"Roles\":\"admin,Internal/creator\"},{\"Name\":\"apim:api_view\","
                + "\"Roles\":\"admin,Internal/publisher,Internal/creator\"},{\"Name\":\"apim:subscribe\",\"Roles\":"
                + "\"admin,Internal/subscriber\"},{\"Name\":\"apim:tier_view\",\"Roles\":\"admin,Internal/publisher,"
                + "Internal/creator\"},{\"Name\":\"apim:tier_manage\",\"Roles\":\"admin\"},{\"Name\":\"apim:bl_view\","
                + "\"Roles\":\"admin\"},{\"Name\":\"apim:bl_manage\",\"Roles\":\"admin\"},{\"Name\":"
                + "\"apim:subscription_view\",\"Roles\":\"admin,Internal/creator\"},{\"Name\":"
                + "\"apim:subscription_block\",\"Roles\":\"admin,Internal/creator\"},{\"Name\":"
                + "\"apim:mediation_policy_view\",\"Roles\":\"admin\"},{\"Name\":\"apim:mediation_policy_create\","
                + "\"Roles\":\"admin\"},{\"Name\":\"apim:api_workflow_approve\",\"Roles\":\"admin\"},{\"Name\":"
                + "\"apim:apim:api_workflow_view\",\"Roles\":\"admin\"}]},\"NotificationsEnabled\":"
                + "\"true\",\"Notifications\":[{\"Type\":\"new_api_version\",\"Notifiers\":[{\"Class\":"
                + "\"org.wso2.carbon.apimgt.impl.notification.NewAPIVersionEmailNotifier\",\"ClaimsRetrieverImplClass\":"
                + "\"org.wso2.carbon.apimgt.impl.token.DefaultClaimsRetriever\",\"Title\":\"Version $2 of $1 Released\","
                + "\"Template\":\" <html> <body> <h3 style=\\\"color:Black;\\\">We’re happy to announce the arrival of"
                + " the next major version $2 of $1 API which is now available in Our API Store.</h3><a href=\\\"https:"
                + "//localhost:9443/devportal\\\">Click here to Visit WSO2 API Store</a></body></html>\"}]}],"
                + "\"DefaultRoles\":{\"PublisherRole\":{\"CreateOnTenantLoad\":true,\"RoleName\":"
                + "\"Internal/publisher\"},\"CreatorRole\":{\"CreateOnTenantLoad\":true,\"RoleName\":"
                + "\"Internal/creator\"},\"SubscriberRole\":{\"CreateOnTenantLoad\":true}}}";
        return tenantConf.getBytes();
    }

    private CORSConfiguration getCORSConfiguration() {
        List<String> acceessControlAllowHeaders = new ArrayList<String>();
        acceessControlAllowHeaders.add("Authorization");
        acceessControlAllowHeaders.add("Content-Type");

        List<String> acceessControlAllowOrigins = new ArrayList<String>();
        acceessControlAllowOrigins.add("*");

        List<String> acceessControlAllowMethods = new ArrayList<String>();
        acceessControlAllowMethods.add("GET");
        acceessControlAllowMethods.add("POST");

        return new CORSConfiguration(true, acceessControlAllowOrigins, true,
                acceessControlAllowHeaders, acceessControlAllowMethods);
    }

    private List<Documentation> getDocumentationList() {
        Documentation doc1 = new Documentation(DocumentationType.HOWTO, "How To");
        doc1.setVisibility(DocumentVisibility.API_LEVEL);
        doc1.setSourceType(DocumentSourceType.INLINE);
        doc1.setId("678ghk");
        doc1.setFilePath(APIConstants.REGISTRY_RESOURCE_URL_PREFIX + "files/provider/fileName");

        Documentation doc2 = new Documentation(DocumentationType.SUPPORT_FORUM, "Support Docs");
        doc2.setVisibility(DocumentVisibility.API_LEVEL);
        doc2.setSourceType(DocumentSourceType.FILE);
        doc2.setId("678ghk");
        doc2.setFilePath("/registry/resource/_system/governance/apimgt/applicationdata/provider/"
                + "files/provider/fileName");

        List<Documentation> docList = new ArrayList<Documentation>();
        docList.add(doc1);
        docList.add(doc2);

        return docList;
    }

    private void mockDocumentationCreation() throws Exception {
        GenericArtifactManager artifactManager = Mockito.mock(GenericArtifactManager.class);
        PowerMockito.whenNew(GenericArtifactManager.class).withAnyArguments().thenReturn(artifactManager);
        GenericArtifact artifact = Mockito.mock(GenericArtifact.class);
        Mockito.when(artifactManager.newGovernanceArtifact(any(QName.class))).thenReturn(artifact);
    }

    private static void setFinalStatic(Field field, Object newValue) throws Exception {
        field.setAccessible(true);
        Field modifiersField = Field.class.getDeclaredField("modifiers");
        modifiersField.setAccessible(true);
        modifiersField.setInt(field, field.getModifiers() & ~Modifier.FINAL);
        field.set(null, newValue);
    }

    /**
     * This method tests the retrieval of API Security Audit Properties from the Global Config
     * (i.e. deployment.toml)
     * @throws APIManagementException
     */
    @Test
    public void testGetSecurityAuditAttributesFromGlobalConfig() throws APIManagementException {
        // Instantiate required variables
        String username = "admin";
        String apiToken = "2780f0ca-3423-435f-0e9f-a634e0do65915";
        String collectionId = "8750f8ca-34f9-4baf-8b9f-c6854ed06534";
        String global = "true";
        // Mock retrieving the tenant domain
        PowerMockito.mockStatic(MultitenantUtils.class);
        Mockito.when(MultitenantUtils.getTenantDomain(username)).thenReturn("carbon.super");
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO,scopesDAO);

        // Create a mock APIManagerConfiguration Object for retrieving properties from the deployment.toml
        APIManagerConfiguration apiManagerConfiguration = PowerMockito.mock(APIManagerConfiguration.class);
        ServiceReferenceHolder serviceReferenceHolder = PowerMockito.mock(ServiceReferenceHolder.class);
        APIManagerConfigurationService apiManagerConfigurationService = PowerMockito.mock(APIManagerConfigurationService.class);

        PowerMockito.when(ServiceReferenceHolder.getInstance()).thenReturn(serviceReferenceHolder);
        Mockito.when(serviceReferenceHolder.getAPIManagerConfigurationService()).thenReturn(apiManagerConfigurationService);
        Mockito.when(apiManagerConfigurationService.getAPIManagerConfiguration()).thenReturn(apiManagerConfiguration);
        // Mock the properties read from the deployment.toml
        Mockito.when(apiManagerConfiguration.getFirstProperty(APIConstants.API_SECURITY_AUDIT_API_TOKEN)).thenReturn(apiToken);
        Mockito.when(apiManagerConfiguration.getFirstProperty(APIConstants.API_SECURITY_AUDIT_CID)).thenReturn(collectionId);
        Mockito.when(apiManagerConfiguration.getFirstProperty(APIConstants.API_SECURITY_AUDIT_GLOBAL)).thenReturn(global);

        // Pass the mocked properties into the getSecurityAuditAttributesFromConfig method
        JSONObject jsonObject = apiProvider.getSecurityAuditAttributesFromConfig(username);
        // Compare the properties from the returned object and the mocked ones.
        Assert.assertEquals(jsonObject.get(APIConstants.SECURITY_AUDIT_API_TOKEN), apiToken);
        Assert.assertEquals(jsonObject.get(APIConstants.SECURITY_AUDIT_COLLECTION_ID), collectionId);
    }

    /**
     * This method tests the retrieval of API Security Audit Properties from the Tenant Config
     * (i.e. tenant-conf.json)
     * @throws RegistryException
     * @throws APIManagementException
     */
    @Test
    public void testGetSecurityAuditAttributesFromTenantConfig()
            throws RegistryException, APIManagementException {
        // Instantiating required variables
        final int tenantId = -1234;

        String apiToken = "1234f0ca-9879-112f-0e8f-a098e0do12456";
        String collectionId = "467f8ca-40f8-4baf-8b0f-c6854ed04653";
        boolean overrideGlobal = true;

        // Sample JSONObject for mocking
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("apiToken", apiToken);
        jsonObject.put("collectionId", collectionId);
        jsonObject.put("overrideGlobal", overrideGlobal);

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO,scopesDAO);
        ServiceReferenceHolder serviceReferenceHolder = Mockito.mock(ServiceReferenceHolder.class);
        PowerMockito.mockStatic(ServiceReferenceHolder.class);
        RegistryService registryService = Mockito.mock(RegistryService.class);
        UserRegistry userRegistry = Mockito.mock(UserRegistry.class);
        Resource resource = Mockito.mock(Resource.class);
        Mockito.when(ServiceReferenceHolder.getInstance()).thenReturn(serviceReferenceHolder);
        Mockito.when(serviceReferenceHolder.getRegistryService()).thenReturn(registryService);
        Mockito.when(registryService.getConfigSystemRegistry(tenantId)).thenReturn(userRegistry);
        PowerMockito.mockStatic(APIUtil.class);
        Mockito.when(APIUtil.getSecurityAuditAttributesFromRegistry(superTenantDomain)).thenReturn(jsonObject);

        // Pass the mock values to the method call
        JSONObject jsonObject1 = apiProvider.getSecurityAuditAttributesFromConfig("admin");

        // Compare the API Token and Collection ID returned from the method call
        Assert.assertEquals(jsonObject1.get(APIConstants.SECURITY_AUDIT_API_TOKEN), apiToken);
        Assert.assertEquals(jsonObject1.get(APIConstants.SECURITY_AUDIT_COLLECTION_ID), collectionId);
    }

    /**
     * This method tests the retrieval of API Security Audit Properties when both the global config
     * and tenant configs return null
     * @throws APIManagementException
     */
    @Test
    public void testGetSecurityAuditAttributesFromNullConfig() throws APIManagementException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO,scopesDAO);
        // Make method call with null values
        JSONObject jsonObject = apiProvider.getSecurityAuditAttributesFromConfig("admin");
        // Check if the JSONObject returned is null
        assertNull(jsonObject);
    }

    /**
     * This method tests the retrieval of API Security Audit Properties when both the tenant and global
     * configs contain values
     * @throws APIManagementException
     * @throws RegistryException
     */
    @Test
    public void testGetSecurityAuditAttributesFromAllConfigs() throws APIManagementException, RegistryException {
        // Mock values from global config
        String username = "admin";
        String apiToken = "2780f0ca-3423-435f-0e9f-a634e0do65915";
        String collectionId = "8750f8ca-34f9-4baf-8b9f-c6854ed06534";
        String global = "true";
        // Mock retrieving the tenant domain
        PowerMockito.mockStatic(MultitenantUtils.class);
        Mockito.when(MultitenantUtils.getTenantDomain(username)).thenReturn("carbon.super");
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO,scopesDAO);

        // Create a mock APIManagerConfiguration Object for retrieving properties from the deployment.toml
        APIManagerConfiguration apiManagerConfiguration = PowerMockito.mock(APIManagerConfiguration.class);
        ServiceReferenceHolder serviceReferenceHolder = PowerMockito.mock(ServiceReferenceHolder.class);
        APIManagerConfigurationService apiManagerConfigurationService = PowerMockito.mock(APIManagerConfigurationService.class);

        PowerMockito.when(ServiceReferenceHolder.getInstance()).thenReturn(serviceReferenceHolder);
        Mockito.when(serviceReferenceHolder.getAPIManagerConfigurationService()).thenReturn(apiManagerConfigurationService);
        Mockito.when(apiManagerConfigurationService.getAPIManagerConfiguration()).thenReturn(apiManagerConfiguration);
        // Mock the properties read from the deployment.toml
        Mockito.when(apiManagerConfiguration.getFirstProperty(APIConstants.API_SECURITY_AUDIT_API_TOKEN)).thenReturn(apiToken);
        Mockito.when(apiManagerConfiguration.getFirstProperty(APIConstants.API_SECURITY_AUDIT_CID)).thenReturn(collectionId);
        Mockito.when(apiManagerConfiguration.getFirstProperty(APIConstants.API_SECURITY_AUDIT_GLOBAL)).thenReturn(global);

        // Mock values from tenant config
        final int tenantId = -1234;

        String apiToken1 = "1234f0ca-9879-112f-0e8f-a098e0do12456";
        String collectionId1 = "467f8ca-40f8-4baf-8b0f-c6854ed04653";
        boolean overrideGlobal = true;

        // Sample JSONObject for mocking
        JSONObject jsonObject = new JSONObject();
        jsonObject.put("apiToken", apiToken1);
        jsonObject.put("collectionId", collectionId1);
        jsonObject.put("overrideGlobal", overrideGlobal);

        PowerMockito.mockStatic(ServiceReferenceHolder.class);
        RegistryService registryService = Mockito.mock(RegistryService.class);
        UserRegistry userRegistry = Mockito.mock(UserRegistry.class);
        Resource resource = Mockito.mock(Resource.class);
        Mockito.when(ServiceReferenceHolder.getInstance()).thenReturn(serviceReferenceHolder);
        Mockito.when(serviceReferenceHolder.getRegistryService()).thenReturn(registryService);
        PowerMockito.mockStatic(APIUtil.class);
        Mockito.when(APIUtil.getSecurityAuditAttributesFromRegistry(superTenantDomain)).thenReturn(jsonObject);

        // Test the object to be returned when overrideGlobal is true
        JSONObject jsonObject1 = apiProvider.getSecurityAuditAttributesFromConfig("admin");
        Assert.assertEquals(jsonObject1.get(APIConstants.SECURITY_AUDIT_API_TOKEN), apiToken1);
        Assert.assertEquals(jsonObject1.get(APIConstants.SECURITY_AUDIT_COLLECTION_ID), collectionId1);

        // Test the object to be returned when overrideGlobal is false
        jsonObject.put("overrideGlobal", false);
        JSONObject jsonObject2 = apiProvider.getSecurityAuditAttributesFromConfig("admin");
        Assert.assertEquals(jsonObject2.get(APIConstants.SECURITY_AUDIT_API_TOKEN), apiToken);
        Assert.assertEquals(jsonObject2.get(APIConstants.SECURITY_AUDIT_COLLECTION_ID), collectionId);
    }

    /**
     * This method tests adding a new API Revision
     *
     * @throws APIManagementException
     */
    @Test
    public void testAddAPIRevision() throws APIManagementException, APIPersistenceException, APIImportExportException,
            ArtifactSynchronizerException {
        ImportExportAPI importExportAPI = Mockito.mock(ImportExportAPI.class);
        ArtifactSaver artifactSaver = Mockito.mock(ArtifactSaver.class);
        Mockito.doNothing().when(artifactSaver)
                .saveArtifact(Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString(),
                        Mockito.anyString(), Mockito.any(File.class));
        Mockito.when(GatewayArtifactsMgtDAO.getInstance()).thenReturn(gatewayArtifactsMgtDAO);
        APIProviderImplWrapper apiProvider =
                new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, importExportAPI, gatewayArtifactsMgtDAO,
                        artifactSaver);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0",
                "63e1e37e-a5b8-4be6-86a5-d6ae0749f131");

        API api = new API(apiId);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);
        String apiPath = "/apimgt/applicationdata/provider/admin/PizzaShackAPI/1.0.0/api";

        APIRevision apiRevision = new APIRevision();
        apiRevision.setApiUUID("63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        apiRevision.setDescription("test description revision 1");
        Mockito.when(apimgtDAO.getRevisionCountByAPI(Mockito.anyString())).thenReturn(0);
        Mockito.when(apimgtDAO.getMostRecentRevisionId(Mockito.anyString())).thenReturn(0);
        Mockito.when(APIUtil.getAPIIdentifierFromUUID(Mockito.anyString())).thenReturn(apiId);
        Mockito.when(APIUtil.getAPIPath(apiId)).thenReturn(apiPath);
        Mockito.when(apimgtDAO.getAPITypeFromUUID(Mockito.anyString())).thenReturn(APIConstants.API_TYPE_HTTP);
        PowerMockito.when(apiPersistenceInstance.addAPIRevision(any(Organization.class), Mockito.anyString(), Mockito.anyInt()))
                .thenReturn("b55e0fc3-9829-4432-b99e-02056dc91838");
        Mockito.when(APIUtil.getTenantConfig(Mockito.anyString())).thenReturn(new JSONObject());
        try {
            apiProvider.addAPIRevision(apiRevision, superTenantDomain);
        } catch (Exception e) {
            Assert.fail(e.getMessage());
        }
    }

    /**
     * This method tests adding a new API Revision and then retrieving API Revision by Revision UUID
     *
     * @throws APIManagementException
     */
    @Test
    public void testGetAPIRevision() throws APIManagementException, APIPersistenceException {
        ImportExportAPI importExportAPI = Mockito.mock(ImportExportAPI.class);
        ArtifactSaver artifactSaver = Mockito.mock(ArtifactSaver.class);
        APIProviderImplWrapper apiProvider =
                new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, importExportAPI, gatewayArtifactsMgtDAO,
                        artifactSaver);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0",
                "63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        API api = new API(apiId);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);
        String apiPath = "/apimgt/applicationdata/provider/admin/PizzaShackAPI/1.0.0/api";

        APIRevision apiRevision = new APIRevision();
        apiRevision.setApiUUID("63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        apiRevision.setDescription("test description revision 1");
        Mockito.when(apimgtDAO.getRevisionCountByAPI(Mockito.anyString())).thenReturn(0);
        Mockito.when(apimgtDAO.getMostRecentRevisionId(Mockito.anyString())).thenReturn(0);
        Mockito.when(APIUtil.getAPIIdentifierFromUUID(Mockito.anyString())).thenReturn(apiId);
        Mockito.when(APIUtil.getAPIPath(apiId)).thenReturn(apiPath);
        Mockito.when(apimgtDAO.getAPITypeFromUUID(Mockito.anyString())).thenReturn(APIConstants.API_TYPE_HTTP);

        PowerMockito.when(apiPersistenceInstance.addAPIRevision(any(Organization.class), Mockito.anyString(), Mockito.anyInt()))
                .thenReturn("b55e0fc3-9829-4432-b99e-02056dc91838");
        Mockito.when(APIUtil.getTenantConfig(Mockito.anyString())).thenReturn(new JSONObject());
        try {
            apiProvider.addAPIRevision(apiRevision, superTenantDomain);
            apiProvider.getAPIRevision("b55e0fc3-9829-4432-b99e-02056dc91838");
        } catch (Exception e) {
            Assert.fail(e.getMessage());
        }
    }

    /**
     * This method tests adding a new API Revision and then retrieving API Revisions by API UUID
     *
     * @throws APIManagementException
     */
    @Test
    public void testGetAPIRevisions()
            throws APIManagementException, APIPersistenceException, ArtifactSynchronizerException {
        ImportExportAPI importExportAPI = Mockito.mock(ImportExportAPI.class);
        ArtifactSaver artifactSaver = Mockito.mock(ArtifactSaver.class);
        APIProviderImplWrapper apiProvider =
                new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, importExportAPI, gatewayArtifactsMgtDAO,
                        artifactSaver);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0",
                "63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        API api = new API(apiId);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);
        String apiPath = "/apimgt/applicationdata/provider/admin/PizzaShackAPI/1.0.0/api";

        APIRevision apiRevision = new APIRevision();
        apiRevision.setApiUUID("63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        apiRevision.setDescription("test description revision 1");
        Mockito.when(apimgtDAO.getRevisionCountByAPI(Mockito.anyString())).thenReturn(0);
        Mockito.when(apimgtDAO.getMostRecentRevisionId(Mockito.anyString())).thenReturn(0);
        Mockito.when(APIUtil.getAPIIdentifierFromUUID(Mockito.anyString())).thenReturn(apiId);
        Mockito.when(APIUtil.getAPIPath(apiId)).thenReturn(apiPath);
        Mockito.when(APIUtil.getTenantConfig(Mockito.anyString())).thenReturn(new JSONObject());
        Mockito.when(apimgtDAO.getAPITypeFromUUID(Mockito.anyString())).thenReturn(APIConstants.API_TYPE_HTTP);
        PowerMockito.when(apiPersistenceInstance.addAPIRevision(any(Organization.class), Mockito.anyString(), Mockito.anyInt()))
                .thenReturn("b55e0fc3-9829-4432-b99e-02056dc91838");
        try {
            apiProvider.addAPIRevision(apiRevision, superTenantDomain);
            apiProvider.getAPIRevisions("63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        } catch (Exception e) {
            Assert.fail(e.getMessage());
        }
    }



    /**
     * This method tests restoring an API Revision to Working Copy
     *
     * @throws APIManagementException
     */
    @Test
    public void testRestoreAPIRevision() throws APIManagementException, APIPersistenceException {
        ImportExportAPI importExportAPI = Mockito.mock(ImportExportAPI.class);
        ArtifactSaver artifactSaver = Mockito.mock(ArtifactSaver.class);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0",
                "63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        APIIdentifier revisionedApiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0",
                "b55e0fc3-9829-4432-b99e-02056dc91838");
        API api = new API(apiId);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);
        String apiPath = "/apimgt/applicationdata/provider/admin/PizzaShackAPI/1.0.0/api";

        Set<URITemplate> uriTemplates = new HashSet<URITemplate>();

        URITemplate uriTemplate1 = new URITemplate();
        uriTemplate1.setHTTPVerb("POST");
        uriTemplate1.setAuthType("Application");
        uriTemplate1.setUriTemplate("/add");
        uriTemplate1.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate1);

        List<APIResource> productResources = new ArrayList<>();

        API revisionedApi = new API(revisionedApiId);
        revisionedApi.setRevisionedApiId("63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        revisionedApi.setRevision(true);
        revisionedApi.setUriTemplates(uriTemplates);

        APIRevision apiRevision = new APIRevision();
        apiRevision.setApiUUID("63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        apiRevision.setDescription("test description revision 1");

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO,
                importExportAPI, gatewayArtifactsMgtDAO, artifactSaver) {
            @Override
            public API getAPIbyUUID(String uuid, String org) {
                return revisionedApi;
            }

            @Override
            public List<APIResource> getUsedProductResources(String uuid) {
                return productResources;
            }
        };

        Mockito.when(apimgtDAO.getRevisionCountByAPI(Mockito.anyString())).thenReturn(0);
        Mockito.when(apimgtDAO.getMostRecentRevisionId(Mockito.anyString())).thenReturn(0);
        Mockito.when(APIUtil.getAPIIdentifierFromUUID(Mockito.anyString())).thenReturn(apiId);
        Mockito.when(APIUtil.getAPIPath(apiId)).thenReturn(apiPath);
        Mockito.when(APIUtil.getTenantConfig(Mockito.anyString())).thenReturn(new JSONObject());
        Mockito.when(apimgtDAO.getAPITypeFromUUID(Mockito.anyString())).thenReturn(APIConstants.API_TYPE_HTTP);
        PowerMockito.when(apiPersistenceInstance.addAPIRevision(any(Organization.class), Mockito.anyString(), Mockito.anyInt()))
                .thenReturn("b55e0fc3-9829-4432-b99e-02056dc91838");
        try {
            apiProvider.addAPIRevision(apiRevision, superTenantDomain);
        } catch (Exception e) {
            Assert.fail(e.getMessage());
        }
        Mockito.when(apimgtDAO.getRevisionByRevisionUUID(Mockito.anyString())).thenReturn(apiRevision);
        Mockito.when(apimgtDAO.getAPIOperationMappingsReferencedByAPIID(Mockito.anyInt())).thenReturn(new HashMap<>());
        PowerMockito.mockStatic(MCPUtils.class);
        PowerMockito.doNothing().when(MCPUtils.class);
        MCPUtils.validateMCPResources(Mockito.anyString(), Mockito.anyString(), Mockito.anySet());
        PowerMockito.doNothing().when(apiPersistenceInstance).restoreAPIRevision(any(Organization.class),
                Mockito.anyString(), Mockito.anyString(), Mockito.anyInt());
        try {
            apiProvider.restoreAPIRevision("63e1e37e-a5b8-4be6-86a5-d6ae0749f131",
                    "b55e0fc3-9829-4432-b99e-02056dc91838", superTenantDomain);
        } catch (Exception e) {
            Assert.fail(e.getMessage());
        }
    }

    private static final String RESTORE_API_UUID = "63e1e37e-a5b8-4be6-86a5-d6ae0749f131";
    private static final String RESTORE_REVISION_UUID = "b55e0fc3-9829-4432-b99e-02056dc91838";

    /**
     * Creates a provider whose restore reaches the scope cleanup, with the given Key Managers configured for the
     * tenant and the given local scopes attached to the API before the restore.
     */
    private APIProviderImplWrapper prepareRestoreWithScopes(Set<String> scopesBeforeRestore,
                                                           Map<String, KeyManager> keyManagers) throws Exception {

        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0", RESTORE_API_UUID);
        API revisionedApi = new API(new APIIdentifier("admin", "PizzaShackAPI", "1.0.0", RESTORE_REVISION_UUID));
        revisionedApi.setUriTemplates(new HashSet<>());
        APIRevision apiRevision = new APIRevision();
        apiRevision.setApiUUID(RESTORE_API_UUID);
        apiRevision.setRevisionUUID(RESTORE_REVISION_UUID);
        apiRevision.setId(1);

        Mockito.when(APIUtil.getAPIIdentifierFromUUID(RESTORE_API_UUID)).thenReturn(apiId);
        Mockito.when(APIUtil.getTenantId(Mockito.anyString())).thenReturn(-1234);
        Mockito.when(APIUtil.getTenantDomainFromTenantId(-1234)).thenReturn(superTenantDomain);
        Mockito.when(apimgtDAO.getRevisionByRevisionUUID(RESTORE_REVISION_UUID)).thenReturn(apiRevision);
        Mockito.when(apimgtDAO.getAllLocalScopeKeysForAPI(RESTORE_API_UUID, -1234)).thenReturn(scopesBeforeRestore);
        PowerMockito.mockStatic(MCPUtils.class);

        Map<String, KeyManagerDto> keyManagerDtos = new LinkedHashMap<>();
        for (Map.Entry<String, KeyManager> entry : keyManagers.entrySet()) {
            KeyManagerDto keyManagerDto = new KeyManagerDto();
            keyManagerDto.setName(entry.getKey());
            keyManagerDto.setKeyManager(entry.getValue());
            keyManagerDtos.put(entry.getKey(), keyManagerDto);
        }
        PowerMockito.when(KeyManagerHolder.getGlobalAndTenantKeyManagers(superTenantDomain)).thenReturn(keyManagerDtos);

        return new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO) {
            @Override
            public API getAPIbyUUID(String uuid, String org) {
                return revisionedApi;
            }

            @Override
            public List<APIResource> getUsedProductResources(String uuid) {
                return new ArrayList<>();
            }
        };
    }

    /**
     * A local scope which nothing uses after the restore is removed from every Key Manager that has it, audited and
     * announced to the gateways. A scope which is still used is left untouched.
     */
    @Test
    public void testRestoreAPIRevisionRemovesUnusedLocalScope() throws Exception {
        Set<String> scopesBeforeRestore = new HashSet<>();
        scopesBeforeRestore.add("unused_scope");
        scopesBeforeRestore.add("used_scope");
        KeyManager residentKeyManager = Mockito.mock(KeyManager.class);
        Map<String, KeyManager> keyManagers = new LinkedHashMap<>();
        keyManagers.put("Resident Key Manager", residentKeyManager);
        APIProviderImplWrapper apiProvider = prepareRestoreWithScopes(scopesBeforeRestore, keyManagers);
        Mockito.when(scopesDAO.deleteScopeIfUnused("unused_scope", -1234)).thenReturn(true);
        Mockito.when(scopesDAO.deleteScopeIfUnused("used_scope", -1234)).thenReturn(false);
        Mockito.when(residentKeyManager.isScopeExists("unused_scope")).thenReturn(true);

        apiProvider.restoreAPIRevision(RESTORE_API_UUID, RESTORE_REVISION_UUID, superTenantDomain);

        // The scopes are captured before the restore rewrites the resources, and released only after it
        InOrder inOrder = Mockito.inOrder(apimgtDAO, scopesDAO);
        inOrder.verify(apimgtDAO).getAllLocalScopeKeysForAPI(RESTORE_API_UUID, -1234);
        inOrder.verify(apimgtDAO).restoreAPIRevision(Mockito.any(APIRevision.class), Mockito.eq(superTenantDomain));
        inOrder.verify(scopesDAO, Mockito.atLeastOnce()).deleteScopeIfUnused(Mockito.anyString(), Mockito.eq(-1234));

        Mockito.verify(residentKeyManager).deleteScope("unused_scope");
        Mockito.verify(residentKeyManager, Mockito.never()).isScopeExists("used_scope");
        Mockito.verify(residentKeyManager, Mockito.never()).deleteScope("used_scope");
        Mockito.verify(scopesDAO, Mockito.never()).addScopes(Mockito.anySet(), Mockito.anyInt());
        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.logAuditMessage(Mockito.eq(APIConstants.AuditLogConstants.SCOPE), Mockito.eq("unused_scope"),
                Mockito.eq(APIConstants.AuditLogConstants.DELETED), Mockito.any());
        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.sendNotification(Mockito.any(ScopeEvent.class), Mockito.eq(APIConstants.NotifierType.SCOPES.name()));
    }

    /**
     * A Key Manager which fails does not stop the removal from the other Key Managers, does not put the scope back
     * and does not fail the restore.
     */
    @Test
    public void testRestoreAPIRevisionContinuesWhenAKeyManagerFails() throws Exception {
        Set<String> scopesBeforeRestore = new HashSet<>();
        scopesBeforeRestore.add("unused_scope");
        KeyManager unreachableKeyManager = Mockito.mock(KeyManager.class);
        KeyManager residentKeyManager = Mockito.mock(KeyManager.class);
        Map<String, KeyManager> keyManagers = new LinkedHashMap<>();
        keyManagers.put("UnreachableKM", unreachableKeyManager);
        keyManagers.put("Resident Key Manager", residentKeyManager);
        APIProviderImplWrapper apiProvider = prepareRestoreWithScopes(scopesBeforeRestore, keyManagers);
        Mockito.when(scopesDAO.deleteScopeIfUnused("unused_scope", -1234)).thenReturn(true);
        // The Key Manager client throws unchecked exceptions when the Key Manager cannot be reached
        Mockito.when(unreachableKeyManager.isScopeExists("unused_scope"))
                .thenThrow(new RuntimeException("Connection refused"));
        Mockito.when(residentKeyManager.isScopeExists("unused_scope")).thenReturn(true);

        apiProvider.restoreAPIRevision(RESTORE_API_UUID, RESTORE_REVISION_UUID, superTenantDomain);

        Mockito.verify(unreachableKeyManager, Mockito.never()).deleteScope(Mockito.anyString());
        Mockito.verify(residentKeyManager).deleteScope("unused_scope");
        Mockito.verify(scopesDAO, Mockito.never()).addScopes(Mockito.anySet(), Mockito.anyInt());
        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.sendNotification(Mockito.any(ScopeEvent.class), Mockito.eq(APIConstants.NotifierType.SCOPES.name()));
    }

    /**
     * A Key Manager which does not have the scope (for example, one which rejected its name) is skipped instead of
     * being asked to delete it.
     */
    @Test
    public void testRestoreAPIRevisionSkipsKeyManagerWithoutScope() throws Exception {
        Set<String> scopesBeforeRestore = new HashSet<>();
        scopesBeforeRestore.add("unused_scope");
        KeyManager residentKeyManager = Mockito.mock(KeyManager.class);
        Map<String, KeyManager> keyManagers = new LinkedHashMap<>();
        keyManagers.put("Resident Key Manager", residentKeyManager);
        APIProviderImplWrapper apiProvider = prepareRestoreWithScopes(scopesBeforeRestore, keyManagers);
        Mockito.when(scopesDAO.deleteScopeIfUnused("unused_scope", -1234)).thenReturn(true);
        Mockito.when(residentKeyManager.isScopeExists("unused_scope")).thenReturn(false);

        apiProvider.restoreAPIRevision(RESTORE_API_UUID, RESTORE_REVISION_UUID, superTenantDomain);

        Mockito.verify(residentKeyManager, Mockito.never()).deleteScope(Mockito.anyString());
        PowerMockito.verifyStatic(APIUtil.class, Mockito.times(1));
        APIUtil.sendNotification(Mockito.any(ScopeEvent.class), Mockito.eq(APIConstants.NotifierType.SCOPES.name()));
    }

    /**
     * Nothing is released when the restore itself fails.
     */
    @Test
    public void testRestoreAPIRevisionFailureReleasesNothing() throws Exception {
        Set<String> scopesBeforeRestore = new HashSet<>();
        scopesBeforeRestore.add("unused_scope");
        KeyManager residentKeyManager = Mockito.mock(KeyManager.class);
        Map<String, KeyManager> keyManagers = new LinkedHashMap<>();
        keyManagers.put("Resident Key Manager", residentKeyManager);
        APIProviderImplWrapper apiProvider = prepareRestoreWithScopes(scopesBeforeRestore, keyManagers);
        PowerMockito.doThrow(new APIPersistenceException("registry failure")).when(apiPersistenceInstance)
                .restoreAPIRevision(any(Organization.class), Mockito.anyString(), Mockito.anyString(),
                        Mockito.anyInt());

        try {
            apiProvider.restoreAPIRevision(RESTORE_API_UUID, RESTORE_REVISION_UUID, superTenantDomain);
            Assert.fail("Restore should fail when the registry artifacts cannot be restored");
        } catch (APIManagementException e) {
            // expected
        }

        Mockito.verify(scopesDAO, Mockito.never()).deleteScopeIfUnused(Mockito.anyString(), Mockito.anyInt());
        Mockito.verify(residentKeyManager, Mockito.never()).deleteScope(Mockito.anyString());
    }

    /**
     * This method tests deleting an API Revision
     *
     * @throws APIManagementException
     */
    @Test
    public void testDeleteAPIRevision() throws APIManagementException, APIPersistenceException {
        ImportExportAPI importExportAPI = Mockito.mock(ImportExportAPI.class);
        ArtifactSaver artifactSaver = Mockito.mock(ArtifactSaver.class);
        APIProviderImplWrapper apiProvider =
                new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, importExportAPI, gatewayArtifactsMgtDAO,
                        artifactSaver);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0",
                "63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        API api = new API(apiId);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);
        String apiPath = "/apimgt/applicationdata/provider/admin/PizzaShackAPI/1.0.0/api";

        APIRevision apiRevision = new APIRevision();
        apiRevision.setApiUUID("63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        apiRevision.setDescription("test description revision 1");
        Mockito.when(apimgtDAO.getRevisionCountByAPI(Mockito.anyString())).thenReturn(0);
        Mockito.when(apimgtDAO.getMostRecentRevisionId(Mockito.anyString())).thenReturn(0);
        Mockito.when(APIUtil.getAPIIdentifierFromUUID(Mockito.anyString())).thenReturn(apiId);
        Mockito.when(APIUtil.getAPIPath(apiId)).thenReturn(apiPath);
        Mockito.when(APIUtil.getTenantConfig(Mockito.anyString())).thenReturn(new JSONObject());
        Mockito.when(apimgtDAO.getAPITypeFromUUID(Mockito.anyString())).thenReturn(APIConstants.API_TYPE_HTTP);
        PowerMockito.when(apiPersistenceInstance.addAPIRevision(any(Organization.class), Mockito.anyString(), Mockito.anyInt()))
                .thenReturn("b55e0fc3-9829-4432-b99e-02056dc91838");
        try {
            apiProvider.addAPIRevision(apiRevision, superTenantDomain);
        } catch (Exception e) {
            Assert.fail(e.getMessage());
        }
        Mockito.when(apimgtDAO.getRevisionByRevisionUUID(Mockito.anyString())).thenReturn(apiRevision);
        PowerMockito.doNothing().when(apiPersistenceInstance)
                .deleteAPIRevision(any(Organization.class), Mockito.anyString(), Mockito.anyString(), Mockito.anyInt());
        try {
            apiProvider.deleteAPIRevision("63e1e37e-a5b8-4be6-86a5-d6ae0749f131",
                    "b55e0fc3-9829-4432-b99e-02056dc91838", superTenantDomain);
        } catch (Exception e) {
            Assert.fail(e.getMessage());
        }
    }

    @Test
    public void testChangeLifeCycleStatusOfAPIProduct() throws APIManagementException, FaultGatewaysException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        String provider = "admin";
        PrivilegedCarbonContext carbonContext = Mockito.mock(PrivilegedCarbonContext.class);
        PowerMockito.when(PrivilegedCarbonContext.getThreadLocalCarbonContext()).thenReturn(carbonContext);

        PowerMockito.doNothing().when(carbonContext).setUsername(Mockito.anyString());
        PowerMockito.doNothing().when(carbonContext).setTenantDomain(Mockito.anyString(), Mockito.anyBoolean());

        APIProduct product = createMockAPIProduct(provider);
        Mockito.when(apimgtDAO.getAPIProductId(product.getId())).thenReturn(1);

        WorkflowDTO workflowDTO = Mockito.mock(WorkflowDTO.class);
        Mockito.when(workflowDTO.getStatus()).thenReturn(WorkflowStatus.CREATED);
        Mockito.when(apimgtDAO.retrieveWorkflowFromInternalReference(Integer.toString(1),
                WorkflowConstants.WF_TYPE_AM_API_PRODUCT_STATE)).thenReturn(workflowDTO);

        APIStateChangeResponse response = apiProvider.changeLifeCycleStatus("carbon.super",
                new ApiTypeWrapper(product), "Publish", null);
        Assert.assertNotNull(response);
    }

    @Test
    public void testChangeLifeCycleStatusStoresChecklistInStateChangeWorkflow() throws Exception {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API api = new API(new APIIdentifier("admin", "PizzaShackAPI", "2.0.0", apiUUID));
        api.setUuid(apiUUID);
        api.setContext("/pizzashack");
        api.setStatus(APIConstants.CREATED);
        Mockito.when(apimgtDAO.getAPIID(apiUUID)).thenReturn(1);
        WorkflowExecutor apiStateWFExecutor =
                mockPendingStateChangeWorkflow(WorkflowConstants.WF_TYPE_AM_API_STATE, 1);

        Map<String, Boolean> checklist = new HashMap<>();
        checklist.put(APIConstants.RESUBSCRIBE_CHECK_LIST_ITEM, true);
        checklist.put(APIConstants.DEPRECATE_CHECK_LIST_ITEM, false);
        apiProvider.changeLifeCycleStatus(superTenantDomain, new ApiTypeWrapper(api), "Publish", checklist);

        Object storedChecklist = getChecklistStoredInWorkflow(apiStateWFExecutor);
        Assert.assertNotNull("Checklist must be stored with the state change workflow", storedChecklist);
        Assert.assertEquals(checklist, new JSONParser().parse((String) storedChecklist));
    }

    @Test
    public void testChangeLifeCycleStatusOfAPIProductStoresChecklistInStateChangeWorkflow() throws Exception {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        APIProduct product = createMockAPIProduct("admin");
        Mockito.when(apimgtDAO.getAPIProductId(product.getId())).thenReturn(1);
        WorkflowExecutor productStateWFExecutor =
                mockPendingStateChangeWorkflow(WorkflowConstants.WF_TYPE_AM_API_PRODUCT_STATE, 1);

        Map<String, Boolean> checklist = new HashMap<>();
        checklist.put(APIConstants.RESUBSCRIBE_CHECK_LIST_ITEM_API_PRODUCT, true);
        checklist.put(APIConstants.DEPRECATE_CHECK_LIST_ITEM_API_PRODUCT, true);
        apiProvider.changeLifeCycleStatus(superTenantDomain, new ApiTypeWrapper(product), "Publish", checklist);

        Object storedChecklist = getChecklistStoredInWorkflow(productStateWFExecutor);
        Assert.assertNotNull("Checklist must be stored with the state change workflow", storedChecklist);
        Assert.assertEquals(checklist, new JSONParser().parse((String) storedChecklist));
    }

    @Test
    public void testChangeLifeCycleStatusWithoutChecklistDoesNotStoreChecklistInWorkflow() throws Exception {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        APIProduct product = createMockAPIProduct("admin");
        Mockito.when(apimgtDAO.getAPIProductId(product.getId())).thenReturn(1);
        WorkflowExecutor productStateWFExecutor =
                mockPendingStateChangeWorkflow(WorkflowConstants.WF_TYPE_AM_API_PRODUCT_STATE, 1);

        apiProvider.changeLifeCycleStatus(superTenantDomain, new ApiTypeWrapper(product), "Publish", null);

        Assert.assertNull(getChecklistStoredInWorkflow(productStateWFExecutor));
    }

    @Test
    public void testApiPolicyListingWhenMediationPoliciesExists() throws APIManagementException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0",
                "63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        API api = new API(apiId);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);

        Set<URITemplate> uriTemplates = new HashSet<URITemplate>();

        URITemplate uriTemplate1 = new URITemplate();
        uriTemplate1.setHTTPVerb("POST");
        uriTemplate1.setAuthType("Application");
        uriTemplate1.setUriTemplate("/add");
        uriTemplate1.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate1);

        URITemplate uriTemplate2 = new URITemplate();
        uriTemplate2.setHTTPVerb("PUT");
        uriTemplate2.setAuthType("Application");
        uriTemplate2.setUriTemplate("/update");
        uriTemplate2.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate2);

        api.setUriTemplates(uriTemplates);
        api.setInSequence("test-sequence");
        api.setOutSequence("test-sequence");
        api.setFaultSequence("test-sequence");

        Mockito.when(apiProvider.getAPISpecificOperationPolicyByPolicyName(api.getInSequence(),
                APIConstants.DEFAULT_POLICY_VERSION, api.getUuid(), null, superTenantDomain, false)).thenReturn(null);
        Mockito.when(apiProvider.getAPISpecificOperationPolicyByPolicyName(api.getOutSequence(),
                APIConstants.DEFAULT_POLICY_VERSION, api.getUuid(), null, superTenantDomain, false)).thenReturn(null);
        Mockito.when(apiProvider.getAPISpecificOperationPolicyByPolicyName(api.getFaultSequence(),
                APIConstants.DEFAULT_POLICY_VERSION, api.getUuid(), null, superTenantDomain, false)).thenReturn(null);

        PowerMockito.when(APIUtil.isSequenceDefined(Mockito.anyString())).thenReturn(true);
        apiProvider.loadMediationPoliciesFromMigratedAPIToAPI(api, superTenantDomain);

        Assert.assertNotNull(api.getApiPolicies());
        Assert.assertEquals(api.getApiPolicies().size(), 3);
        Assert.assertEquals(api.getApiPolicies().get(0).getPolicyName(), "test-sequence");
    }

    @Test
    public void testApiPolicyListingWhenMediationPoliciesExistsAndPolicyAlreadyMigrated() throws APIManagementException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0",
                "63e1e37e-a5b8-4be6-86a5-d6ae0749f131");
        API api = new API(apiId);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);

        Set<URITemplate> uriTemplates = new HashSet<URITemplate>();

        URITemplate uriTemplate1 = new URITemplate();
        uriTemplate1.setHTTPVerb("POST");
        uriTemplate1.setAuthType("Application");
        uriTemplate1.setUriTemplate("/add");
        uriTemplate1.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate1);

        URITemplate uriTemplate2 = new URITemplate();
        uriTemplate2.setHTTPVerb("PUT");
        uriTemplate2.setAuthType("Application");
        uriTemplate2.setUriTemplate("/update");
        uriTemplate2.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate2);

        api.setUriTemplates(uriTemplates);
        api.setInSequence("in-sequence");
        api.setOutSequence("out-sequence");
        api.setFaultSequence("fault-sequence");

        String policyId = "11111";
        OperationPolicyData policyData = new OperationPolicyData();
        policyData.setPolicyId(policyId);

        Mockito.when(apiProvider.getAPISpecificOperationPolicyByPolicyName(api.getInSequence(),
                APIConstants.DEFAULT_POLICY_VERSION, api.getUuid(), null, superTenantDomain, false)).thenReturn(policyData);
        Mockito.when(apiProvider.getAPISpecificOperationPolicyByPolicyName(api.getOutSequence(),
                APIConstants.DEFAULT_POLICY_VERSION, api.getUuid(), null, superTenantDomain, false)).thenReturn(null);
        Mockito.when(apiProvider.getAPISpecificOperationPolicyByPolicyName(api.getFaultSequence(),
                APIConstants.DEFAULT_POLICY_VERSION, api.getUuid(), null, superTenantDomain, false)).thenReturn(policyData);

        PowerMockito.when(APIUtil.isSequenceDefined(Mockito.anyString())).thenReturn(true);
        apiProvider.loadMediationPoliciesFromMigratedAPIToAPI(api, superTenantDomain);


        for (OperationPolicy policy : api.getApiPolicies()) {
            if (APIConstants.OPERATION_SEQUENCE_TYPE_REQUEST.equals(policy.getDirection())) {
                Assert.assertEquals(policy.getPolicyId(), policyId);
            }
            if (APIConstants.OPERATION_SEQUENCE_TYPE_RESPONSE.equals(policy.getDirection())) {
                Assert.assertNull(policy.getPolicyId());
            }
            if (APIConstants.OPERATION_SEQUENCE_TYPE_FAULT.equals(policy.getDirection())) {
                Assert.assertEquals(policy.getPolicyId(), policyId);
            }
        }
    }

    @Test
    public void testMigrationOfMediationPoliciesToAPIPolicies()
            throws APIManagementException, MediationPolicyPersistenceException {

        String apiuuid = "63e1e37e-a5b8-4be6-86a5-d6ae0749f131";
        List<MediationInfo> localPolicies = new ArrayList<>();
        MediationInfo mediationInfo = new MediationInfo();
        mediationInfo.setId("1");
        mediationInfo.setName("in-policy");
        mediationInfo.setType(APIConstants.API_CUSTOM_SEQUENCE_TYPE_IN);
        localPolicies.add(mediationInfo);

        org.wso2.carbon.apimgt.persistence.dto.Mediation mediationPolicy
                = new org.wso2.carbon.apimgt.persistence.dto.Mediation();
        mediationPolicy.setId("1");
        mediationPolicy.setName("in-policy");
        mediationPolicy.setConfig("<sequence/>");
        mediationPolicy.setType(APIConstants.API_CUSTOM_SEQUENCE_TYPE_IN);

        OperationPolicyData policyData = new OperationPolicyData();
        policyData.setPolicyId("11111");
        OperationPolicySpecification policySpecification = new OperationPolicySpecification();
        policySpecification.setCategory(OperationPolicySpecification.PolicyCategory.Mediation);
        policySpecification.setName("in-policy");
        policySpecification.setDisplayName("in-policy");
        policySpecification.setDescription("This is a mediation policy migrated to an operation policy.");
        policyData.setSpecification(policySpecification);

        PowerMockito.when(apiPersistenceInstance.getAllMediationPolicies(any(Organization.class), any(String.class))).thenReturn(localPolicies);
        PowerMockito.when(apiPersistenceInstance.getMediationPolicy(any(Organization.class), any(String.class), any(String.class))).thenReturn(mediationPolicy);

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0", apiuuid);
        API api = new API(apiId);
        api.setContext("/test");
        api.setUuid(apiuuid);
        api.setStatus(APIConstants.CREATED);
        Set<URITemplate> uriTemplates = new HashSet<URITemplate>();

        OperationPolicy appliedPolicy = new OperationPolicy();
        appliedPolicy.setPolicyName("in-policy");
        appliedPolicy.setOrder(1);
        appliedPolicy.setDirection(APIConstants.OPERATION_SEQUENCE_TYPE_REQUEST);

        List<OperationPolicy> policyList = new ArrayList<>();
        policyList.add(APIProviderImpl.cloneOperationPolicy(appliedPolicy));

        URITemplate uriTemplate1 = new URITemplate();
        uriTemplate1.setHTTPVerb("POST");
        uriTemplate1.setAuthType("Application");
        uriTemplate1.setUriTemplate("/add");
        uriTemplate1.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate1);

        URITemplate uriTemplate2 = new URITemplate();
        uriTemplate2.setHTTPVerb("PUT");
        uriTemplate2.setAuthType("Application");
        uriTemplate2.setUriTemplate("/update");
        uriTemplate2.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate2);

        api.setUriTemplates(uriTemplates);
        api.setInSequence("in-policy");
        api.setApiPolicies(policyList);

        PowerMockito.when(APIUtil.isSequenceDefined(api.getInSequence())).thenReturn(true);

        Mockito.when(apiProvider.getAPISpecificOperationPolicyByPolicyName("in-policy",
                APIConstants.DEFAULT_POLICY_VERSION, api.getUuid(), null, superTenantDomain, false)).thenReturn(null);
        PowerMockito.when(APIUtil.getPolicyDataForMediationFlow(api, APIConstants.OPERATION_SEQUENCE_TYPE_REQUEST,
                superTenantDomain)).thenReturn(policyData);
        Mockito.when(apiProvider.addAPISpecificOperationPolicy(apiuuid, policyData, superTenantDomain)).thenReturn("11111");

        apiProvider.migrateMediationPoliciesOfAPI(api, superTenantDomain, false);

        for (OperationPolicy policy : api.getApiPolicies()) {
            if (APIConstants.OPERATION_SEQUENCE_TYPE_REQUEST.equals(policy.getDirection())) {
                Assert.assertEquals(policy.getPolicyId(), "11111");
            } else {
                Assert.fail("should not contain other paths for api policies");
            }
        }
        Assert.assertNull(api.getInSequence());
        Assert.assertNull(api.getInSequenceMediation());
    }


    @Test
    public void testMigrationOfMediationPoliciesToAPIPoliciesIfPoliciesAlreadyMigrated()
            throws APIManagementException, MediationPolicyPersistenceException {

        String apiuuid = "63e1e37e-a5b8-4be6-86a5-d6ae0749f131";
        List<MediationInfo> localPolicies = new ArrayList<>();
        MediationInfo mediationInfo = new MediationInfo();
        mediationInfo.setId("1");
        mediationInfo.setName("in-policy");
        mediationInfo.setType(APIConstants.API_CUSTOM_SEQUENCE_TYPE_IN);
        localPolicies.add(mediationInfo);

        org.wso2.carbon.apimgt.persistence.dto.Mediation mediationPolicy
                = new org.wso2.carbon.apimgt.persistence.dto.Mediation();
        mediationPolicy.setId("1");
        mediationPolicy.setName("in-policy");
        mediationPolicy.setConfig("<sequence/>");
        mediationPolicy.setType(APIConstants.API_CUSTOM_SEQUENCE_TYPE_IN);

        OperationPolicyData policyData = new OperationPolicyData();
        policyData.setPolicyId("11111");

        PowerMockito.when(apiPersistenceInstance.getAllMediationPolicies(any(Organization.class), any(String.class))).thenReturn(localPolicies);
        PowerMockito.when(apiPersistenceInstance.getMediationPolicy(any(Organization.class), any(String.class), any(String.class))).thenReturn(mediationPolicy);

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        APIIdentifier apiId = new APIIdentifier("admin", "PizzaShackAPI", "1.0.0", apiuuid);
        API api = new API(apiId);
        api.setUuid(apiuuid);
        api.setContext("/test");
        api.setStatus(APIConstants.CREATED);
        Set<URITemplate> uriTemplates = new HashSet<URITemplate>();

        OperationPolicy appliedPolicy = new OperationPolicy();
        appliedPolicy.setPolicyName("in-policy");
        appliedPolicy.setOrder(1);
        appliedPolicy.setDirection(APIConstants.OPERATION_SEQUENCE_TYPE_REQUEST);

        List<OperationPolicy> policyList = new ArrayList<>();
        policyList.add(APIProviderImpl.cloneOperationPolicy(appliedPolicy));

        URITemplate uriTemplate1 = new URITemplate();
        uriTemplate1.setHTTPVerb("POST");
        uriTemplate1.setAuthType("Application");
        uriTemplate1.setUriTemplate("/add");
        uriTemplate1.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate1);

        URITemplate uriTemplate2 = new URITemplate();
        uriTemplate2.setHTTPVerb("PUT");
        uriTemplate2.setAuthType("Application");
        uriTemplate2.setUriTemplate("/update");
        uriTemplate2.setThrottlingTier("Gold");
        uriTemplates.add(uriTemplate2);

        api.setUriTemplates(uriTemplates);
        api.setInSequence("in-policy");
        api.setApiPolicies(policyList);

        PowerMockito.when(APIUtil.isSequenceDefined(api.getInSequence())).thenReturn(true);

        Mockito.when(apiProvider.getAPISpecificOperationPolicyByPolicyName("in-policy",
                APIConstants.DEFAULT_POLICY_VERSION, api.getUuid(), null, superTenantDomain, false)).thenReturn(policyData);

        apiProvider.migrateMediationPoliciesOfAPI(api, superTenantDomain, false);

        for (OperationPolicy policy : api.getApiPolicies()) {
            if (APIConstants.OPERATION_SEQUENCE_TYPE_REQUEST.equals(policy.getDirection())) {
                Assert.assertEquals(policy.getPolicyId(), "11111");
            } else {
                Assert.fail("Should not contain other paths for API policies");
            }
        }

        Assert.assertNull(api.getInSequence());
        Assert.assertNull(api.getInSequenceMediation());
    }

    @Test
    public void testSearchPaginatedAPIsByFQDNWithCorrectInputs() throws APIManagementException, APIPersistenceException {

        int apiCount = 10;
        int totalApiCount = apiCount + 5;

        String[] returnRoles = {
                "Internal/subscriber",
                "Internal/publisher",
                "admin"
        };
        Map<String, Object> returnProperties = new HashMap<>();
        returnProperties.put("isAdmin", true);
        returnProperties.put("skipRoles", null);

        Mockito.when(APIUtil.getTenantAdminUserName(Mockito.anyString())).thenReturn("admin");
        Mockito.when(APIUtil.getFilteredUserRoles(Mockito.anyString())).thenReturn(returnRoles);
        Mockito.when(APIUtil.getUserProperties(Mockito.anyString())).thenReturn(returnProperties);

        PublisherAPISearchResult returnSearchAPIs = new PublisherAPISearchResult();
        List<PublisherAPIInfo> list = createMockPublisherAPIInfoList(apiCount);
        returnSearchAPIs.setPublisherAPIInfoList(list);
        returnSearchAPIs.setReturnedAPIsCount(apiCount);
        returnSearchAPIs.setTotalAPIsCount(totalApiCount);

        Mockito.when(apiPersistenceInstance.searchAPIsForPublisher(
                Mockito.any(Organization.class),
                Mockito.anyString(),
                Mockito.anyInt(),
                Mockito.anyInt(),
                Mockito.any(UserContext.class))).thenReturn(returnSearchAPIs);

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);

        APISearchResult response = apiProvider.searchPaginatedAPIsByFQDN("https://abc.test.com",
                "carbon.super", 1 , 6);

        Assert.assertNotNull(response);
        Assert.assertEquals(response.getApiCount(), totalApiCount);
        Assert.assertEquals(response.getApis().size(), apiCount);
    }

    @Test
    public void testSearchPaginatedAPIsByFQDNWhenSearchResultIsNull() throws APIManagementException, APIPersistenceException {

        String[] returnRoles = {
                "Internal/subscriber",
                "Internal/publisher",
                "admin"
        };
        Map<String, Object> returnProperties = new HashMap<>();
        returnProperties.put("isAdmin", true);
        returnProperties.put("skipRoles", null);

        Mockito.when(APIUtil.getTenantAdminUserName(Mockito.anyString())).thenReturn("admin");
        Mockito.when(APIUtil.getFilteredUserRoles(Mockito.anyString())).thenReturn(returnRoles);
        Mockito.when(APIUtil.getUserProperties(Mockito.anyString())).thenReturn(returnProperties);

        Mockito.when(apiPersistenceInstance.searchAPIsForPublisher(
                Mockito.any(Organization.class),
                Mockito.anyString(),
                Mockito.anyInt(),
                Mockito.anyInt(),
                Mockito.any(UserContext.class))).thenReturn(null);

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);

        APISearchResult response = apiProvider.searchPaginatedAPIsByFQDN("https://abc.test.com",
                "carbon.super", 1 , 6);

        Assert.assertNotNull(response);
        Assert.assertEquals(response.getApiCount(), 0);
        Assert.assertEquals(response.getApis().size(), 0);
    }

    @Test(expected = APIManagementException.class)
    public void testSearchPaginatedAPIsByFQDNWhenEndpointIsInvalid() throws APIManagementException, APIPersistenceException {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        APISearchResult response = apiProvider.searchPaginatedAPIsByFQDN("this is invalid url",
                "carbon.super", 1 , 6);
    }

    @Test
    public void testDeriveApiSecurityFromHubPoliciesForHeaderApiKeyPolicy() throws Exception {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API api = new API(new APIIdentifier("admin", "SampleAPI", "1.0.0"));
        api.setGatewayType(APIConstants.WSO2_API_PLATFORM_GATEWAY);

        List<OperationPolicy> hubPolicies = new ArrayList<>();
        hubPolicies.add(createApiKeyAuthPolicy("header", "X-API-Key"));
        api.setHubPolicies(hubPolicies);

        invokeDeriveApiSecurityFromHubPolicies(apiProvider, api);

        assertEquals(APIConstants.API_SECURITY_API_KEY, api.getApiSecurity());
        assertEquals("X-API-Key", api.getApiKeyHeader());
    }

    @Test
    public void testDeriveApiSecurityFromHubPoliciesForQueryApiKeyPolicy() throws Exception {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API api = new API(new APIIdentifier("admin", "SampleAPI", "1.0.0"));
        api.setGatewayType(APIConstants.WSO2_API_PLATFORM_GATEWAY);

        List<OperationPolicy> hubPolicies = new ArrayList<>();
        hubPolicies.add(createApiKeyAuthPolicy("query", "api_key"));
        api.setHubPolicies(hubPolicies);

        invokeDeriveApiSecurityFromHubPolicies(apiProvider, api);

        assertEquals(APIConstants.API_SECURITY_API_KEY, api.getApiSecurity());
        assertNull(api.getApiKeyHeader());
    }

    @Test
    public void testDeriveApiSecurityFromHubPoliciesDefaultsApiKeyHeaderForHeaderPolicyWithoutKey() throws Exception {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API api = new API(new APIIdentifier("admin", "SampleAPI", "1.0.0"));
        api.setGatewayType(APIConstants.WSO2_API_PLATFORM_GATEWAY);

        List<OperationPolicy> hubPolicies = new ArrayList<>();
        hubPolicies.add(createApiKeyAuthPolicy("header", null));
        api.setHubPolicies(hubPolicies);

        invokeDeriveApiSecurityFromHubPolicies(apiProvider, api);

        assertEquals(APIConstants.API_SECURITY_API_KEY, api.getApiSecurity());
        assertEquals(APIConstants.API_KEY_HEADER_DEFAULT, api.getApiKeyHeader());
    }

    @Test
    public void testDeriveApiSecurityFromHubPoliciesIgnoresInvalidApiKeyHeader() throws Exception {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API api = new API(new APIIdentifier("admin", "SampleAPI", "1.0.0"));
        api.setGatewayType(APIConstants.WSO2_API_PLATFORM_GATEWAY);

        List<OperationPolicy> hubPolicies = new ArrayList<>();
        hubPolicies.add(createApiKeyAuthPolicy("header", "X API Key"));
        api.setHubPolicies(hubPolicies);

        invokeDeriveApiSecurityFromHubPolicies(apiProvider, api);

        assertEquals(APIConstants.API_SECURITY_API_KEY, api.getApiSecurity());
        assertEquals(APIConstants.API_KEY_HEADER_DEFAULT, api.getApiKeyHeader());
    }

    // Certificate with wildcard SAN *.example.com and exact SANs api1.hello.com, api2.hello.com
    private static final String CERT_WITH_DNS_SANS =
            "MIIDdTCCAl2gAwIBAgIUQmUApCllap+dKaaXsTk7dR0gDsQwDQYJKoZIhvcNAQELBQAwLDEbMBkG" +
            "A1UEAwwSc2ltcGxlLmV4YW1wbGUuY29tMQ0wCwYDVQQKDARUZXN0MB4XDTI2MDYwNTA1NTcxMloX" +
            "DTM2MDYwMjA1NTcxMlowLDEbMBkGA1UEAwwSc2ltcGxlLmV4YW1wbGUuY29tMQ0wCwYDVQQKDARU" +
            "ZXN0MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA8ur/uoiIoZ8yW4D0FZOAwaPmH8sk" +
            "MZje4vW3ILxkLtgD8PjjiA4XQihrYuxrMBBS5Jlna8EmEjnP4ygg1mZ2AfHFQCMwJ4RlInxKEfr3" +
            "ElFLLpPtBzFYjrlUzA7ZRxWrX9upeDOrsTytIxAvpdPbWrUsFKcYL3tq1GB4hE6GICs9VCkBTF58" +
            "9loYZ3bH6T6epijAP0vRrSMIMD1CZrrvFilV0W6IohY56CF84mQWn3JqZbj2/FqkpMJ/VO0bJ6fK" +
            "sup6nn0GqY7DNG6MglrvS+pkturYAXA26f5uh34YEuRnAzAdVLFtogJYrUWgk4yVB+7b0H4FEGTF" +
            "DKQlBvErJQIDAQABo4GOMIGLMB0GA1UdDgQWBBTAXsL6ojyS6e42f69OIXTOzKt0ijAfBgNVHSME" +
            "GDAWgBTAXsL6ojyS6e42f69OIXTOzKt0ijAPBgNVHRMBAf8EBTADAQH/MDgGA1UdEQQxMC+CDSou" +
            "ZXhhbXBsZS5jb22CDmFwaTEuaGVsbG8uY29tgg5hcGkyLmhlbGxvLmNvbTANBgkqhkiG9w0BAQsF" +
            "AAOCAQEATjPCm++GvSkY5IoBeZqAN3pIpjtZqTGj+tAHy2X+veRpUda9PEajV1kKpfB34ZoOcHrS" +
            "Gb5y5VYojaAZotOZp+2ilmLqujfT2Q8+XQ0EHjpEPzuDq9koUeSJPY0w8m/TToldd1MtdDWXk0V9" +
            "vdV41Gi/+VyOajdOtzdGKbEciJsq5sd5gyFRBxjo5gSPqqJi+L09Ig3g+c6faUJ/JI5e2Fbv53cc" +
            "rBTc2XgsY2eKQLbIcgiEu/LjXyZ1mUvFv7LyzXRnWj3+w+ek3EPiRggQcbBPOHuPGaNrTzkwLIll" +
            "chF2eAlffVjpWA3NzL/Q5tRXTFitbBozfHGl7nzN8QxtKQ==";

    // Certificate with no SANs, CN=backend.example.com
    private static final String CERT_CN_ONLY =
            "MIIDOzCCAiOgAwIBAgIUFB8gC/GSC04yMpVppR2GSbQuEd8wDQYJKoZIhvcNAQELBQAwLTEcMBoG" +
            "A1UEAwwTYmFja2VuZC5leGFtcGxlLmNvbTENMAsGA1UECgwEVGVzdDAeFw0yNjA2MDUwNTU3MjBa" +
            "Fw0zNjA2MDIwNTU3MjBaMC0xHDAaBgNVBAMME2JhY2tlbmQuZXhhbXBsZS5jb20xDTALBgNVBAoM" +
            "BFRlc3QwggEiMA0GCSqGSIb3DQEBAQUAA4IBDwAwggEKAoIBAQCjfoX3PHePUrDlEQ78szKEhw8l" +
            "8PHk1JgNPm/u1CtNz+JT/8zrfBw/+xZWCeNZ2fxgVN1wnl0h4LJogmSsQwYQe7naURxhomwQ+6Y" +
            "rOXpCUSUYVvAI0ZsKUzDWFmssvo7QQ3lGpCC/nvjGtUBoE9Gjwbv45SYbzCWmCl1yRs4RxUMd5UC" +
            "WF9GmrhiWnfAYpu825NEiT/yVlQBuHu/KoL7054WewQjsAX86HdNFS0r35wXp/qdk5pqauD0Jnff" +
            "f8PZf/asrBoMA3Lx0bIlHX2KfgAN+PyXzDksK/y2CqiDdA0h5x/+FBSuh9d0rlK/v3nfPzF7VYfr" +
            "xbLfkuRSf+ZY1AgMBAAGjUzBRMB0GA1UdDgQWBBTDJjRTndFSqtc0ydL5tdDexBqe4zAfBgNVHSME" +
            "GDAWgBTDJjRTndFSqtc0ydL5tdDexBqe4zAPBgNVHRMBAf8EBTADAQH/MA0GCSqGSIb3DQEBCwUA" +
            "A4IBAQCJAX2GciKCBtq8turwKXPxFuzlwwq44aqXMzQ2SxbQ/Z9hoLlpyGgQXeCQsL1KT4XWAvqf" +
            "DrDuN+HyX6lnLfjnx/pU5z62fOg54UbpX++8Qz0/buYbMzh/BlvqW8B1HQ2OhUVaj1FMTCF984Rs" +
            "AQgu1iP2xtatHbdVzjt7KmLot9CQzxTIIo0z75MqcqM+0az8VW+e2TDAEtzfSay3rh5X+YBJipk5" +
            "V2+DWlF7yc8U3QSF/1rRmbefnIdfzaAoFkH6G5u8TUjYE/Tt3cSQiylPlhUiIwPgG1XyaVu9i2YM" +
            "gv+Kp/g3ROxKCpqMv98hRw6MhzITCI5WUsd4dSfv5atg";

    @Test
    public void testSearchPaginatedAPIsByCertificateWithSANs()
            throws APIManagementException, APIPersistenceException {
        int apiCount = 5;
        int totalApiCount = 8;

        String[] returnRoles = {"Internal/publisher", "admin"};
        Map<String, Object> returnProperties = new HashMap<>();
        returnProperties.put("isAdmin", true);
        returnProperties.put("skipRoles", null);

        Mockito.when(APIUtil.getTenantAdminUserName(Mockito.anyString())).thenReturn("admin");
        Mockito.when(APIUtil.getFilteredUserRoles(Mockito.anyString())).thenReturn(returnRoles);
        Mockito.when(APIUtil.getUserProperties(Mockito.anyString())).thenReturn(returnProperties);

        PublisherAPISearchResult returnSearchAPIs = new PublisherAPISearchResult();
        returnSearchAPIs.setPublisherAPIInfoList(createMockPublisherAPIInfoList(apiCount));
        returnSearchAPIs.setReturnedAPIsCount(apiCount);
        returnSearchAPIs.setTotalAPIsCount(totalApiCount);

        ArgumentCaptor<String> queryCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.when(apiPersistenceInstance.searchAPIsForPublisher(
                Mockito.any(Organization.class),
                queryCaptor.capture(),
                Mockito.anyInt(),
                Mockito.anyInt(),
                Mockito.any(UserContext.class))).thenReturn(returnSearchAPIs);

        CertificateMetadataDTO certDTO = new CertificateMetadataDTO();
        certDTO.setCertificate(CERT_WITH_DNS_SANS);
        certDTO.setEndpoint("https://simple.example.com/api");

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        APISearchResult response = apiProvider.searchPaginatedAPIsByCertificate(certDTO, "carbon.super", 0, 10);

        Assert.assertNotNull(response);
        Assert.assertEquals(totalApiCount, response.getApiCount());
        Assert.assertEquals(apiCount, response.getApis().size());

        String capturedQuery = queryCaptor.getValue();
        Assert.assertTrue("Query must contain .example.com term from wildcard SAN",
                capturedQuery.contains(".example.com"));
        Assert.assertTrue("Query must contain api1.hello.com term from exact SAN",
                capturedQuery.contains("api1.hello.com"));
        Assert.assertTrue("Query must contain api2.hello.com term from exact SAN",
                capturedQuery.contains("api2.hello.com"));
    }

    @Test
    public void testSearchPaginatedAPIsByCertificateWhenSolrReturnsNull()
            throws APIManagementException, APIPersistenceException {
        String[] returnRoles = {"admin"};
        Map<String, Object> returnProperties = new HashMap<>();
        returnProperties.put("isAdmin", true);
        returnProperties.put("skipRoles", null);

        Mockito.when(APIUtil.getTenantAdminUserName(Mockito.anyString())).thenReturn("admin");
        Mockito.when(APIUtil.getFilteredUserRoles(Mockito.anyString())).thenReturn(returnRoles);
        Mockito.when(APIUtil.getUserProperties(Mockito.anyString())).thenReturn(returnProperties);

        Mockito.when(apiPersistenceInstance.searchAPIsForPublisher(
                Mockito.any(Organization.class),
                Mockito.anyString(),
                Mockito.anyInt(),
                Mockito.anyInt(),
                Mockito.any(UserContext.class))).thenReturn(null);

        CertificateMetadataDTO certDTO = new CertificateMetadataDTO();
        certDTO.setCertificate(CERT_WITH_DNS_SANS);
        certDTO.setEndpoint("https://simple.example.com/api");

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        APISearchResult response = apiProvider.searchPaginatedAPIsByCertificate(certDTO, "carbon.super", 0, 10);

        Assert.assertNotNull(response);
        Assert.assertEquals(0, response.getApiCount());
        Assert.assertTrue(response.getApis().isEmpty());
    }

    @Test
    public void testSearchPaginatedAPIsByCertificateUsesEndpointFallbackWhenNoCertContent()
            throws APIManagementException, APIPersistenceException {
        String[] returnRoles = {"admin"};
        Map<String, Object> returnProperties = new HashMap<>();
        returnProperties.put("isAdmin", true);
        returnProperties.put("skipRoles", null);

        Mockito.when(APIUtil.getTenantAdminUserName(Mockito.anyString())).thenReturn("admin");
        Mockito.when(APIUtil.getFilteredUserRoles(Mockito.anyString())).thenReturn(returnRoles);
        Mockito.when(APIUtil.getUserProperties(Mockito.anyString())).thenReturn(returnProperties);

        PublisherAPISearchResult returnSearchAPIs = new PublisherAPISearchResult();
        returnSearchAPIs.setPublisherAPIInfoList(createMockPublisherAPIInfoList(2));
        returnSearchAPIs.setReturnedAPIsCount(2);
        returnSearchAPIs.setTotalAPIsCount(2);

        ArgumentCaptor<String> queryCaptor = ArgumentCaptor.forClass(String.class);
        Mockito.when(apiPersistenceInstance.searchAPIsForPublisher(
                Mockito.any(Organization.class),
                queryCaptor.capture(),
                Mockito.anyInt(),
                Mockito.anyInt(),
                Mockito.any(UserContext.class))).thenReturn(returnSearchAPIs);

        CertificateMetadataDTO certDTO = new CertificateMetadataDTO();
        certDTO.setCertificate(CERT_CN_ONLY); // cert with CN=backend.example.com, no SANs
        certDTO.setEndpoint("https://backend.example.com/api");

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        APISearchResult response = apiProvider.searchPaginatedAPIsByCertificate(certDTO, "carbon.super", 0, 10);

        Assert.assertNotNull(response);
        Assert.assertEquals(2, response.getApiCount());
        String capturedQuery = queryCaptor.getValue();
        Assert.assertTrue("Query must contain backend.example.com from the stored endpoint / CN",
                capturedQuery.contains("backend.example.com"));
    }

    private List<PublisherAPIInfo> createMockPublisherAPIInfoList(int num) {
        List<PublisherAPIInfo> list = new ArrayList<>();
        for(int i = 0; i < num; i++) {
            PublisherAPIInfo publisherAPIInfo = new PublisherAPIInfo();
            publisherAPIInfo.setId(String.valueOf(i));
            publisherAPIInfo.setApiName("api" + i);
            publisherAPIInfo.setContext("/test" + i);
            publisherAPIInfo.setVersion("v1");
            publisherAPIInfo.setProviderName("admin");
            list.add(publisherAPIInfo);
        }
        return list;
    }

    private void invokeDeriveApiSecurityFromHubPolicies(APIProviderImpl apiProvider, API api) throws Exception {
        Method method = APIProviderImpl.class.getDeclaredMethod("deriveApiSecurityFromHubPolicies", API.class);
        method.setAccessible(true);
        method.invoke(apiProvider, api);
    }

    private OperationPolicy createApiKeyAuthPolicy(String in, String key) {
        OperationPolicy policy = new OperationPolicy();
        policy.setPolicyName("api-key-auth");
        Map<String, Object> params = new HashMap<>();
        if (in != null) {
            params.put("in", in);
        }
        if (key != null) {
            params.put("key", key);
        }
        policy.setParameters(params);
        return policy;
    }

    @Test
    public void testGetRemovedProductResourcesWhenResourceIsUnchanged() throws APIManagementException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API existingAPI = createAPIWithResources(true, "GET:/hello", "POST:/hello");

        List<APIResource> removedResources = apiProvider
                .getRemovedProductResources(createURITemplates("GET:/hello", "POST:/hello"), existingAPI);

        Assert.assertTrue("An unchanged product used resource was reported as removed: " + removedResources,
                removedResources.isEmpty());
    }

    /**
     * Resource paths of an API are case-sensitive, therefore changing only the letter case of a resource path
     * removes the original resource. This has to be reported when the resource is used by one or more API Products,
     * otherwise the product to resource mapping of the API Product is left dangling.
     */
    @Test
    public void testGetRemovedProductResourcesWhenResourcePathLetterCaseChanged() throws APIManagementException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API existingAPI = createAPIWithResources(true, "GET:/hello");

        List<APIResource> removedResources = apiProvider
                .getRemovedProductResources(createURITemplates("GET:/Hello"), existingAPI);

        Assert.assertEquals("A letter case only change of a product used resource path was not detected as a "
                + "removed resource", 1, removedResources.size());
        Assert.assertEquals(new APIResource("GET", "/hello"), removedResources.get(0));
    }

    /**
     * Path parameter names are part of the URL template stored against the API Product, hence a letter case change
     * of a path parameter has to be treated the same way as any other resource path change.
     */
    @Test
    public void testGetRemovedProductResourcesWhenPathParameterLetterCaseChanged() throws APIManagementException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API existingAPI = createAPIWithResources(true, "GET:/pizza/{orderId}");

        List<APIResource> removedResources = apiProvider
                .getRemovedProductResources(createURITemplates("GET:/pizza/{orderid}"), existingAPI);

        Assert.assertEquals("A letter case only change of a path parameter was not detected as a removed resource",
                1, removedResources.size());
        Assert.assertEquals(new APIResource("GET", "/pizza/{orderId}"), removedResources.get(0));
    }

    /**
     * HTTP verbs are persisted in upper case and are written to the API definition in lower case, therefore the verb
     * comparison has to stay case-insensitive.
     */
    @Test
    public void testGetRemovedProductResourcesWhenHttpVerbLetterCaseChanged() throws APIManagementException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API existingAPI = createAPIWithResources(true, "GET:/hello");

        List<APIResource> removedResources = apiProvider
                .getRemovedProductResources(createURITemplates("get:/hello"), existingAPI);

        Assert.assertTrue("A product used resource was reported as removed for an HTTP verb letter case difference: "
                + removedResources, removedResources.isEmpty());
    }

    @Test
    public void testGetRemovedProductResourcesWhenNonProductResourcePathLetterCaseChanged()
            throws APIManagementException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API existingAPI = createAPIWithResources(false, "GET:/hello");

        List<APIResource> removedResources = apiProvider
                .getRemovedProductResources(createURITemplates("GET:/Hello"), existingAPI);

        Assert.assertTrue("A resource which is not used by any API Product was reported as removed: "
                + removedResources, removedResources.isEmpty());
    }

    @Test
    public void testGetRemovedProductResourcesWhenResourcePathChanged() throws APIManagementException {

        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        API existingAPI = createAPIWithResources(true, "GET:/v1/hello");

        List<APIResource> removedResources = apiProvider
                .getRemovedProductResources(createURITemplates("GET:/v3/hello"), existingAPI);

        Assert.assertEquals("A removed product used resource was not detected", 1, removedResources.size());
        Assert.assertEquals(new APIResource("GET", "/v1/hello"), removedResources.get(0));
    }

    private API createAPIWithResources(boolean usedByProducts, String... verbAndPaths) {
        API api = new API(new APIIdentifier("admin", "PizzaShackAPI", "1.0.0"));
        api.setUuid(apiUUID);
        api.setUriTemplates(createURITemplates(usedByProducts, verbAndPaths));
        return api;
    }

    private Set<URITemplate> createURITemplates(String... verbAndPaths) {
        return createURITemplates(false, verbAndPaths);
    }

    private Set<URITemplate> createURITemplates(boolean usedByProducts, String... verbAndPaths) {
        Set<URITemplate> uriTemplates = new HashSet<>();
        for (String verbAndPath : verbAndPaths) {
            uriTemplates.add(createURITemplate(verbAndPath, usedByProducts));
        }
        return uriTemplates;
    }

    private URITemplate createURITemplate(String verbAndPath, boolean usedByProducts) {
        String[] verbAndPathParts = verbAndPath.split(":", 2);
        URITemplate uriTemplate = new URITemplate();
        uriTemplate.setHTTPVerb(verbAndPathParts[0]);
        uriTemplate.setUriTemplate(verbAndPathParts[1]);
        uriTemplate.setResourceURI(verbAndPathParts[1]);
        if (usedByProducts) {
            uriTemplate.addUsedByProduct(new APIProductIdentifier("admin", "PizzaShackProduct", "1.0.0"));
        }
        return uriTemplate;
    }

    @Test
    public void testGenerateApiKey_APIProductCrossTenantRejected() throws Exception {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        APIInfo apiInfo = new APIInfo.Builder()
                .id("victim-product-uuid").name("VictimProduct").version("1.0.0")
                .context("/victim-product/1.0.0").apiType(APIConstants.API_PRODUCT)
                .organization("victim.example").build();
        Mockito.when(apimgtDAO.getAPIInfoByUUID("victim-product-uuid", null)).thenReturn(apiInfo);
        Mockito.when(apiPersistenceInstance.getPublisherAPIProduct(
                Mockito.argThat(org -> "attacker.example".equals(org.getName())), Mockito.eq("victim-product-uuid"))).thenReturn(null);
        try {
            apiProvider.generateApiKey("victim-product-uuid", "attacker.example");
            Assert.fail("Expected APIMgtResourceNotFoundException for cross-tenant API Product key generation");
        } catch (APIMgtResourceNotFoundException e) {
            // Registry-scoped lookup found nothing in attacker's org — cross-tenant rejected
        }
    }

    @Test
    public void testGenerateApiKey_APIProductSameOrgAllowed() throws Exception {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        APIInfo apiInfo = new APIInfo.Builder()
                .id("own-product-uuid").name("OwnProduct").version("1.0.0")
                .context("/own-product/1.0.0").apiType(APIConstants.API_PRODUCT)
                .organization("victim.example").build();
        Mockito.when(apimgtDAO.getAPIInfoByUUID("own-product-uuid", null)).thenReturn(apiInfo);
        Mockito.when(apiPersistenceInstance.getPublisherAPIProduct(
                Mockito.any(Organization.class), Mockito.eq("own-product-uuid")))
                .thenThrow(new APIPersistenceException("test"));
        try {
            apiProvider.generateApiKey("own-product-uuid", "victim.example");
        } catch (APIMgtResourceNotFoundException e) {
            Assert.fail("Same-org API Product key generation was incorrectly rejected by org check");
        } catch (Exception e) {
            // Downstream of org check — org check passed correctly
        }
    }

    private static final String VALID_LLM_PROVIDER_NAME = "OpenAI";
    private static final String VALID_LLM_PROVIDER_API_VERSION = "2.0.0";
    private static final String VALID_LLM_PROVIDER_ID = "valid-llm-provider-id";
    private static final String OTHER_LLM_PROVIDER_ID = "other-llm-provider-id";
    private static final String INVALID_LLM_PROVIDER_ID = "invalid-llm-provider-id";

    private void mockLLMProviders() throws APIManagementException {

        Mockito.when(apimgtDAO.getLLMProvider(Mockito.anyString(), Mockito.anyString(), Mockito.anyString()))
                .thenReturn(null);
        Mockito.when(apimgtDAO.getLLMProvider(Mockito.anyString(), Mockito.anyString())).thenReturn(null);
        Mockito.when(apimgtDAO.getLLMProvider(superTenantDomain, VALID_LLM_PROVIDER_NAME,
                VALID_LLM_PROVIDER_API_VERSION)).thenReturn(new LLMProvider());
        Mockito.when(apimgtDAO.getLLMProvider(superTenantDomain, VALID_LLM_PROVIDER_ID)).thenReturn(new LLMProvider());
        Mockito.when(apimgtDAO.getLLMProvider(superTenantDomain, OTHER_LLM_PROVIDER_ID)).thenReturn(new LLMProvider());
    }

    private AIConfiguration createAIConfiguration(String llmProviderName, String llmProviderApiVersion,
                                                  String llmProviderId) {

        AIConfiguration aiConfiguration = new AIConfiguration();
        aiConfiguration.setLlmProviderName(llmProviderName);
        aiConfiguration.setLlmProviderApiVersion(llmProviderApiVersion);
        aiConfiguration.setLlmProviderId(llmProviderId);
        return aiConfiguration;
    }

    private API createAIAPI(String apiName, AIConfiguration aiConfiguration) {

        API api = new API(new APIIdentifier("admin", apiName, "1.0.0"));
        api.setContext("/" + apiName.toLowerCase());
        api.setOrganization(superTenantDomain);
        api.setSubtype(APIConstants.API_SUBTYPE_AI_API);
        api.setAiConfiguration(aiConfiguration);
        return api;
    }

    private void assertAddAIAPIRejected(API api, String expectedDescription) throws Exception {

        mockLLMProviders();
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        try {
            apiProvider.addAPI(api);
            Assert.fail("AI API with invalid AI configuration should not be added");
        } catch (APIManagementException e) {
            Assert.assertEquals(ExceptionCodes.INVALID_AI_API_CONFIGURATION.getErrorCode(),
                    e.getErrorHandler().getErrorCode());
            Assert.assertEquals(400, e.getErrorHandler().getHttpStatusCode());
            Assert.assertEquals(String.format(ExceptionCodes.INVALID_AI_API_CONFIGURATION.getErrorDescription(),
                    expectedDescription), e.getErrorHandler().getErrorDescription());
        }
        Mockito.verify(apiPersistenceInstance, Mockito.never())
                .addAPI(any(Organization.class), any(PublisherAPI.class));
        Mockito.verify(apimgtDAO, Mockito.never()).addAPI(any(API.class), Mockito.anyInt(), Mockito.anyString());
    }

    private void assertAIConfigurationAccepted(API api) throws Exception {

        mockLLMProviders();
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apiPersistenceInstance, apimgtDAO, scopesDAO);
        invokeValidateApiInfo(apiProvider, api);
    }

    private void invokeValidateApiInfo(APIProviderImpl apiProvider, API api) throws Exception {

        Method method = APIProviderImpl.class.getDeclaredMethod("validateApiInfo", API.class);
        method.setAccessible(true);
        method.invoke(apiProvider, api);
    }

    @Test
    public void testAddAIAPIWithInvalidLLMProviderNameAndApiVersion() throws Exception {

        assertAddAIAPIRejected(createAIAPI("InvalidProviderNameAPI",
                createAIConfiguration("OpenAIX", VALID_LLM_PROVIDER_API_VERSION, null)),
                "LLM provider with name 'OpenAIX' and API version '2.0.0' not found.");
        assertAddAIAPIRejected(createAIAPI("InvalidProviderApiVersionAPI",
                createAIConfiguration(VALID_LLM_PROVIDER_NAME, "9.9.9", null)),
                "LLM provider with name 'OpenAI' and API version '9.9.9' not found.");
    }

    @Test
    public void testAddAIAPIWithInvalidLLMProviderId() throws Exception {

        assertAddAIAPIRejected(createAIAPI("InvalidProviderIdAPI",
                createAIConfiguration(null, null, INVALID_LLM_PROVIDER_ID)),
                "LLM provider with ID 'invalid-llm-provider-id' not found.");
    }

    @Test
    public void testAddAIAPIWithInvalidLLMProviderNameAndInvalidLLMProviderId() throws Exception {

        assertAddAIAPIRejected(createAIAPI("InvalidProviderNameAndIdAPI",
                createAIConfiguration("OpenAIX", VALID_LLM_PROVIDER_API_VERSION, INVALID_LLM_PROVIDER_ID)),
                "LLM provider with name 'OpenAIX' and API version '2.0.0' not found, and LLM provider with ID "
                        + "'invalid-llm-provider-id' not found.");
    }

    @Test
    public void testAddAIAPIWithMissingLLMProviderDetails() throws Exception {

        assertAddAIAPIRejected(createAIAPI("MissingProviderDetailsAPI", new AIConfiguration()),
                "Either llmProviderName and llmProviderApiVersion, or llmProviderId must be provided.");
        assertAddAIAPIRejected(createAIAPI("MissingAIConfigurationAPI", null),
                "LLM provider details are missing.");
    }

    @Test
    public void testAddAIAPIWithIncompleteLLMProviderNameAndApiVersion() throws Exception {

        assertAddAIAPIRejected(createAIAPI("ProviderNameOnlyAPI",
                createAIConfiguration(VALID_LLM_PROVIDER_NAME, null, null)),
                "Both llmProviderName and llmProviderApiVersion must be provided.");
        assertAddAIAPIRejected(createAIAPI("ProviderApiVersionOnlyAPI",
                createAIConfiguration(null, VALID_LLM_PROVIDER_API_VERSION, null)),
                "Both llmProviderName and llmProviderApiVersion must be provided.");
    }

    @Test
    public void testValidateApiInfoWithValidLLMProviderNameAndApiVersion() throws Exception {

        assertAIConfigurationAccepted(createAIAPI("ValidProviderNameAPI",
                createAIConfiguration(VALID_LLM_PROVIDER_NAME, VALID_LLM_PROVIDER_API_VERSION, null)));
    }

    @Test
    public void testValidateApiInfoWithValidLLMProviderId() throws Exception {

        assertAIConfigurationAccepted(createAIAPI("ValidProviderIdAPI",
                createAIConfiguration(null, null, VALID_LLM_PROVIDER_ID)));
    }

    @Test
    public void testValidateApiInfoWithValidLLMProviderNameAndApiVersionAndDifferentLLMProviderId()
            throws Exception {

        // An imported API carries the LLM provider ID of the source environment, which differs from the local one
        assertAIConfigurationAccepted(createAIAPI("DifferentProviderIdAPI",
                createAIConfiguration(VALID_LLM_PROVIDER_NAME, VALID_LLM_PROVIDER_API_VERSION,
                        OTHER_LLM_PROVIDER_ID)));
        assertAIConfigurationAccepted(createAIAPI("UnknownProviderIdAPI",
                createAIConfiguration(VALID_LLM_PROVIDER_NAME, VALID_LLM_PROVIDER_API_VERSION,
                        INVALID_LLM_PROVIDER_ID)));
    }

    @Test
    public void testValidateApiInfoWithInvalidLLMProviderNameAndValidLLMProviderId() throws Exception {

        assertAIConfigurationAccepted(createAIAPI("ProviderIdFallbackAPI",
                createAIConfiguration("OpenAIX", VALID_LLM_PROVIDER_API_VERSION, VALID_LLM_PROVIDER_ID)));
        assertAIConfigurationAccepted(createAIAPI("ProviderNameOnlyWithIdAPI",
                createAIConfiguration(VALID_LLM_PROVIDER_NAME, null, VALID_LLM_PROVIDER_ID)));
    }

    @Test
    public void testValidateKeyManagerScopesListsKeyManagerScopesOnce() throws Exception {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        useKeyManagerForScopeValidation();
        Mockito.when(keyManager.getAllScopes()).thenReturn(Collections.singletonMap("other_scope", new Scope()));

        Whitebox.invokeMethod(apiProvider, "validateKeyManagerScopes",
                apiWithLocalScopes("scope1", "scope2", "scope3"), "carbon.super");

        Mockito.verify(keyManager, Mockito.times(3)).isScopeExists(Mockito.anyString());
        Mockito.verify(keyManager, Mockito.times(1)).getAllScopes();
    }

    @Test
    public void testValidateKeyManagerScopesRejectsScopeRegisteredInKeyManager() throws Exception {
        APIProviderImplWrapper apiProvider = new APIProviderImplWrapper(apimgtDAO, scopesDAO);
        useKeyManagerForScopeValidation();
        Mockito.when(keyManager.getAllScopes()).thenReturn(Collections.singletonMap("scope2", new Scope()));

        try {
            Whitebox.invokeMethod(apiProvider, "validateKeyManagerScopes",
                    apiWithLocalScopes("scope1", "scope2", "scope3"), "carbon.super");
            Assert.fail("Expected the scope registered in the Key Manager to be rejected");
        } catch (APIManagementException e) {
            Assert.assertEquals(ExceptionCodes.SCOPE_ALREADY_REGISTERED.getErrorCode(),
                    e.getErrorHandler().getErrorCode());
            Assert.assertTrue(e.getErrorHandler().getErrorDescription().contains("scope2"));
        }
        Mockito.verify(keyManager, Mockito.times(1)).getAllScopes();
    }

    private void useKeyManagerForScopeValidation() {
        PowerMockito.when(ApiMgtDAO.getInstance()).thenReturn(apimgtDAO);
        KeyManagerDto keyManagerDto = new KeyManagerDto();
        keyManagerDto.setName("default");
        keyManagerDto.setKeyManager(keyManager);
        PowerMockito.when(KeyManagerHolder.getGlobalAndTenantKeyManagers("carbon.super"))
                .thenReturn(Collections.singletonMap("default", keyManagerDto));
    }

    private API apiWithLocalScopes(String... scopeKeys) {
        API api = new API(new APIIdentifier("admin", "TestAPI", "1.0.0"));
        api.setUuid(UUID.randomUUID().toString());
        api.setOrganization("carbon.super");
        URITemplate uriTemplate = new URITemplate();
        for (String scopeKey : scopeKeys) {
            Scope scope = new Scope();
            scope.setKey(scopeKey);
            uriTemplate.setScopes(scope);
        }
        api.setUriTemplates(Collections.singleton(uriTemplate));
        return api;
    }
}
