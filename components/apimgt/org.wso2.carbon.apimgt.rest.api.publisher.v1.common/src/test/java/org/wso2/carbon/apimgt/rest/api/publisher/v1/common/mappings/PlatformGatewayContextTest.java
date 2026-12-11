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
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.powermock.api.mockito.PowerMockito;
import org.powermock.core.classloader.annotations.PrepareForTest;
import org.powermock.modules.junit4.PowerMockRunner;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.APIProvider;
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIDTO;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Tests the handling of the context of APIs owned by the API Platform gateway (issue 21228): the update path
 * ({@code resolveContextForUpdate}), the skip of the context template validation on the import create path, and
 * the guarantee that every other API keeps the existing behaviour. Names are synthetic.
 */
@RunWith(PowerMockRunner.class)
@PrepareForTest({APIUtil.class})
public class PlatformGatewayContextTest {

    private static final String GW = APIConstants.WSO2_API_PLATFORM_GATEWAY;
    private static final String PROVIDER = "admin";
    private static final String ORG = "carbon.super";
    private static final String NAME = "synctest-shop";
    private static final String MARKER = "reached-past-context-validation";

    private APIProvider apiProvider;

    @Before
    public void setUp() {

        PowerMockito.mockStatic(APIUtil.class);
        PowerMockito.when(APIUtil.replaceEmailDomainBack(ArgumentMatchers.anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        // same rule as the real helper: the gateway type is what the DAO stores unless it is the Synapse gateway
        PowerMockito.when(APIUtil.setGatewayVendorBeforeInsertion(ArgumentMatchers.any(), ArgumentMatchers.any()))
                .thenAnswer(invocation -> !APIConstants.WSO2_SYNAPSE_GATEWAY.equals(invocation.getArgument(1))
                        ? invocation.getArgument(1) : invocation.getArgument(0));
        apiProvider = Mockito.mock(APIProvider.class);
    }

    // ---------------------------------------------------------------- helpers

    private static API api(String name, String version, String gatewayType, String template, String org) {

        API api = new API(new APIIdentifier(PROVIDER, name, version));
        api.setGatewayType(gatewayType);
        api.setInitiatedFromGateway(true); // an API the gateway created and syncs
        api.setContextTemplate(template);
        api.setOrganization(org);
        return api;
    }

    private static APIDTO dto(String context, Boolean initiated, String gatewayType) {

        APIDTO dto = new APIDTO();
        dto.setName(NAME);
        dto.setVersion("v1");
        dto.setContext(context);
        dto.setInitiatedFromGateway(initiated);
        dto.setGatewayType(gatewayType);
        return dto;
    }

    /** Registers the versions of NAME that already exist in APIM. */
    private void existing(API... apis) throws APIManagementException {

        List<String> versions = new ArrayList<>();
        for (API existing : apis) {
            String version = existing.getId().getVersion();
            versions.add(version);
            String uuid = "uuid-" + version;
            Mockito.when(apiProvider.getUUIDFromIdentifier(
                    ArgumentMatchers.argThat(id -> id != null && version.equals(id.getVersion())),
                    ArgumentMatchers.eq(ORG))).thenReturn(uuid);
            Mockito.when(apiProvider.getAPIbyUUID(uuid, ORG)).thenReturn(existing);
        }
        Mockito.when(apiProvider.getApiVersionsMatchingApiNameAndOrganization(
                ArgumentMatchers.eq(NAME), ArgumentMatchers.anyString(), ArgumentMatchers.eq(ORG)))
                .thenReturn(versions);
    }

    private void duplicateContext(String... templates) throws APIManagementException {

        List<String> held = Arrays.asList(templates);
        Mockito.when(apiProvider.isDuplicateContextTemplateMatchingOrganizationAndGatewayVendor(
                ArgumentMatchers.anyString(), ArgumentMatchers.anyString(), ArgumentMatchers.eq(GW)))
                .thenAnswer(invocation -> held.contains((String) invocation.getArgument(0)));
    }

    // ------------------------------------------------- resolveContextForUpdate

    @Test
    public void updateKeepsStoredTemplateUnlessEveryConditionHolds() throws Exception {

        API stored = api(NAME, "v1", GW, "/x/{version}", ORG);
        Object[][] rows = {
                // flag, initiated, dto gateway type, stored gateway type, incoming context
                {false, true, GW, GW, "/new"},        // normal PUT /apis/{id}: flag never set
                {true, false, GW, GW, "/new"},        // not initiated from the gateway
                {true, null, GW, GW, "/new"},         // initiatedFromGateway absent
                {true, true, "Synapse", GW, "/new"},  // other gateway type in the body
                {true, true, null, GW, "/new"},       // no gateway type in the body
                {true, true, GW, "Synapse", "/new"},  // stored API is not a gateway API
                {true, true, GW, null, "/new"},       // stored API has no gateway type
                {true, true, GW, GW, null},           // blank incoming context
                {true, true, GW, GW, "  "},
        };
        for (Object[] row : rows) {
            stored.setGatewayType((String) row[3]);
            APIDTO dto = dto((String) row[4], (Boolean) row[1], (String) row[2]);
            Assert.assertEquals("row " + Arrays.toString(row), "/x/{version}",
                    PublisherCommonUtils.resolveContextForUpdate(stored, dto, apiProvider, (Boolean) row[0]));
        }
        Mockito.verify(apiProvider, Mockito.never()).isDuplicateContextTemplateMatchingOrganizationAndGatewayVendor(
                ArgumentMatchers.anyString(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
    }

    @Test
    public void updateKeepsContextOfAnAPICreatedInThePublisherEvenIfTheImportClaimsGatewayOwnership()
            throws Exception {

        // An API Platform gateway API created top-down (initiatedFromGateway false) is not governed by the
        // gateway, so an import that claims ownership must not change its context.
        API stored = api(NAME, "v1", GW, "/x", ORG);
        stored.setInitiatedFromGateway(false);
        Assert.assertEquals("/x", PublisherCommonUtils.resolveContextForUpdate(stored, dto("/other", true, GW),
                apiProvider, true));
        Mockito.verify(apiProvider, Mockito.never()).isDuplicateContextTemplateMatchingOrganizationAndGatewayVendor(
                ArgumentMatchers.anyString(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
    }

    @Test
    public void updateHealsContextStoredWithVersionPlaceholderByEarlierSync() throws Exception {

        API stored = api(NAME, "v1", GW, "/x/{version}", ORG);
        duplicateContext("/x/{version}", "/x");
        Assert.assertEquals("/x", PublisherCommonUtils.resolveContextForUpdate(stored, dto("/x", true, GW),
                apiProvider, true));
        // same family: no duplicate check at all
        Mockito.verify(apiProvider, Mockito.never()).isDuplicateContextTemplateMatchingOrganizationAndGatewayVendor(
                ArgumentMatchers.anyString(), ArgumentMatchers.anyString(), ArgumentMatchers.anyString());
    }

    @Test
    public void updateAcceptsPlaceholderWhenStoredIsPlain() throws Exception {

        API stored = api(NAME, "v1", GW, "/x", ORG);
        Assert.assertEquals("/x/{version}", PublisherCommonUtils.resolveContextForUpdate(stored,
                dto("/x/{version}", true, GW), apiProvider, true));
    }

    @Test
    public void updateRoundTripFromThePublisherUiKeepsTheContext() throws Exception {

        API stored = api(NAME, "v1", GW, "/x/{version}", ORG);
        Assert.assertEquals("/x/{version}", PublisherCommonUtils.resolveContextForUpdate(stored,
                dto("/x/{version}", true, GW), apiProvider, true));
        Assert.assertEquals("/x/{version}", PublisherCommonUtils.resolveContextForUpdate(stored,
                dto("x/{version}/", true, GW), apiProvider, true));
    }

    @Test
    public void updateToNewContextIsAcceptedWhenFree() throws Exception {

        API stored = api(NAME, "v1", GW, "/old", ORG);
        existing(stored);
        duplicateContext();
        Assert.assertEquals("/new/v2", PublisherCommonUtils.resolveContextForUpdate(stored,
                dto("/new/v2", true, GW), apiProvider, true));
    }

    @Test
    public void duplicateCheckUsesTheVendorValueTheDatabaseStores() throws Exception {

        // the DAO stores the gateway type in GATEWAY_VENDOR for a non-Synapse gateway, whatever vendor the DTO has
        for (String vendor : new String[]{null, "wso2", "custom"}) {
            Mockito.clearInvocations(apiProvider);
            API stored = api(NAME, "v1", GW, "/old", ORG);
            stored.setGatewayVendor(vendor);
            existing(stored);
            PublisherCommonUtils.resolveContextForUpdate(stored, dto("/other", true, GW), apiProvider, true);
            Mockito.verify(apiProvider, Mockito.atLeastOnce())
                    .isDuplicateContextTemplateMatchingOrganizationAndGatewayVendor(
                            ArgumentMatchers.anyString(), ArgumentMatchers.eq(ORG), ArgumentMatchers.eq(GW));
            Mockito.verify(apiProvider, Mockito.never())
                    .isDuplicateContextTemplateMatchingOrganizationAndGatewayVendor(
                            ArgumentMatchers.anyString(), ArgumentMatchers.anyString(),
                            ArgumentMatchers.eq("wso2"));
        }
    }

    @Test
    public void aSiblingOnAnotherGatewayTypeDoesNotExemptTheContext() throws Exception {

        API stored = api(NAME, "v1", GW, "/old", ORG);
        API otherGatewayVersion = api(NAME, "v2", "Synapse", "/shared/{version}", ORG);
        existing(stored, otherGatewayVersion);
        duplicateContext("/shared");
        try {
            PublisherCommonUtils.resolveContextForUpdate(stored, dto("/shared", true, GW), apiProvider, true);
            Assert.fail("expected a conflict");
        } catch (APIManagementException e) {
            Assert.assertEquals(ExceptionCodes.API_CONTEXT_ALREADY_EXISTS.getErrorCode(),
                    e.getErrorHandler().getErrorCode());
        }
    }

    @Test
    public void updateToContextHeldByAnotherApiNameIsRejectedWithConflict() throws Exception {

        API stored = api(NAME, "v1", GW, "/old", ORG);
        existing(stored);
        // each of the three forms is checked: incoming, base, base + /{version}
        for (String held : new String[]{"/other", "/other/{version}"}) {
            duplicateContext(held);
            try {
                PublisherCommonUtils.resolveContextForUpdate(stored, dto("/other", true, GW), apiProvider, true);
                Assert.fail("expected a conflict for " + held);
            } catch (APIManagementException e) {
                Assert.assertEquals(ExceptionCodes.API_CONTEXT_ALREADY_EXISTS.getErrorCode(),
                        e.getErrorHandler().getErrorCode());
            }
        }
    }

    @Test
    public void updateToContextHeldOnlyByAnotherVersionOfTheSameNameIsAccepted() throws Exception {

        API stored = api(NAME, "v1", GW, "/old/{version}", ORG);
        API otherVersion = api(NAME, "v2", GW, "/shared/{version}", ORG);
        existing(stored, otherVersion);
        // the database holds the template without the trailing {version}: the sibling's row is /shared
        duplicateContext("/shared", "/shared/{version}");
        Assert.assertEquals("/shared", PublisherCommonUtils.resolveContextForUpdate(stored,
                dto("/shared", true, GW), apiProvider, true));
        Assert.assertEquals("/shared/{version}", PublisherCommonUtils.resolveContextForUpdate(stored,
                dto("/shared/{version}", true, GW), apiProvider, true));
    }

    @Test
    public void updateWithExplicitOrganizationRejectsAConflictForAStoredApiWithoutOrganization() throws Exception {

        API stored = api(NAME, "v1", GW, "/old", null);
        existing(stored);
        duplicateContext("/other");
        try {
            PublisherCommonUtils.resolveContextForUpdate(stored, dto("/other", true, GW), apiProvider, true, ORG);
            Assert.fail("expected a conflict");
        } catch (APIManagementException e) {
            Assert.assertEquals(ExceptionCodes.API_CONTEXT_ALREADY_EXISTS.getErrorCode(),
                    e.getErrorHandler().getErrorCode());
        }
    }

    @Test
    public void updateAddsTheTenantPrefixLikeCreateDoes() throws Exception {

        API stored = api(NAME, "v1", GW, "/t/wso2.com/x", "wso2.com");
        // the DTO carries the context without the prefix; it must not look like a change
        Assert.assertEquals("/t/wso2.com/x", PublisherCommonUtils.resolveContextForUpdate(stored,
                dto("/x", true, GW), apiProvider, true));
        Assert.assertEquals("/t/wso2.com/x", PublisherCommonUtils.resolveContextForUpdate(stored,
                dto("/t/wso2.com/x", true, GW), apiProvider, true));
    }

    // ------------------------------------------------- edge cases of the version lookup

    @Test
    public void updateToleratesAVersionListThatApimCannotResolve() throws Exception {

        API stored = api(NAME, "v1", GW, "/old", ORG);
        // null version list, a version without a uuid, a sibling without a template: none of them exempts the
        // context or breaks the check
        Mockito.when(apiProvider.getApiVersionsMatchingApiNameAndOrganization(ArgumentMatchers.eq(NAME),
                ArgumentMatchers.anyString(), ArgumentMatchers.eq(ORG))).thenReturn(null);
        duplicateContext();
        Assert.assertEquals("/new", PublisherCommonUtils.resolveContextForUpdate(stored, dto("/new", true, GW),
                apiProvider, true));

        Mockito.when(apiProvider.getApiVersionsMatchingApiNameAndOrganization(ArgumentMatchers.eq(NAME),
                ArgumentMatchers.anyString(), ArgumentMatchers.eq(ORG))).thenReturn(Arrays.asList("v7", "v8"));
        Mockito.when(apiProvider.getUUIDFromIdentifier(ArgumentMatchers.argThat(id -> id != null
                && "v8".equals(id.getVersion())), ArgumentMatchers.eq(ORG))).thenReturn("uuid-v8");
        Mockito.when(apiProvider.getAPIbyUUID("uuid-v8", ORG)).thenReturn(api(NAME, "v8", GW, null, ORG));
        Assert.assertEquals("/new", PublisherCommonUtils.resolveContextForUpdate(stored, dto("/new", true, GW),
                apiProvider, true));

        duplicateContext("/new");
        try {
            PublisherCommonUtils.resolveContextForUpdate(stored, dto("/new", true, GW), apiProvider, true);
            Assert.fail("a context held by another API must still be rejected");
        } catch (APIManagementException e) {
            Assert.assertEquals(ExceptionCodes.API_CONTEXT_ALREADY_EXISTS.getErrorCode(),
                    e.getErrorHandler().getErrorCode());
        }
    }

    @Test
    public void createSkipFallsBackToTheStrictCheckWhenAVersionCannotBeResolved() throws Exception {

        passThroughAfterContextValidation();
        // the name lists a version that APIM cannot load: the skip must not apply
        Mockito.when(apiProvider.getApiVersionsMatchingApiNameAndOrganization(ArgumentMatchers.eq(NAME),
                ArgumentMatchers.anyString(), ArgumentMatchers.eq(ORG))).thenReturn(Arrays.asList("v1"));
        Assert.assertEquals(STRICT_REJECTION, create(createWrapper(true, GW), true));
    }

    @Test
    public void createSkipIgnoresSiblingsWithoutATemplateWhenCheckingOtherApis() throws Exception {

        passThroughAfterContextValidation();
        existing(api(NAME, "v1", GW, null, ORG));
        duplicateContext("/shop");
        Assert.assertEquals(String.valueOf(ExceptionCodes.API_CONTEXT_ALREADY_EXISTS.getErrorCode()),
                create(createWrapper(true, GW), true));
    }

    @Test
    public void updateInATenantRejectsAContextHeldByAnotherApi() throws Exception {

        API stored = api(NAME, "v1", GW, "/t/wso2.com/old", "wso2.com");
        Mockito.when(apiProvider.getApiVersionsMatchingApiNameAndOrganization(ArgumentMatchers.eq(NAME),
                ArgumentMatchers.anyString(), ArgumentMatchers.eq("wso2.com"))).thenReturn(null);
        Mockito.when(apiProvider.isDuplicateContextTemplateMatchingOrganizationAndGatewayVendor(
                "/t/wso2.com/other", "wso2.com", GW)).thenReturn(true);
        try {
            PublisherCommonUtils.resolveContextForUpdate(stored, dto("/other", true, GW), apiProvider, true);
            Assert.fail("expected a conflict");
        } catch (APIManagementException e) {
            Assert.assertEquals(ExceptionCodes.API_CONTEXT_ALREADY_EXISTS.getErrorCode(),
                    e.getErrorHandler().getErrorCode());
        }
    }

    // ------------------------------------------------------ create path

    private APIDTOTypeWrapper createWrapper(Boolean initiated, String gatewayType) {

        APIDTO dto = dto("/shop", initiated, gatewayType);
        dto.setVisibility(APIDTO.VisibilityEnum.PUBLIC);
        dto.setAuthorizationHeader("Authorization");
        dto.setApiKeyHeader("apikey");
        dto.setVersion("v3");
        dto.setAccessControlRoles(null);
        dto.setAdditionalProperties(null);
        dto.setVisibleRoles(null);
        return new APIDTOTypeWrapper(dto);
    }

    /** Runs the create preparation; returns MARKER when it got past the context validation. */
    private String create(APIDTOTypeWrapper wrapper, Boolean flag) {

        try {
            if (flag == null) {
                PublisherCommonUtils.prepareToCreateAPIByDTO(wrapper, apiProvider, PROVIDER, ORG);
            } else {
                PublisherCommonUtils.prepareToCreateAPIByDTO(wrapper, apiProvider, PROVIDER, ORG, flag);
            }
        } catch (APIManagementException e) {
            if (MARKER.equals(e.getMessage())) {
                return MARKER;
            }
            return String.valueOf(e.getErrorHandler().getErrorCode());
        }
        return "no exception";
    }

    private void passThroughAfterContextValidation() throws APIManagementException {

        // first call after the context validation; lets the test observe that it was reached
        Mockito.when(apiProvider.getTiers()).thenThrow(new APIManagementException(MARKER));
    }

    private static final String STRICT_REJECTION =
            String.valueOf(ExceptionCodes.BLOCK_CONDITION_UNSUPPORTED_API_CONTEXT.getErrorCode());

    @Test
    public void createSkipsTheContextValidationOnlyForGatewayOwnedApisWithGatewayOnlyVersions() throws Exception {

        passThroughAfterContextValidation();
        existing(api(NAME, "v1", GW, "/shop", ORG), api(NAME, "v2", GW, "/shop/{version}", ORG));
        // isValidContext would reject (mock default is false): reaching the marker proves it was skipped
        Assert.assertEquals(MARKER, create(createWrapper(true, GW), true));
        Mockito.verify(apiProvider, Mockito.never()).isValidContext(ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    public void createSkipStillRejectsAContextHeldByAnotherApi() throws Exception {

        passThroughAfterContextValidation();
        existing(api(NAME, "v1", GW, "/other", ORG));
        duplicateContext("/shop"); // a different API name holds /shop
        Assert.assertEquals(String.valueOf(ExceptionCodes.API_CONTEXT_ALREADY_EXISTS.getErrorCode()),
                create(createWrapper(true, GW), true));
    }

    @Test
    public void createSkipAllowsAFreeContextAndOneUsedByTheSameApisVersions() throws Exception {

        passThroughAfterContextValidation();
        existing(api(NAME, "v1", GW, "/other", ORG));
        Assert.assertEquals("free context", MARKER, create(createWrapper(true, GW), true));

        existing(api(NAME, "v1", GW, "/shop/{version}", ORG));
        duplicateContext("/shop", "/shop/{version}"); // held, but by this API's own version
        Assert.assertEquals("own context", MARKER, create(createWrapper(true, GW), true));
    }

    @Test
    public void createSkipCoversTemplatesStoredByTheOldSync() throws Exception {

        passThroughAfterContextValidation();
        for (String stored : new String[]{"/shop", "/shop/{version}", "/shop/v1/{version}"}) {
            existing(api(NAME, "v1", GW, stored, ORG));
            Assert.assertEquals(stored, MARKER, create(createWrapper(true, GW), true));
        }
    }

    @Test
    public void createKeepsTheStrictCheckInEveryOtherCase() throws Exception {

        passThroughAfterContextValidation();
        API gatewayVersion = api(NAME, "v1", GW, "/shop", ORG);
        API plainVersion = api(NAME, "v1", "Regular", "/shop", ORG);
        API untypedVersion = api(NAME, "v1", null, "/shop", ORG);
        // existing versions, flag, initiatedFromGateway, gateway type
        Object[][] rows = {
                {new API[]{gatewayVersion}, false, true, GW},                       // flag off
                {new API[]{gatewayVersion}, true, false, GW},                       // not initiated from gateway
                {new API[]{gatewayVersion}, true, null, GW},
                {new API[]{gatewayVersion}, true, true, "Regular"},                 // other gateway type
                {new API[]{gatewayVersion}, true, true, null},
                {new API[]{plainVersion}, true, true, GW},                          // one non-gateway version
                {new API[]{untypedVersion}, true, true, GW},
                {new API[]{gatewayVersion, plainVersion}, true, true, GW},          // mixed versions
        };
        for (Object[] row : rows) {
            Mockito.reset(apiProvider);
            passThroughAfterContextValidation();
            existing((API[]) row[0]);
            Assert.assertEquals("row " + Arrays.toString(row), STRICT_REJECTION,
                    create(createWrapper((Boolean) row[2], (String) row[3]), (Boolean) row[1]));
            Mockito.verify(apiProvider).isValidContext(ArgumentMatchers.any(), ArgumentMatchers.any(),
                    ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
        }
    }

    @Test
    public void createWithoutExistingVersionsStaysStrict() throws Exception {

        passThroughAfterContextValidation();
        existing();
        Assert.assertEquals(STRICT_REJECTION, create(createWrapper(true, GW), true));
        Mockito.verify(apiProvider).isValidContext(ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    public void normalCreateRequestClaimingGatewayOwnershipKeepsTheStrictCheck() throws Exception {

        passThroughAfterContextValidation();
        existing(api(NAME, "v1", GW, "/shop", ORG));
        // the public signature (used by the REST create endpoints) has no flag: the body can never relax the check
        Assert.assertEquals(STRICT_REJECTION, create(createWrapper(true, GW), null));
        Mockito.verify(apiProvider).isValidContext(ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    public void validContextStillPassesForOrdinaryApis() throws Exception {

        passThroughAfterContextValidation();
        existing(api(NAME, "v1", "Regular", "/shop/{version}", ORG));
        Mockito.when(apiProvider.isValidContext(ArgumentMatchers.any(), ArgumentMatchers.any(),
                ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any())).thenReturn(true);
        Assert.assertEquals(MARKER, create(createWrapper(false, null), null));
    }
}
