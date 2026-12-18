/*
 * Copyright (c) 2020-2026, Choreo Labs LLC. (https://choreolabs.com).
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

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import org.apache.commons.io.FileUtils;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;
import org.wso2.carbon.apimgt.api.APIComplianceException;
import org.wso2.carbon.apimgt.api.APIDefinition;
import org.wso2.carbon.apimgt.api.APIDefinitionValidationResponse;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.APIMgtAuthorizationFailedException;
import org.wso2.carbon.apimgt.api.APIMgtResourceNotFoundException;
import org.wso2.carbon.apimgt.api.APIProvider;
import org.wso2.carbon.apimgt.api.ErrorHandler;
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.api.FaultGatewaysException;
import org.wso2.carbon.apimgt.api.dto.ClientCertificateDTO;
import org.wso2.carbon.apimgt.api.dto.EndpointDTO;
import org.wso2.carbon.apimgt.api.dto.ImportedAPIDTO;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIEndpointInfo;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.APIProduct;
import org.wso2.carbon.apimgt.api.model.APIProductIdentifier;
import org.wso2.carbon.apimgt.api.model.APIProductResource;
import org.wso2.carbon.apimgt.api.model.APIRevision;
import org.wso2.carbon.apimgt.api.model.APIRevisionDeployment;
import org.wso2.carbon.apimgt.api.model.APIStatus;
import org.wso2.carbon.apimgt.api.model.ApiTypeWrapper;
import org.wso2.carbon.apimgt.api.model.Backend;
import org.wso2.carbon.apimgt.api.model.Documentation;
import org.wso2.carbon.apimgt.api.model.Environment;
import org.wso2.carbon.apimgt.api.model.Identifier;
import org.wso2.carbon.apimgt.api.model.OASParserOptions;
import org.wso2.carbon.apimgt.api.model.OperationPolicy;
import org.wso2.carbon.apimgt.api.model.OperationPolicyData;
import org.wso2.carbon.apimgt.api.model.OperationPolicyDefinition;
import org.wso2.carbon.apimgt.api.model.OperationPolicySpecification;
import org.wso2.carbon.apimgt.api.model.SOAPToRestSequence;
import org.wso2.carbon.apimgt.api.model.SOAPToRestSequence.Direction;
import org.wso2.carbon.apimgt.api.model.Scope;
import org.wso2.carbon.apimgt.api.model.URITemplate;
import org.wso2.carbon.apimgt.api.model.graphql.queryanalysis.GraphqlComplexityInfo;
import org.wso2.carbon.apimgt.governance.api.model.APIMGovernableState;
import org.wso2.carbon.apimgt.governance.api.model.ArtifactType;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.certificatemgt.ResponseCode;
import org.wso2.carbon.apimgt.impl.dao.ApiMgtDAO;
import org.wso2.carbon.apimgt.impl.dto.SoapToRestMediationDto;
import org.wso2.carbon.apimgt.impl.importexport.APIImportExportException;
import org.wso2.carbon.apimgt.impl.importexport.ImportExportConstants;
import org.wso2.carbon.apimgt.impl.importexport.utils.CommonUtil;
import org.wso2.carbon.apimgt.impl.lifecycle.LCManager;
import org.wso2.carbon.apimgt.impl.lifecycle.LCManagerFactory;
import org.wso2.carbon.apimgt.impl.restapi.publisher.ApisApiServiceImplUtils;
import org.wso2.carbon.apimgt.impl.utils.APIFileUtil;
import org.wso2.carbon.apimgt.impl.utils.APIMWSDLReader;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.impl.utils.VHostUtils;
import org.wso2.carbon.apimgt.impl.wsdl.model.WSDLValidationResponse;
import org.wso2.carbon.apimgt.impl.wsdl.util.SOAPToRESTConstants;
import org.wso2.carbon.apimgt.persistence.utils.RegistryPersistenceUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiConstants;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.common.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIInfoAdditionalPropertiesDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIOperationMappingDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIOperationsDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.APIProductDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.DocumentDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.GraphQLQueryComplexityInfoDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.GraphQLValidationResponseDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.MCPServerDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.MCPServerOperationDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.OperationPolicyDataDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.ProductAPIDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.SubtypeConfigurationDTO;
import org.wso2.carbon.apimgt.rest.api.publisher.v1.dto.WSDLInfoDTO;
import org.wso2.carbon.apimgt.spec.parser.definitions.AsyncApiParserUtil;
import org.wso2.carbon.apimgt.spec.parser.definitions.OAS3Parser;
import org.wso2.carbon.apimgt.spec.parser.definitions.OASParserUtil;
import org.wso2.carbon.apimgt.spec.parser.definitions.asyncapi.AsyncApiParseOptions;
import org.wso2.carbon.core.util.CryptoException;
import org.wso2.carbon.core.util.CryptoUtil;
import org.wso2.carbon.registry.core.Registry;
import org.wso2.carbon.registry.core.RegistryConstants;
import org.wso2.carbon.registry.core.Resource;
import org.wso2.carbon.registry.core.config.RegistryContext;
import org.wso2.carbon.registry.core.exceptions.RegistryException;
import org.wso2.carbon.registry.core.utils.RegistryUtils;
import org.wso2.carbon.utils.multitenancy.MultitenantConstants;
import org.wso2.carbon.utils.multitenancy.MultitenantUtils;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.validation.constraints.NotNull;

import static org.wso2.carbon.apimgt.impl.importexport.ImportExportConstants.API_NAME_DELIMITER;

/**
 * This class usesd to utility for Import API.
 */
public class ImportUtils {

    public static final String IN = "in";
    public static final String OUT = "out";
    private static final Log log = LogFactory.getLog(ImportUtils.class);
    private static final String SOAPTOREST = "SoapToRest";
    // Leading bytes that identify the raster image formats accepted as imported thumbnails
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    private static final byte[] JPEG_SIGNATURE = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] GIF_SIGNATURE = {0x47, 0x49, 0x46, 0x38};
    private static final byte[] BMP_SIGNATURE = {0x42, 0x4D};
    private static final byte[] RIFF_SIGNATURE = {0x52, 0x49, 0x46, 0x46};
    private static final byte[] WEBP_SIGNATURE = {0x57, 0x45, 0x42, 0x50};
    private static final int WEBP_SIGNATURE_OFFSET = 8;
    // Same ceiling the publisher REST API applies to thumbnails uploaded directly
    private static final long MAX_THUMBNAIL_BYTES = 1024 * 1024;
    // Same ceiling the publisher REST API applies to the width and height of thumbnails uploaded directly
    private static final int MAX_THUMBNAIL_DIMENSION = 4096;
    // Advanced endpoint config fields that Synapse parses as integers
    private static final String[] ENDPOINT_CONFIG_INTEGER_FIELDS = {APIConstants.ENDPOINT_CONFIG_SUSPEND_DURATION,
            APIConstants.ENDPOINT_CONFIG_RETRY_TIMEOUT, APIConstants.ENDPOINT_CONFIG_RETRY_DELAY};
    // Advanced endpoint config fields that Synapse parses as longs
    private static final String[] ENDPOINT_CONFIG_LONG_FIELDS = {APIConstants.ENDPOINT_CONFIG_ACTION_DURATION,
            APIConstants.ENDPOINT_CONFIG_SUSPEND_MAX_DURATION};
    // Advanced endpoint config fields that hold lists of integer error codes
    private static final String[] ENDPOINT_CONFIG_ERROR_CODE_FIELDS = {APIConstants.ENDPOINT_CONFIG_SUSPEND_ERROR_CODE,
            APIConstants.ENDPOINT_CONFIG_RETRY_ERROR_CODE};
    // Endpoint config entries that hold an endpoint or a list of endpoints
    private static final String[] ENDPOINT_CONFIG_ENDPOINT_TYPES = {APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS,
            APIConstants.ENDPOINT_SANDBOX_ENDPOINTS, APIConstants.ENDPOINT_PRODUCTION_FAILOVERS,
            APIConstants.ENDPOINT_SANDBOX_FAILOVERS};
    private static final List<String> backendAPIDefSupportedMCPSubtypes =
            Arrays.asList(APIConstants.API_SUBTYPE_DIRECT_BACKEND, APIConstants.API_SUBTYPE_SERVER_PROXY);

    public static APIDTO getImportAPIDto(String extractedFolderPath, APIDTO importedApiDTO, Boolean preserveProvider,
                                         String userName) throws APIManagementException {

        try {
            if (importedApiDTO == null) {
                JsonElement jsonObject = retrieveValidatedDTOObject(extractedFolderPath, preserveProvider,
                        userName, ImportExportConstants.TYPE_API);
                importedApiDTO = new Gson().fromJson(jsonObject, APIDTO.class);
            }
        } catch (IOException e) {
            throw new APIManagementException(
                    "Error while reading API meta information from path: " + extractedFolderPath, e,
                    ExceptionCodes.ERROR_READING_META_DATA);
        }
        return importedApiDTO;
    }

    /**
     * This method retrieves the MCPServerDTO from the extracted folder path.
     *
     * @param extractedFolderPath Location of the extracted folder of the API
     * @param importedApiDTO      MCPServerDTO of the importing API (This will not be null when importing dependent APIs
     *                            with API Products)
     * @param preserveProvider    Decision to keep or replace the provider
     * @param userName            Username of the logged in user
     * @return MCPServerDTO object
     * @throws APIManagementException If there is an error in retrieving the MCPServerDTO
     */
    public static MCPServerDTO getImportMCPServerDTO(String extractedFolderPath, MCPServerDTO importedApiDTO,
                                                     Boolean preserveProvider, String userName)
            throws APIManagementException {

        try {
            if (importedApiDTO == null) {
                JsonElement jsonObject = retrieveValidatedDTOObject(extractedFolderPath, preserveProvider,
                        userName, ImportExportConstants.TYPE_MCP_SERVER);
                importedApiDTO = new Gson().fromJson(jsonObject, MCPServerDTO.class);
                if (importedApiDTO != null && importedApiDTO.getMcpPathAppended() == null) {
                    importedApiDTO.setMcpPathAppended(Boolean.TRUE.toString());
                }
            }
        } catch (IOException e) {
            throw new APIManagementException(
                    "Error while reading API meta information from path: " + extractedFolderPath, e,
                    ExceptionCodes.ERROR_READING_META_DATA);
        }
        return importedApiDTO;
    }

    /**
     * This method imports an API.
     *
     * @param extractedFolderPath            Location of the extracted folder of the API
     * @param importedApiDTO                 API DTO of the importing API
     *                                       (This will not be null when importing dependent APIs with API Products)
     * @param preserveProvider               Decision to keep or replace the provider
     * @param overwrite                      Whether to update the API or not
     * @param tokenScopes                    Scopes of the token
     * @param dependentAPIParamsConfigObject Params configuration of an API (this will not be null if a dependent API
     *                                       of an
     *                                       API product wants to override the parameters)
     * @param organization                   Identifier of an Organization
     * @throws APIImportExportException If there is an error in importing an API
     * @@return Imported API
     */
    public static ImportedAPIDTO importApi(String extractedFolderPath, APIDTO importedApiDTO, Boolean preserveProvider,
                                           Boolean rotateRevision, Boolean overwrite,
                                           Boolean preservePortalConfigurations, Boolean dependentAPIFromProduct,
                                           String[] tokenScopes, JsonObject dependentAPIParamsConfigObject,
                                           String organization)
            throws APIManagementException {

        String userName = RestApiCommonUtil.getLoggedInUsername();
        APIDefinitionValidationResponse validationResponse = null;
        GraphQLValidationResponseDTO graphQLValidationResponseDTO = null;
        String graphQLSchema = null;
        API importedApi = null;
        String currentStatus;
        String targetStatus;
        String revisionId = null;
        // Map to store the target life cycle state as key and life cycle action as the value
        Map<String, String> lifecycleActions = new LinkedHashMap<>();
        GraphqlComplexityInfo graphqlComplexityInfo = null;
        int tenantId = 0;
        JsonArray deploymentInfoArray = null;
        JsonObject paramsConfigObject;
        String tenantDomain = RestApiCommonUtil.getLoggedInUserTenantDomain();

        importedApiDTO = ImportUtils.getImportAPIDto(extractedFolderPath, importedApiDTO, preserveProvider,
                RestApiCommonUtil.getLoggedInUsername());

        APIProvider apiProvider = RestApiCommonUtil.getLoggedInUserProvider();

        // get the api provider of the 1st row of the resultset matching the API name and organization
        // (revisions list for the logged in tenant)
        String previousApiProvider = apiProvider.getAPIProviderByNameAndOrganization(importedApiDTO.getName(),
                RestApiCommonUtil.getLoggedInUserTenantDomain());

        if (!StringUtils.isEmpty(previousApiProvider) && !overwrite) {
            //current provider is updated based on the preserve-provider input.
            //tenant domain is verified already
            // [only allows preserve-provider = false in cross tenant. (provider is set to logged-in user)]
            //check if current provider not equals to previous provider and throw error

            if (!(previousApiProvider.equalsIgnoreCase(importedApiDTO.getProvider()))) {
                throw new APIManagementException(
                        "Cannot create a new version of an API from a different provider. ",
                        ExceptionCodes.CANNOT_CREATE_API_VERSION);
            }
        }

        try {
            // If the provided dependent APIs params config is null, it means this happening when importing an API (not
            // because when importing a dependent API of an API Product). Hence, try to retrieve the definition from
            // the API folder path
            paramsConfigObject = (dependentAPIParamsConfigObject != null) ?
                    dependentAPIParamsConfigObject :
                    APIControllerUtil.resolveAPIControllerEnvParams(extractedFolderPath);
            // If above the params configurations are not null, then resolve those
            if (paramsConfigObject != null) {
                importedApiDTO = APIControllerUtil.injectEnvParamsToAPI(importedApiDTO, paramsConfigObject,
                        extractedFolderPath);
                if (!isAdvertiseOnlyAPI(importedApiDTO)) {
                    JsonElement deploymentsParam = paramsConfigObject
                            .get(ImportExportConstants.DEPLOYMENT_ENVIRONMENTS);
                    if (deploymentsParam != null && !deploymentsParam.isJsonNull()) {
                        deploymentInfoArray = deploymentsParam.getAsJsonArray();
                    }
                }
            }
            if (deploymentInfoArray == null && !isAdvertiseOnlyAPI(importedApiDTO)) {
                //If the params have not overwritten the deployment environments, yaml file will be read
                deploymentInfoArray = retrieveDeploymentLabelsFromArchive(extractedFolderPath, dependentAPIFromProduct);
            }
            List<APIRevisionDeployment> apiRevisionDeployments = getValidatedDeploymentsList(deploymentInfoArray,
                    tenantDomain, apiProvider, organization);

            if (importedApiDTO.isInitiatedFromGateway() && !overwrite &&
                    apiProvider.isApiNameExist(importedApiDTO.getName(), organization)) {
                if (!apiRevisionDeployments.isEmpty()) {
                    importedApiDTO.name(importedApiDTO.getName() + API_NAME_DELIMITER + apiRevisionDeployments.get(0)
                            .getDeployment());
                } else {
                    importedApiDTO.name(importedApiDTO.getName() + API_NAME_DELIMITER + UUID.randomUUID().toString().
                            replace(API_NAME_DELIMITER, "").substring(0, 4));
                }
            }


            String apiType = importedApiDTO.getType().toString();
            boolean asyncAPI = PublisherCommonUtils.isStreamingAPI(importedApiDTO);

            // Validate swagger content except for streaming APIs
            if (!PublisherCommonUtils.isStreamingAPI(importedApiDTO)
                    && !APIConstants.APITransportType.GRAPHQL.toString().equalsIgnoreCase(apiType)) {
                validationResponse = retrieveValidatedSwaggerDefinitionFromArchive(extractedFolderPath);
            }
            // Validate the GraphQL schema
            if (APIConstants.APITransportType.GRAPHQL.toString().equalsIgnoreCase(apiType)) {
                graphQLValidationResponseDTO = retrieveValidatedGraphqlSchemaFromArchive(extractedFolderPath);
                graphQLSchema = graphQLValidationResponseDTO.getGraphQLInfo().getGraphQLSchema().getSchemaDefinition();
            }
            // Validate the WSDL of SOAP APIs
            if (APIConstants.API_TYPE_SOAP.equalsIgnoreCase(apiType)) {
                validateWSDLFromArchive(extractedFolderPath, importedApiDTO);
            }
            // Validate the AsyncAPI definition of streaming APIs
            if (PublisherCommonUtils.isStreamingAPI(importedApiDTO)) {
                validationResponse = retrieveValidatedAsyncApiDefinitionFromArchive(extractedFolderPath);
            }

            String currentTenantDomain = MultitenantUtils.getTenantDomain(APIUtil.replaceEmailDomainBack(userName));

            // The status of the importing API should be stored separately to do the lifecycle change at the end
            targetStatus = importedApiDTO.getLifeCycleStatus();

            // validate the API context
            APIUtil.validateAPIContext(importedApiDTO.getContext(), importedApiDTO.getName());

            // Get the endpoint config object updated
            APIUtil.validateAPIEndpointConfig(importedApiDTO.getEndpointConfig(), importedApiDTO.getType().toString(),
                    importedApiDTO.getName());
            if (importedApiDTO.getEndpointConfig() instanceof Map) {
                org.json.JSONObject endpointConfigObj =
                        new org.json.JSONObject((Map) importedApiDTO.getEndpointConfig());
                if (!APIConstants.ENDPOINT_TYPE_DEFAULT.equalsIgnoreCase(
                        endpointConfigObj.optString(APIConstants.API_ENDPOINT_CONFIG_PROTOCOL_TYPE))) {
                    ArrayList<String> endpointURLs = new ArrayList<>();
                    APIUtil.extractURLsFromEndpointConfig(endpointConfigObj,
                            APIConstants.API_DATA_PRODUCTION_ENDPOINTS, endpointURLs);
                    APIUtil.extractURLsFromEndpointConfig(endpointConfigObj,
                            APIConstants.API_DATA_SANDBOX_ENDPOINTS, endpointURLs);
                    APIUtil.extractURLsFromEndpointConfig(endpointConfigObj,
                            APIConstants.ENDPOINT_PRODUCTION_FAILOVERS, endpointURLs);
                    APIUtil.extractURLsFromEndpointConfig(endpointConfigObj,
                            APIConstants.ENDPOINT_SANDBOX_FAILOVERS, endpointURLs);
                    for (String endpointURL : endpointURLs) {
                        APIUtil.validateRemoteURL(endpointURL, tenantDomain);
                    }
                }
            }

            API targetApi = retrieveApiToOverwrite(importedApiDTO.getName(), importedApiDTO.getVersion(),
                    currentTenantDomain, apiProvider, Boolean.TRUE, organization);

            if (isAdvertiseOnlyAPI(importedApiDTO)) {
                processAdvertiseOnlyPropertiesInDTO(importedApiDTO, tokenScopes);
            }
            Map<String, List<OperationPolicy>> extractedPoliciesMap =
                    extractValidateAndDropOperationPoliciesFromURITemplate(importedApiDTO.getOperations(),
                            extractedFolderPath, targetApi, organization, importedApiDTO.getType().toString(),
                            apiProvider);
            List<OperationPolicy> extractedAPIPolicies = extractValidateAndDropAPIPoliciesFromAPI(importedApiDTO,
                    extractedFolderPath, targetApi, organization, importedApiDTO.getType().toString(),
                    apiProvider);

            // Ignoring mediation policies if there are API or Operation level policies defined in the API.
            // This scenario applies to migrated APIs that had mediation policies attached and were exported
            // before completing the on-the-fly migration (i.e., before saving the API post-migration).
            if ((importedApiDTO.getMediationPolicies() != null &&
                    !importedApiDTO.getMediationPolicies().isEmpty()) &&
                    ((extractedAPIPolicies != null && !extractedAPIPolicies.isEmpty()) ||
                            (extractedPoliciesMap != null && !extractedPoliciesMap.isEmpty()))) {
                importedApiDTO.setMediationPolicies(Collections.emptyList());
            }

            // If the overwrite is set to true (which means an update), retrieve the existing API
            if (Boolean.TRUE.equals(overwrite) && targetApi != null) {
                log.info("Existing API found, attempting to update it...");
                currentStatus = targetApi.getStatus();
                // If Portal configurations are preserved api status won't updating.
                if (preservePortalConfigurations) {
                    targetStatus = currentStatus;
                }
                // Set the status of imported API to current status of target API when updating
                importedApiDTO.setLifeCycleStatus(currentStatus);

                // If the set of operations are not set in the DTO, those should be set explicitly. Otherwise when
                // updating a "No resources found" error will be thrown. This is not a problem in the UI, since
                // when updating an API from the UI there is at least one resource (operation) inside the DTO.
                if (importedApiDTO.getOperations().isEmpty()) {
                    if (APIConstants.APITransportType.GRAPHQL.toString().equalsIgnoreCase(apiType)) {
                        setOperationsToDTO(importedApiDTO, graphQLValidationResponseDTO);
                    } else {
                        setOperationsToDTO(importedApiDTO, validationResponse);
                    }
                }

                // Reject a context that belongs to another API before anything of the existing API is dropped
                PublisherCommonUtils.resolveContextForUpdate(targetApi, importedApiDTO, apiProvider, true,
                        organization);

                // Drop any API Endpoints (if exists)
                dropAPIEndpoints(targetApi, apiProvider);
                targetApi.setOrganization(organization);
                if (preservePortalConfigurations) {
                    APIDTO convertedOldAPI = APIMappingUtil.fromAPItoDTO(targetApi);
                    importedApiDTO.setBusinessInformation(convertedOldAPI.getBusinessInformation());
                    importedApiDTO.setAccessControl(convertedOldAPI.getAccessControl());
                    importedApiDTO.setDescription(convertedOldAPI.getDescription());
                    importedApiDTO.setCategories(convertedOldAPI.getCategories());
                    importedApiDTO.setAccessControl(convertedOldAPI.getAccessControl());
                    importedApiDTO.setAccessControlRoles(convertedOldAPI.getAccessControlRoles());
                    importedApiDTO.setHasThumbnail(convertedOldAPI.isHasThumbnail());
                    importedApiDTO.setMonetization(convertedOldAPI.getMonetization());
                    importedApiDTO.setVisibility(convertedOldAPI.getVisibility());
                    importedApiDTO.setVisibleRoles(convertedOldAPI.getVisibleRoles());
                    importedApiDTO.setVisibleTenants(convertedOldAPI.getVisibleTenants());
                    importedApiDTO.setDisplayName(convertedOldAPI.getDisplayName());
                    importedApiDTO.setVisibleOrganizations(Collections.EMPTY_LIST); // ignore org visibility
                    importedApiDTO.setSubscriptionAvailability(convertedOldAPI.getSubscriptionAvailability());
                    importedApiDTO.setSubscriptionAvailableTenants(convertedOldAPI.getSubscriptionAvailableTenants());
                    importedApiDTO.monetization(convertedOldAPI.getMonetization());
                    importedApiDTO.setTags(convertedOldAPI.getTags());
                    List<APIInfoAdditionalPropertiesDTO> additionalProperties =
                            convertedOldAPI.getAdditionalProperties();
                    if (additionalProperties != null) {
                        List<APIInfoAdditionalPropertiesDTO> additionalPropertiesDTOList = new ArrayList<>();
                        for (APIInfoAdditionalPropertiesDTO additionalProperty : additionalProperties) {
                            if ("github_repo".equals(additionalProperty.getName()) ||
                                    "slack_url".equals(additionalProperty.getName())) {
                                additionalPropertiesDTOList.add(additionalProperty);
                            }
                        }
                        additionalPropertiesDTOList.addAll(importedApiDTO.getAdditionalProperties());
                        importedApiDTO.setAdditionalProperties(additionalPropertiesDTOList);
                    }
                }
                importedApi = PublisherCommonUtils.updateApiAndDefinition(targetApi, importedApiDTO,
                        RestApiCommonUtil.getLoggedInUserProvider(), tokenScopes,
                        validationResponse, false, true);
            } else {
                if (targetApi == null && Boolean.TRUE.equals(overwrite)) {
                    log.info("Cannot find : " + importedApiDTO.getName() + "-" + importedApiDTO.getVersion()
                            + ". Creating it.");
                }
                importedApiDTO.setVisibleOrganizations(Collections.EMPTY_LIST); // ignore org visibility when importing
                // Initialize to CREATED when import
                currentStatus = APIStatus.CREATED.toString();
                importedApiDTO.setLifeCycleStatus(currentStatus);
                if (APIStatus.PUBLISHED.toString().equalsIgnoreCase(targetStatus)
                        && importedApiDTO.getPolicies() != null
                        && importedApiDTO.getPolicies().isEmpty()
                        && importedApiDTO.getSecurityScheme() != null
                        && (importedApiDTO.getSecurityScheme().contains(APIConstants.DEFAULT_API_SECURITY_OAUTH2) ||
                        importedApiDTO.getSecurityScheme().contains(APIConstants.API_SECURITY_API_KEY))
                        && APIUtil.isSubscriptionValidationDisablingAllowed(organization)
                        && !PublisherCommonUtils.isThirdPartyAsyncAPI(importedApiDTO)) {
                   if (asyncAPI) {
                        importedApiDTO.setPolicies(Arrays
                                .asList(APIConstants.DEFAULT_SUB_POLICY_ASYNC_SUBSCRIPTIONLESS));
                   } else {
                       importedApiDTO.setPolicies(Arrays
                                   .asList(APIConstants.DEFAULT_SUB_POLICY_SUBSCRIPTIONLESS));
                   }
                }
                if (!PublisherCommonUtils.isThirdPartyAsyncAPI(importedApiDTO)) {
                    importedApi = PublisherCommonUtils
                            .addAPIWithGeneratedSwaggerDefinition(new APIDTOTypeWrapper(importedApiDTO),
                                    ImportExportConstants.OAS_VERSION_3, importedApiDTO.getProvider(), organization,
                                    null, true);
                    // Add/update swagger content except for streaming APIs and GraphQL APIs
                    if (!PublisherCommonUtils.isStreamingAPI(importedApiDTO)
                            && !APIConstants.APITransportType.GRAPHQL.toString().equalsIgnoreCase(apiType)) {
                        // Add the validated swagger separately since the UI does the same procedure
                        PublisherCommonUtils.updateSwagger(importedApi.getUuid(), validationResponse, false,
                                organization, false);
                        importedApi = apiProvider.getAPIbyUUID(importedApi.getUuid(), currentTenantDomain);
                    }
                } else {
                    importedApi = PublisherCommonUtils.importAsyncAPIWithDefinition(validationResponse, Boolean.FALSE,
                            importedApiDTO, null, currentTenantDomain, apiProvider);
                }

                // Set API definition to validationResponse if the API is imported with sample API definition
                if (validationResponse != null && validationResponse.isInit()) {
                    validationResponse.setContent(importedApi.getSwaggerDefinition());
                    validationResponse.setJsonContent(importedApi.getSwaggerDefinition());
                }
            }

            populateAPIWithPolicies(importedApi, apiProvider, extractedFolderPath, extractedPoliciesMap,
                    extractedAPIPolicies, currentTenantDomain);

            // Handle API Endpoints if endpoints file is defined
            populateAPIWithEndpoints(importedApi, apiProvider, extractedFolderPath, organization);

            // Update Custom Backend Data if endpoint type is selected to "custom_backend"
            Map endpointConf = (Map) importedApiDTO.getEndpointConfig();
            if (endpointConf != null && APIConstants.ENDPOINT_TYPE_SEQUENCE.equalsIgnoreCase(
                    (String) endpointConf.get(APIConstants.API_ENDPOINT_CONFIG_PROTOCOL_TYPE))) {
                updateAPIWithCustomBackend(importedApi, extractedFolderPath, apiProvider);
            }

            API oldAPI = apiProvider.getAPIbyUUID(importedApi.getUuid(), importedApi.getOrganization());
            Map<String, String> complianceResult = PublisherCommonUtils
                    .checkGovernanceComplianceSync(importedApi.getUuid(), APIMGovernableState.API_CREATE,
                            ArtifactType.API, importedApi.getOrganization(), null, null);
            if (!complianceResult.isEmpty()
                    && complianceResult.get(APIConstants.GOVERNANCE_COMPLIANCE_KEY) != null
                    && !Boolean.parseBoolean(complianceResult.get(APIConstants.GOVERNANCE_COMPLIANCE_KEY))) {
                throw new APIComplianceException(complianceResult
                        .get(APIConstants.GOVERNANCE_COMPLIANCE_ERROR_MESSAGE));
            }

            // Populate the primary endpoint IDs to the importedApi object prior to the API update call
            String primaryProductionEndpointId = importedApiDTO.getPrimaryProductionEndpointId();
            String primarySandboxEndpointId = importedApiDTO.getPrimarySandboxEndpointId();
            importedApi.setPrimaryProductionEndpointId(primaryProductionEndpointId);
            importedApi.setPrimarySandboxEndpointId(primarySandboxEndpointId);
            importedApi.setInitiatedFromGateway(importedApiDTO.isInitiatedFromGateway());

            apiProvider.updateAPI(importedApi, oldAPI);

            apiProvider = RestApiCommonUtil.getLoggedInUserProvider();

            // Retrieving the life cycle actions to do the lifecycle state change explicitly later
            lifecycleActions = getLifeCycleActions(currentStatus, targetStatus);

            // Add the GraphQL schema
            if (APIConstants.APITransportType.GRAPHQL.toString().equalsIgnoreCase(apiType)) {
                importedApi.setOrganization(organization);
                PublisherCommonUtils.addGraphQLSchema(importedApi, graphQLSchema, apiProvider);
                graphqlComplexityInfo = retrieveGraphqlComplexityInfoFromArchive(extractedFolderPath, graphQLSchema);
                if (graphqlComplexityInfo != null && graphqlComplexityInfo.getList().size() != 0) {
                    apiProvider.addOrUpdateComplexityDetails(importedApi.getUuid(), graphqlComplexityInfo);
                }
            }
            // Add/update Async API definition for streaming APIs
            if (PublisherCommonUtils.isStreamingAPI(importedApiDTO)) {
                // Add the validated Async API definition separately since the UI does the same procedure
                PublisherCommonUtils.updateAsyncAPIDefinition(importedApi.getUuid(), validationResponse, organization,
                        importedApiDTO.getScopes() != null ? APIMappingUtil.getScopes(importedApiDTO) : null);
            }

            tenantId = APIUtil.getTenantId(RestApiCommonUtil.getLoggedInUsername());

            // Since Image, documents, sequences and WSDL are optional, exceptions are logged and ignored in
            // implementation
            ApiTypeWrapper apiTypeWrapperWithUpdatedApi = new ApiTypeWrapper(importedApi);
            if (!preservePortalConfigurations) {
                addDocumentation(extractedFolderPath, apiTypeWrapperWithUpdatedApi, apiProvider, organization);
            }
            if (StringUtils
                    .equals(importedApi.getType().toLowerCase(), APIConstants.API_TYPE_SOAPTOREST.toLowerCase())) {
                List<SOAPToRestSequence> sequences = getSOAPToRESTSequences(extractedFolderPath);
                if (sequences != null && !sequences.isEmpty()) {
                    apiProvider.updateSoapToRestSequences(tenantDomain, importedApi.getUuid(), sequences);
                }
            }

            if (!isAdvertiseOnlyAPI(importedApiDTO)) {
                addEndpointCertificates(extractedFolderPath, importedApi, apiProvider, tenantId);

                if (log.isDebugEnabled()) {
                    log.debug("Mutual SSL enabled. Importing client certificates.");
                }
                addClientCertificates(extractedFolderPath, apiProvider, new ApiTypeWrapper(importedApi),
                        APIConstants.API_KEY_TYPE_PRODUCTION, organization, overwrite, tenantId);
                addClientCertificates(extractedFolderPath, apiProvider, new ApiTypeWrapper(importedApi),
                        APIConstants.API_KEY_TYPE_SANDBOX, organization, overwrite, tenantId);
            }

            // Change API lifecycle if state transition is required
            if (!lifecycleActions.isEmpty()) {
                changeLifeCycleStatus(lifecycleActions, currentStatus, new ApiTypeWrapper(importedApi));
            }
            importedApi.setStatus(targetStatus);

            //Thumbnail image addition was shifted below the lifecycle action as thumbnail stored url is not
            // updated in the importedAPI with current implementation. As we are updating the registry during the
            // lifecycle transition state, it will override the thumbnail RXT field as it is null in the api object
            // and without it, thumbnail is not be visible in publisher portal.
            if (!preservePortalConfigurations) {
                addThumbnailImage(extractedFolderPath, apiTypeWrapperWithUpdatedApi, apiProvider);
            }
            addAPIWsdl(extractedFolderPath, importedApi, apiProvider);

            if (apiRevisionDeployments.size() > 0 && !StringUtils.equals(currentStatus, APIStatus.RETIRED.toString())) {
                String importedAPIUuid = importedApi.getUuid();
                APIRevision apiRevision = new APIRevision();
                apiRevision.setApiUUID(importedAPIUuid);
                apiRevision.setDescription("Revision created after importing the API");

                try {
                    revisionId = apiProvider.addAPIRevision(apiRevision, tenantDomain);
                    if (log.isDebugEnabled()) {
                        log.debug("A new revision has been created for API " + importedApi.getId().getApiName() + "_"
                                + importedApi.getId().getVersion());
                    }
                } catch (APIManagementException e) {
                    //if the revision count is more than 5, addAPIRevision will throw an exception. If rotateRevision
                    //enabled, earliest revision will be deleted before creating a revision again
                    if (e.getErrorHandler().getErrorCode() ==
                            ExceptionCodes.from(ExceptionCodes.MAXIMUM_REVISIONS_REACHED).getErrorCode() &&
                            rotateRevision) {
                        String earliestRevisionUuid = apiProvider.getEarliestRevisionUUID(importedAPIUuid);
                        List<APIRevisionDeployment> deploymentsList =
                                apiProvider.getAPIRevisionDeploymentList(earliestRevisionUuid);
                        //if the earliest revision is already deployed in gateway environments, it will be undeployed
                        //before deleting
                        apiProvider
                                .undeployAPIRevisionDeployment(importedAPIUuid, earliestRevisionUuid, deploymentsList,
                                        organization, false);
                        apiProvider.deleteAPIRevision(importedAPIUuid, earliestRevisionUuid, tenantDomain);
                        revisionId = apiProvider.addAPIRevision(apiRevision, tenantDomain);
                        if (log.isDebugEnabled()) {
                            log.debug("Revision ID: " + earliestRevisionUuid + " has been undeployed from " +
                                    deploymentsList.size() + " gateway environments and created a new revision ID: " +
                                    revisionId + " for API " + importedApi.getId().getApiName() + "_" +
                                    importedApi.getId().getVersion());
                        }
                    } else {
                        throw new APIManagementException("Error occurred while creating a new revision for the API: " +
                                importedApi.getId().getApiName(), e);
                    }
                }

                //Once the new revision successfully created, artifacts will be deployed in mentioned gateway
                //environments
                apiProvider.deployAPIRevision(importedAPIUuid, revisionId, apiRevisionDeployments, organization,
                        importedApi.isInitiatedFromGateway());
                if (log.isDebugEnabled()) {
                    log.debug("API: " + importedApi.getId().getApiName() + "_" + importedApi.getId().getVersion() +
                            " was deployed in " + apiRevisionDeployments.size() + " gateway environments.");
                }
            } else {
                log.info("Valid deployment environments were not found for the imported artifact. Only working copy "
                        + "was updated and not deployed in any of the gateway environments.");
            }
            PublisherCommonUtils.checkGovernanceComplianceAsync(importedApi.getUuid(), APIMGovernableState.API_CREATE,
                    ArtifactType.API, organization);
            return new ImportedAPIDTO(importedApi, revisionId);
        } catch (CryptoException | IOException e) {
            throw new APIManagementException(
                    "Error while reading API meta information from path: " + extractedFolderPath, e,
                    ExceptionCodes.ERROR_READING_META_DATA);
        } catch (FaultGatewaysException e) {
            throw new APIManagementException("Error while updating API: " + importedApi.getId().getApiName(), e);
        } catch (APIMgtAuthorizationFailedException e) {
            throw new APIManagementException("Please enable preserveProvider property for cross tenant API Import.", e,
                    ExceptionCodes.TENANT_MISMATCH);
        } catch (ParseException e) {
            throw new APIManagementException("Error while parsing the endpoint configuration of the API",
                    ExceptionCodes.JSON_PARSE_ERROR);
        } catch (APIManagementException e) {
            String errorMessage = "Error while importing API: ";
            if (importedApi != null) {
                errorMessage +=
                        importedApi.getId().getApiName() + StringUtils.SPACE + APIConstants.API_DATA_VERSION + ": "
                                + importedApi.getId().getVersion();
            } else if (e.getMessage().contains(ExceptionCodes.API_CONTEXT_MALFORMED_EXCEPTION.getErrorMessage())) {
                throw new APIManagementException("Error while importing API: " + e.getMessage(),
                        ExceptionCodes.from(ExceptionCodes.API_CONTEXT_MALFORMED_EXCEPTION, e.getMessage()));
            }
            throw new APIManagementException(errorMessage + StringUtils.SPACE + e.getMessage(), e, e.getErrorHandler());
        }
    }


    /**
     * This method imports an API.
     *
     * @param importInfo                     Location of the extracted folder of the API
     * @param importedApiDTO                 API DTO of the importing API
     *                                       (This will not be null when importing dependent APIs with API Products)
     * @param preserveProvider               Decision to keep or replace the provider
     * @param overwrite                      Whether to update the API or not
     * @param tokenScopes                    Scopes of the token
     * @param dependentAPIParamsConfigObject Params configuration of an API (this will not be null if a dependent API
     *                                       of an
     *                                       API product wants to override the parameters)
     * @param organization                   Identifier of an Organization
     * @throws APIManagementException If there is an error in importing an API
     * @return Imported API
     */
    public static ImportedAPIDTO importApi(InputStream importInfo, APIDTO importedApiDTO, Boolean preserveProvider,
                                           Boolean rotateRevision, Boolean overwrite,
                                           Boolean preservePortalConfigurations, Boolean dependentAPIFromProduct,
                                           String[] tokenScopes, JsonObject dependentAPIParamsConfigObject,
                                           String organization)
            throws APIManagementException {
        try {
            String extractedFolderPath = getArchivePathOfExtractedDirectory(importInfo);
            return importApi(extractedFolderPath, importedApiDTO, preserveProvider, rotateRevision, overwrite,
                    preservePortalConfigurations, dependentAPIFromProduct, tokenScopes, dependentAPIParamsConfigObject,
                    organization);
        } catch (APIImportExportException e) {
            throw new APIManagementException(e);
        }
    }

    /**
     * This method imports a MCP Server.
     *
     * @param extractedFolderPath            Location of the extracted folder of the MCP Server
     * @param importedApiDTO                 MCP Server DTO of the importing MCP Server
     * @param preserveProvider               Decision to keep or replace the provider
     * @param rotateRevision                 Whether to rotate revision or not
     * @param overwrite                      Whether to update the MCP Server or not
     * @param preservePortalConfigurations   Whether to preserve portal configurations or not
     * @param dependentAPIFromProduct        Whether this is a dependent API from an API Product
     * @param tokenScopes                    Scopes of the token
     * @param dependentAPIParamsConfigObject Params configuration of an API
     * @param organization                   Identifier of an Organization
     * @return ImportedAPIDTO object containing imported MCP Server details
     * @throws APIManagementException If there is an error in importing a MCP Server
     */
    public static ImportedAPIDTO importMCPServer(String extractedFolderPath, MCPServerDTO importedApiDTO,
                                                 Boolean preserveProvider, Boolean rotateRevision, Boolean overwrite,
                                                 Boolean preservePortalConfigurations, Boolean dependentAPIFromProduct,
                                                 String[] tokenScopes, JsonObject dependentAPIParamsConfigObject,
                                                 String organization) throws APIManagementException {

        final String userName = RestApiCommonUtil.getLoggedInUsername();
        final String tenantDomain = RestApiCommonUtil.getLoggedInUserTenantDomain();

        APIDefinitionValidationResponse validationResponse = null;
        API importedApi = null;
        String currentStatus;
        String targetStatus;
        String revisionId = null;
        Map<String, String> lifecycleActions = new LinkedHashMap<>();
        JsonArray deploymentInfoArray = null;

        importedApiDTO = ImportUtils.getImportMCPServerDTO(extractedFolderPath, importedApiDTO, preserveProvider,
                userName);

        APIProvider apiProvider = RestApiCommonUtil.getLoggedInUserProvider();

        final String previousApiProvider =
                apiProvider.getAPIProviderByNameAndOrganization(importedApiDTO.getName(), tenantDomain);
        if (!StringUtils.isEmpty(previousApiProvider) && !Boolean.TRUE.equals(overwrite)) {
            if (!previousApiProvider.equalsIgnoreCase(importedApiDTO.getProvider())) {
                throw new APIManagementException(
                        "Cannot create a new version of a MCP Server from a different provider. ",
                        ExceptionCodes.CANNOT_CREATE_API_VERSION);
            }
        }

        try {
            final JsonObject paramsConfigObject = (dependentAPIParamsConfigObject != null)
                    ? dependentAPIParamsConfigObject
                    : APIControllerUtil.resolveAPIControllerEnvParams(extractedFolderPath);

            if (paramsConfigObject != null) {
                importedApiDTO = APIControllerUtil.injectEnvParamsToMCPServer(importedApiDTO, paramsConfigObject);
                final JsonElement deploymentsParam =
                        paramsConfigObject.get(ImportExportConstants.DEPLOYMENT_ENVIRONMENTS);
                if (deploymentsParam != null && !deploymentsParam.isJsonNull()) {
                    deploymentInfoArray = deploymentsParam.getAsJsonArray();
                }
            }

            if (deploymentInfoArray == null) {
                deploymentInfoArray = retrieveDeploymentLabelsFromArchive(extractedFolderPath, dependentAPIFromProduct);
            }
            final List<APIRevisionDeployment> apiRevisionDeployments =
                    getValidatedDeploymentsList(deploymentInfoArray, tenantDomain, apiProvider, organization);

            if (importedApiDTO.isInitiatedFromGateway() && !Boolean.TRUE.equals(overwrite)
                    && apiProvider.isApiNameExist(importedApiDTO.getName(), organization)) {
                if (!apiRevisionDeployments.isEmpty()) {
                    importedApiDTO.name(importedApiDTO.getName()
                            + API_NAME_DELIMITER + apiRevisionDeployments.get(0).getDeployment());
                } else {
                    importedApiDTO.name(importedApiDTO.getName() + API_NAME_DELIMITER
                            + UUID.randomUUID().toString().replace(API_NAME_DELIMITER, "").substring(0, 4));
                }
            }

            final String currentTenantDomain =
                    MultitenantUtils.getTenantDomain(APIUtil.replaceEmailDomainBack(userName));

            updateReferencedApiUuids(importedApiDTO, apiProvider, currentTenantDomain, organization);

            targetStatus = importedApiDTO.getLifeCycleStatus();
            APIUtil.validateAPIContext(importedApiDTO.getContext(), importedApiDTO.getName());

            final API targetApi = retrieveApiToOverwrite(importedApiDTO.getName(), importedApiDTO.getVersion(),
                    currentTenantDomain, apiProvider, Boolean.TRUE, organization);

            if (Boolean.TRUE.equals(overwrite) && targetApi != null) {
                if (log.isInfoEnabled()) {
                    log.info("Existing API found, attempting to update it...");
                }
                currentStatus = targetApi.getStatus();
                if (Boolean.TRUE.equals(preservePortalConfigurations)) {
                    targetStatus = currentStatus;
                }
                importedApiDTO.setLifeCycleStatus(currentStatus);

                targetApi.setOrganization(organization);

                if (Boolean.TRUE.equals(preservePortalConfigurations)) {
                    final MCPServerDTO oldDTO = APIMappingUtil.fromAPItoMCPServerDTO(targetApi);
                    importedApiDTO.setBusinessInformation(oldDTO.getBusinessInformation());
                    importedApiDTO.setAccessControl(oldDTO.getAccessControl());
                    importedApiDTO.setDescription(oldDTO.getDescription());
                    importedApiDTO.setCategories(oldDTO.getCategories());
                    importedApiDTO.setAccessControl(oldDTO.getAccessControl()); // kept (duplicate in original)
                    importedApiDTO.setAccessControlRoles(oldDTO.getAccessControlRoles());
                    importedApiDTO.setHasThumbnail(oldDTO.isHasThumbnail());
                    importedApiDTO.setMonetization(oldDTO.getMonetization());
                    importedApiDTO.setVisibility(oldDTO.getVisibility());
                    importedApiDTO.setVisibleRoles(oldDTO.getVisibleRoles());
                    importedApiDTO.setVisibleTenants(oldDTO.getVisibleTenants());
                    importedApiDTO.setVisibleOrganizations(Collections.EMPTY_LIST); // keep org visibility ignored
                    importedApiDTO.setSubscriptionAvailability(oldDTO.getSubscriptionAvailability());
                    importedApiDTO.setSubscriptionAvailableTenants(oldDTO.getSubscriptionAvailableTenants());
                    importedApiDTO.monetization(oldDTO.getMonetization());
                    importedApiDTO.setTags(oldDTO.getTags());
                }
                final API apiToUpdate = PublisherCommonUtils
                        .prepareForUpdateApi(targetApi, importedApiDTO, apiProvider, tokenScopes);
                SubtypeConfigurationDTO subtypeConfigurationDTO = importedApiDTO.getSubtypeConfiguration();
                String subtype = (subtypeConfigurationDTO != null)
                        ? subtypeConfigurationDTO.getSubtype() : null;
                if (!StringUtils.isBlank(subtype)
                        && (APIConstants.API_SUBTYPE_SERVER_PROXY.equals(subtype)
                        || APIConstants.API_SUBTYPE_DIRECT_BACKEND.equals(subtype))) {
                    List<Backend> existingBackends =
                            apiProvider.getMCPServerBackends(targetApi.getUuid(), organization);
                    List<Backend> importedBackends = getMCPServerBackends(extractedFolderPath);
                    if (existingBackends.isEmpty() || importedBackends.isEmpty()) {
                        throw new APIManagementException(
                                "No backends found to update for API: " + targetApi.getUuid());
                    }
                    Backend oldBackend = existingBackends.get(0);
                    Backend importedBackend = importedBackends.get(0);
                    org.json.JSONObject importedConfig =
                            new org.json.JSONObject(importedBackend.getEndpointConfig());
                    if (!APIConstants.ENDPOINT_TYPE_DEFAULT.equalsIgnoreCase(
                            importedConfig.optString(APIConstants.API_ENDPOINT_CONFIG_PROTOCOL_TYPE))) {
                        ArrayList<String> endpointURLs = new ArrayList<>();
                        APIUtil.extractURLsFromEndpointConfig(importedConfig,
                                APIConstants.API_DATA_PRODUCTION_ENDPOINTS, endpointURLs);
                        APIUtil.extractURLsFromEndpointConfig(importedConfig,
                                APIConstants.API_DATA_SANDBOX_ENDPOINTS, endpointURLs);
                        APIUtil.extractURLsFromEndpointConfig(importedConfig,
                                APIConstants.ENDPOINT_PRODUCTION_FAILOVERS, endpointURLs);
                        APIUtil.extractURLsFromEndpointConfig(importedConfig,
                                APIConstants.ENDPOINT_SANDBOX_FAILOVERS, endpointURLs);
                        for (String endpointURL : endpointURLs) {
                            APIUtil.validateRemoteURL(endpointURL, tenantDomain);
                        }
                    }
                    Backend backend = new Backend(oldBackend);
                    backend.setEndpointConfig(importedBackend.getEndpointConfig());
                    String importedDefinition = importedBackend.getDefinition();
                    if (StringUtils.isNotBlank(importedDefinition)) {
                        if (APIConstants.API_SUBTYPE_DIRECT_BACKEND.equals(subtype)) {
                            if (log.isDebugEnabled()) {
                                log.debug("Validating and updating backend definition for API: "
                                        + targetApi.getUuid());
                            }
                            retrieveValidatedSwaggerDefinition(importedDefinition);
                            if (log.isDebugEnabled()) {
                                log.debug("Backend API definition validated successfully for backend: "
                                        + targetApi.getUuid());
                            }
                        }
                        backend.setDefinition(importedDefinition);
                    }
                    PublisherCommonUtils.updateMCPServerBackend(targetApi.getUuid(), oldBackend, backend,
                            organization, apiProvider);
                }
                apiProvider.updateAPI(apiToUpdate, targetApi);
                importedApi = apiProvider.getAPIbyUUID(targetApi.getUuid(), organization);

            } else {
                if (targetApi == null && Boolean.TRUE.equals(overwrite)) {
                    if (log.isInfoEnabled()) {
                        log.info("Cannot find : " + importedApiDTO.getName() + "-" + importedApiDTO.getVersion()
                                + ". Creating it.");
                    }
                }

                importedApiDTO.setVisibleOrganizations(Collections.EMPTY_LIST); // ignore org visibility
                currentStatus = APIStatus.CREATED.toString();
                importedApiDTO.setLifeCycleStatus(currentStatus);

                // Auto policy for published+oauth2 if subscription validation disabling allowed
                if (APIStatus.PUBLISHED.toString().equalsIgnoreCase(targetStatus)
                        && importedApiDTO.getPolicies() != null && importedApiDTO.getPolicies().isEmpty()
                        && importedApiDTO.getSecurityScheme() != null &&
                        (importedApiDTO.getSecurityScheme().contains(APIConstants.DEFAULT_API_SECURITY_OAUTH2) ||
                        importedApiDTO.getSecurityScheme().contains(APIConstants.API_SECURITY_API_KEY))
                        && APIUtil.isSubscriptionValidationDisablingAllowed(organization)) {
                    importedApiDTO.setPolicies(
                            Arrays.asList(APIConstants.DEFAULT_SUB_POLICY_SUBSCRIPTIONLESS));
                }

                SubtypeConfigurationDTO subtypeConfigurationDTO = importedApiDTO.getSubtypeConfiguration();
                final String subtype = (subtypeConfigurationDTO != null) ? subtypeConfigurationDTO.getSubtype() : null;
                if (!StringUtils.isBlank(subtype) && (APIConstants.API_SUBTYPE_SERVER_PROXY.equals(subtype)
                        || APIConstants.API_SUBTYPE_DIRECT_BACKEND.equals(subtype))) {

                    final List<Backend> backendList = getMCPServerBackends(extractedFolderPath);
                    if (backendList.isEmpty()) {
                        throw new APIManagementException("No backends found in backends.yaml/backends.json for MCP " +
                                "Server subtype: " + subtype, ExceptionCodes.MCP_BACKENDS_NOT_FOUND);
                    }
                    final Backend backend = backendList.get(0);

                    final JSONObject endpointObject =
                            (JSONObject) new JSONParser().parse(backend.getEndpointConfig());
                    org.json.JSONObject endpointConfigObj = new org.json.JSONObject((Map) endpointObject);
                    if (!APIConstants.ENDPOINT_TYPE_DEFAULT.equalsIgnoreCase(
                            endpointConfigObj.optString(APIConstants.API_ENDPOINT_CONFIG_PROTOCOL_TYPE))) {
                        ArrayList<String> endpointURLs = new ArrayList<>();
                        APIUtil.extractURLsFromEndpointConfig(endpointConfigObj,
                                APIConstants.API_DATA_PRODUCTION_ENDPOINTS, endpointURLs);
                        APIUtil.extractURLsFromEndpointConfig(endpointConfigObj,
                                APIConstants.API_DATA_SANDBOX_ENDPOINTS, endpointURLs);
                        APIUtil.extractURLsFromEndpointConfig(endpointConfigObj,
                                APIConstants.ENDPOINT_PRODUCTION_FAILOVERS, endpointURLs);
                        APIUtil.extractURLsFromEndpointConfig(endpointConfigObj,
                                APIConstants.ENDPOINT_SANDBOX_FAILOVERS, endpointURLs);
                        for (String endpointURL : endpointURLs) {
                            APIUtil.validateRemoteURL(endpointURL, tenantDomain);
                        }
                    }
                    final Map<String, Object> endpointConfigMap =
                            (Map<String, Object>) endpointObject;

                    final APIDTOTypeWrapper apiDtoTypeWrapper = new APIDTOTypeWrapper(importedApiDTO);

                    PublisherCommonUtils.encryptEndpointSecurityOAuthCredentials(endpointConfigMap,
                            CryptoUtil.getDefaultCryptoUtil(), StringUtils.EMPTY, StringUtils.EMPTY, StringUtils.EMPTY,
                            StringUtils.EMPTY, apiDtoTypeWrapper);

                    PublisherCommonUtils.encryptEndpointSecurityApiKeyCredentials(endpointConfigMap,
                            CryptoUtil.getDefaultCryptoUtil(), StringUtils.EMPTY, StringUtils.EMPTY, apiDtoTypeWrapper);

                    final String backendDefinition = backend.getDefinition();

                    if (apiDtoTypeWrapper.getEndpointConfig() == null && endpointConfigMap != null) {
                        apiDtoTypeWrapper.setEndpointConfig(endpointConfigMap);
                    }

                    if (APIConstants.API_SUBTYPE_DIRECT_BACKEND.equals(subtype)) {
                        validationResponse = retrieveValidatedSwaggerDefinition(backendDefinition);

                        final API apiToAdd = PublisherCommonUtils
                                .prepareToCreateAPIByDTO(apiDtoTypeWrapper, apiProvider, userName, organization);
                        final boolean syncOperations = !apiDtoTypeWrapper.isOperationsEmpty();

                        importedApi = ApisApiServiceImplUtils.importAPIDefinition(
                                apiToAdd, apiProvider, organization, null, validationResponse, false, syncOperations);

                    } else {
                        validationResponse = new APIDefinitionValidationResponse();
                        validationResponse.setParser(new OAS3Parser());
                        validationResponse.setJsonContent(backendDefinition);
                        validationResponse.setContent(backendDefinition);
                        validationResponse.setValid(true);

                        final API apiToAdd = PublisherCommonUtils
                                .prepareToCreateAPIByDTO(apiDtoTypeWrapper, apiProvider, userName, organization);
                        final boolean syncOperations = !apiDtoTypeWrapper.isOperationsEmpty();

                        importedApi = ApisApiServiceImplUtils.importAPIDefinition(
                                apiToAdd, apiProvider, organization, null, validationResponse, false, syncOperations);
                    }
                } else {
                    importedApi = PublisherCommonUtils.addAPIWithGeneratedSwaggerDefinition(
                            new APIDTOTypeWrapper(importedApiDTO), ImportExportConstants.OAS_VERSION_3,
                            importedApiDTO.getProvider(), organization, null);
                }
            }

            apiProvider = RestApiCommonUtil.getLoggedInUserProvider();

            lifecycleActions = getLifeCycleActions(currentStatus, targetStatus);
            final int tenantId = APIUtil.getTenantId(userName);

            final ApiTypeWrapper wrappedApi = new ApiTypeWrapper(importedApi);
            if (!Boolean.TRUE.equals(preservePortalConfigurations)) {
                addDocumentation(extractedFolderPath, wrappedApi, apiProvider, organization);
            }

            addEndpointCertificates(extractedFolderPath, importedApi, apiProvider, tenantId);
            addClientCertificates(extractedFolderPath, apiProvider, new ApiTypeWrapper(importedApi),
                    APIConstants.API_KEY_TYPE_PRODUCTION, organization, overwrite, tenantId);
            addClientCertificates(extractedFolderPath, apiProvider, new ApiTypeWrapper(importedApi),
                    APIConstants.API_KEY_TYPE_SANDBOX, organization, overwrite, tenantId);

            if (!lifecycleActions.isEmpty()) {
                changeLifeCycleStatus(lifecycleActions, currentStatus, new ApiTypeWrapper(importedApi));
            }
            importedApi.setStatus(targetStatus);

            if (!Boolean.TRUE.equals(preservePortalConfigurations)) {
                addThumbnailImage(extractedFolderPath, wrappedApi, apiProvider);
            }

            if (!apiRevisionDeployments.isEmpty() && !StringUtils.equals(currentStatus, APIStatus.RETIRED.toString())) {

                final String importedAPIUuid = importedApi.getUuid();
                final APIRevision apiRevision = new APIRevision();
                apiRevision.setApiUUID(importedAPIUuid);
                apiRevision.setDescription("Revision created after importing the API");

                try {
                    revisionId = apiProvider.addAPIRevision(apiRevision, tenantDomain);
                    if (log.isDebugEnabled()) {
                        log.debug("A new revision has been created for API " + importedApi.getId().getApiName() + "_"
                                + importedApi.getId().getVersion());
                    }
                } catch (APIManagementException e) {
                    final long maxReached =
                            ExceptionCodes.from(ExceptionCodes.MAXIMUM_REVISIONS_REACHED).getErrorCode();
                    if (e.getErrorHandler().getErrorCode() == maxReached && Boolean.TRUE.equals(rotateRevision)) {
                        final String earliestRevisionUuid = apiProvider.getEarliestRevisionUUID(importedAPIUuid);
                        final List<APIRevisionDeployment> deploymentsList =
                                apiProvider.getAPIRevisionDeploymentList(earliestRevisionUuid);

                        apiProvider.undeployAPIRevisionDeployment(
                                importedAPIUuid, earliestRevisionUuid, deploymentsList, organization, false);
                        apiProvider.deleteAPIRevision(importedAPIUuid, earliestRevisionUuid, tenantDomain);
                        revisionId = apiProvider.addAPIRevision(apiRevision, tenantDomain);

                        if (log.isDebugEnabled()) {
                            log.debug("Revision ID: " + earliestRevisionUuid + " has been undeployed from "
                                    + deploymentsList.size() + " gateway environments and created a new revision ID: "
                                    + revisionId + " for API " + importedApi.getId().getApiName() + "_"
                                    + importedApi.getId().getVersion());
                        }
                    } else {
                        throw new APIManagementException(
                                "Error occurred while creating a new revision for the API: "
                                        + importedApi.getId().getApiName(), e);
                    }
                }
                apiProvider.deployAPIRevision(importedAPIUuid, revisionId, apiRevisionDeployments, organization,
                        importedApi.isInitiatedFromGateway());
                if (log.isDebugEnabled()) {
                    log.debug("API: " + importedApi.getId().getApiName() + "_" + importedApi.getId().getVersion()
                            + " was deployed in " + apiRevisionDeployments.size() + " gateway environments.");
                }
            } else {
                if (log.isInfoEnabled()) {
                    log.info("Valid deployment environments were not found for the imported artifact. "
                            + "Only working copy was updated and not deployed in any of the gateway environments.");
                }
            }
            return new ImportedAPIDTO(importedApi, revisionId);
        } catch (CryptoException | IOException e) {
            throw new APIManagementException("Error while reading meta information from path: " + extractedFolderPath,
                    e, ExceptionCodes.ERROR_READING_META_DATA);
        } catch (FaultGatewaysException e) {
            throw new APIManagementException("Error while updating MCP Server: " + importedApiDTO.getName(), e);
        } catch (APIMgtAuthorizationFailedException e) {
            throw new APIManagementException("Please enable preserveProvider property for cross tenant import.", e,
                    ExceptionCodes.TENANT_MISMATCH);
        } catch (ParseException e) {
            throw new APIManagementException("Error while parsing the swagger definition",
                    ExceptionCodes.JSON_PARSE_ERROR);
        } catch (APIManagementException e) {
            String errorMessage = "Error while importing API: ";
            if (importedApi != null) {
                errorMessage += importedApi.getId().getApiName() + StringUtils.SPACE + APIConstants.API_DATA_VERSION
                        + ": " + importedApi.getId().getVersion();
            } else if (e.getMessage().contains(ExceptionCodes.API_CONTEXT_MALFORMED_EXCEPTION.getErrorMessage())) {
                throw new APIManagementException("Error while importing API: " + e.getMessage(),
                        ExceptionCodes.from(ExceptionCodes.API_CONTEXT_MALFORMED_EXCEPTION, e.getMessage()));
            }
            // Carry the original error handler forward. Otherwise every import failure is reported as a generic
            // server error, hiding the actual reason (for example a referenced API missing in this environment).
            ErrorHandler errorHandler = e.getErrorHandler() != null
                    ? e.getErrorHandler()
                    : ExceptionCodes.INTERNAL_ERROR;
            throw new APIManagementException(errorMessage + StringUtils.SPACE + e.getMessage(), e, errorHandler);
        }
    }

    /**
     * This method updates the UUIDs of the APIs referenced by an MCP Server, when the referenced APIs are already
     * inside APIM. The exported artifact carries the UUID of the source environment, which does not resolve in
     * another environment, hence the referenced API is looked up by its name and version.
     *
     * @param importedMCPServerDTO MCP Server DTO
     * @param apiProvider          API Provider
     * @param currentTenantDomain  Current tenant domain
     * @param organization         Identifier of the organization
     * @throws APIManagementException If failed when checking the existence of an API
     */
    private static void updateReferencedApiUuids(MCPServerDTO importedMCPServerDTO, APIProvider apiProvider,
                                                 String currentTenantDomain, String organization)
            throws APIManagementException {

        if (importedMCPServerDTO.getOperations() == null) {
            return;
        }
        for (MCPServerOperationDTO operation : importedMCPServerDTO.getOperations()) {
            APIOperationMappingDTO apiOperationMapping = operation.getApiOperationMapping();
            // The name and the version are the key the referenced API is looked up by. When they are not available,
            // the UUID carried by the artifact is left untouched and resolved as before.
            if (apiOperationMapping == null || StringUtils.isBlank(apiOperationMapping.getApiName())
                    || StringUtils.isBlank(apiOperationMapping.getApiVersion())) {
                continue;
            }
            API referencedApi = retrieveApiToOverwrite(apiOperationMapping.getApiName(),
                    apiOperationMapping.getApiVersion(), currentTenantDomain, apiProvider, Boolean.TRUE, organization);
            if (referencedApi != null) {
                apiOperationMapping.setApiId(referencedApi.getUuid());
            }
        }
    }

    /**
     * This method will extract out the API policies from the URL template.
     *
     * @param operationsDTO       The policy enforcement information
     * @param extractedFolderPath Extracted folder path of the API project
     * @param apiUUID             If this is an already existing API, the uuid of that API. If not, this will be null
     * @param tenantDomain        Tenant domain
     * @param apiType             Type of the API
     * @param provider            Api provider object
     * @return Map of extracted operation policies
     * @throws APIManagementException If there is an error in extracting process
     * @deprecated Use
     *         {@link #extractValidateAndDropOperationPoliciesFromURITemplate(List, String, API, String, String,
     *         APIProvider)} instead
     */
    @Deprecated
    public static Map<String, List<OperationPolicy>> extractValidateAndDropOperationPoliciesFromURITemplate
    (List<APIOperationsDTO> operationsDTO, String extractedFolderPath, String apiUUID, String tenantDomain,
     String apiType, APIProvider provider) throws APIManagementException {

        Map<String, List<OperationPolicy>> operationPoliciesMap = new HashMap<>();
        for (APIOperationsDTO dto : operationsDTO) {
            String key = dto.getVerb() + ":" + dto.getTarget();
            List<OperationPolicy> operationPolicies =
                    OperationPolicyMappingUtil.fromDTOToAPIOperationPoliciesList(dto.getOperationPolicies());
            Map<String, OperationPolicySpecification> visitedPoliciesMap = new HashMap<>();
            for (OperationPolicy policy : operationPolicies) {
                validateAndProcessAppliedPolicy(policy, visitedPoliciesMap, extractedFolderPath, apiUUID, provider,
                        tenantDomain, apiType, null);
            }
            if (!operationPolicies.isEmpty()) {
                operationPoliciesMap.put(key, operationPolicies);
            }
            dto.setOperationPolicies(null);
        }
        return operationPoliciesMap;
    }

    /**
     * This method will extract out the API policies from the URL template.
     *
     * @param operationsDTO       The policy enforcement information
     * @param extractedFolderPath Extracted folder path of the API project
     * @param targetApi           Existing API object if the API is already existing, otherwise null
     * @param tenantDomain        Tenant domain
     * @param apiType             Type of the API
     * @param provider            Api provider object
     * @return Map of extracted operation policies
     * @throws APIManagementException If there is an error in extracting process
     */
    public static Map<String, List<OperationPolicy>> extractValidateAndDropOperationPoliciesFromURITemplate
    (List<APIOperationsDTO> operationsDTO, String extractedFolderPath, API targetApi, String tenantDomain,
            String apiType, APIProvider provider) throws APIManagementException {
        String targetAPIUuid = (targetApi != null) ? targetApi.getUuid() : null;
        Map<String, List<OperationPolicy>> operationPoliciesMap = new HashMap<>();
        for (APIOperationsDTO dto : operationsDTO) {
            String key = dto.getVerb() + ":" + dto.getTarget();
            List<OperationPolicy> operationPolicies =
                    OperationPolicyMappingUtil.fromDTOToAPIOperationPoliciesList(dto.getOperationPolicies());

            // Get the existing list of policies to preserve existing values in secret parameter scenarios
            List<OperationPolicy> existingPoliciesList = null;
            if (targetApi != null && targetApi.getUriTemplates() != null) {
                for (URITemplate existingUriTemplate : targetApi.getUriTemplates()) {
                    if (existingUriTemplate.getHTTPVerb().equals(dto.getVerb()) &&
                            existingUriTemplate.getUriTemplate().equals(dto.getTarget())) {
                        existingPoliciesList = existingUriTemplate.getOperationPolicies();
                        break;
                    }
                }
            }

            // Validate and process the policies. Secret parameter values will be encrypted during this
            Map<String, OperationPolicySpecification> visitedPoliciesMap = new HashMap<>();
            for (OperationPolicy policy : operationPolicies) {
                validateAndProcessAppliedPolicy(policy, visitedPoliciesMap, extractedFolderPath, targetAPIUuid,
                        provider, tenantDomain, apiType, existingPoliciesList);
            }
            if (!operationPolicies.isEmpty()) {
                operationPoliciesMap.put(key, operationPolicies);
            }
            dto.setOperationPolicies(null);
        }
        return operationPoliciesMap;
    }


    /**
     * This method is used to extract, validate and drop the policies from the API object as to record policy mapping,
     * we need API UUID. API will be created without policies and after that API will be updated.
     *
     * @param importedApiDTO      API DTO of the importing API
     * @param extractedFolderPath Location of the extracted folder of the API
     * @param apiUUID             UUID of the API
     * @param tenantDomain        Tenant domain
     * @param apiType             Type of the API
     * @param provider            API Provider
     * @return List of policies
     * @throws APIManagementException If an error occurs while extracting, validating or dropping the policies
     * @deprecated Use
     *         {@link #extractValidateAndDropAPIPoliciesFromAPI(APIDTO, String, API, String, String, APIProvider)}
     *         instead.
     */
    @Deprecated
    public static List<OperationPolicy> extractValidateAndDropAPIPoliciesFromAPI(APIDTO importedApiDTO,
                                                                                 String extractedFolderPath,
                                                                                 String apiUUID, String tenantDomain,
                                                                                 String apiType,
                                                                                 APIProvider provider)
            throws APIManagementException {

        List<OperationPolicy> apiPoliciesList = new ArrayList<>();
        if (importedApiDTO.getApiPolicies() != null) {
            apiPoliciesList = OperationPolicyMappingUtil
                    .fromDTOToAPIOperationPoliciesList(importedApiDTO.getApiPolicies());
            Map<String, OperationPolicySpecification> visitedPoliciesMap = new HashMap<>();
            for (OperationPolicy policy : apiPoliciesList) {
                validateAndProcessAppliedPolicy(policy, visitedPoliciesMap, extractedFolderPath, apiUUID, provider,
                        tenantDomain, apiType, null);
            }

        }
        importedApiDTO.setApiPolicies(null);
        return apiPoliciesList;
    }

    /**
     * This method is used to extract, validate and drop the policies from the API object as to record policy mapping,
     * we need API UUID. API will be created without policies and after that API will be updated.
     *
     * @param importedApiDTO      API DTO of the importing API
     * @param extractedFolderPath Location of the extracted folder of the API
     * @param targetApi           Existing API object if the API is already existing, otherwise null
     * @param tenantDomain        Tenant domain
     * @param apiType             Type of the API
     * @param provider            API Provider
     * @return List of policies
     * @throws APIManagementException If an error occurs while extracting, validating or dropping the policies
     */
    public static List<OperationPolicy> extractValidateAndDropAPIPoliciesFromAPI(APIDTO importedApiDTO,
            String extractedFolderPath, API targetApi, String tenantDomain, String apiType, APIProvider provider)
            throws APIManagementException {

        String targetApiUuid = (targetApi != null) ? targetApi.getUuid() : null;
        List<OperationPolicy> apiPoliciesList = new ArrayList<>();
        if (importedApiDTO.getApiPolicies() != null) {
            apiPoliciesList = OperationPolicyMappingUtil
                    .fromDTOToAPIOperationPoliciesList(importedApiDTO.getApiPolicies());
            Map<String, OperationPolicySpecification> visitedPoliciesMap = new HashMap<>();

            // Get the existing list of policies to preserve existing values in secret parameter scenarios
            List<OperationPolicy> existingPoliciesList = targetApi != null ? targetApi.getApiPolicies() : null;

            for (OperationPolicy policy : apiPoliciesList) {
                validateAndProcessAppliedPolicy(policy, visitedPoliciesMap, extractedFolderPath, targetApiUuid,
                        provider, tenantDomain, apiType, existingPoliciesList);
            }

        }
        importedApiDTO.setApiPolicies(null);
        return apiPoliciesList;
    }

    /**
     * This method is used to validate an applied API policy for an API. It will validate the Applied policy's
     * enforcement information with policy specification. First policy specifications exists in the project will be
     * considered and if it is not found, existing policies will be considered.
     *
     * @param appliedPolicy       The policy enforcement information
     * @param extractedFolderPath Extracted folder path of the API project
     * @param apiUUID             If this is an already existing API, the uuid of that API. If not, this will be null
     * @param provider            Api provider object
     * @param tenantDomain        Tenant domain
     * @param apiType             Type of the API.
     * @throws APIManagementException If there is an error in validating applied policy
     * @deprecated Use
     *         {@link #validateAndProcessAppliedPolicy (OperationPolicy, Map, String, String, APIProvider, String,
     *         String, List)} instead.
     */
    @Deprecated
    public static void validateAppliedPolicy(OperationPolicy appliedPolicy,
                                             Map<String, OperationPolicySpecification> visitedPoliciesMap,
                                             String extractedFolderPath, String apiUUID, APIProvider provider,
                                             String tenantDomain, String apiType)
            throws APIManagementException {
        validateAndProcessAppliedPolicy(appliedPolicy, visitedPoliciesMap, extractedFolderPath, apiUUID, provider,
                tenantDomain, apiType, null);
    }

    /**
     * This method is used to validate an applied API policy for an API. It will validate the Applied policy's
     * enforcement information with policy specification. First policy specifications exists in the project will be
     * considered and if it is not found, existing policies will be considered.
     *
     * @param appliedPolicy       The policy enforcement information
     * @param extractedFolderPath Extracted folder path of the API project
     * @param apiUUID             If this is an already existing API, the uuid of that API. If not, this will be null
     * @param provider            Api provider object
     * @param tenantDomain        Tenant domain
     * @param apiType             Type of the API.
     * @param existingPoliciesList The list of existing policies for the API. This is used to preserve the values in
     *                             secret parameter scenarios.
     * @throws APIManagementException If there is an error in validating applied policy
     */
    public static void validateAndProcessAppliedPolicy(OperationPolicy appliedPolicy,
                                             Map<String, OperationPolicySpecification> visitedPoliciesMap,
                                             String extractedFolderPath, String apiUUID, APIProvider provider,
                                             String tenantDomain, String apiType,
                                             List<OperationPolicy> existingPoliciesList)
            throws APIManagementException {

        String policyDirectory = extractedFolderPath + File.separator + ImportExportConstants.POLICIES_DIRECTORY;
        appliedPolicy.setPolicyId(null);
        String policyType = appliedPolicy.getPolicyType();
        String policyFileName = APIUtil.getOperationPolicyFileName(appliedPolicy.getPolicyName(),
                appliedPolicy.getPolicyVersion(), policyType);
        OperationPolicySpecification policySpec = null;

        if (visitedPoliciesMap.containsKey(policyFileName)) {
            policySpec = visitedPoliciesMap.get(policyFileName);
        }

        if (policySpec == null) {
            // First we check whether the policy is updated with the policy file in the API project
            policySpec = getOperationPolicySpecificationFromFile(policyDirectory, policyFileName);
        }

        if (policySpec == null && apiUUID != null) {
            // if policy is not found in the project, policy can be referenced from an existing policy.
            if (policyType == null || ImportExportConstants.POLICY_TYPE_API.equalsIgnoreCase(policyType)) {
                // if policy type is 'api' or not specified, then search API specific operation policies
                OperationPolicyData policyData =
                        provider.getAPISpecificOperationPolicyByPolicyName(appliedPolicy.getPolicyName(),
                                appliedPolicy.getPolicyVersion(), apiUUID, null, tenantDomain, false);
                if (policyData != null) {
                    policySpec = policyData.getSpecification();
                    appliedPolicy.setPolicyId(policyData.getPolicyId());
                }
            }
        }

        if (policySpec == null) {
            if (policyType == null || ImportExportConstants.POLICY_TYPE_COMMON.equalsIgnoreCase(policyType)) {
                // if policy type is 'common' or not specified, then search common operation policies
                OperationPolicyData policyData =
                        provider.getCommonOperationPolicyByPolicyName(appliedPolicy.getPolicyName(),
                                appliedPolicy.getPolicyVersion(), tenantDomain, false);
                if (policyData != null) {
                    policySpec = policyData.getSpecification();
                    appliedPolicy.setPolicyId(policyData.getPolicyId());
                }
            }
        }

        if (policySpec == null) {
            // As the last option, we check whether the policy is updated with the policy file,
            // which has a name containing no special characters in the API project.
            policySpec = getOperationPolicySpecificationFromFile(policyDirectory, APIUtil.getOperationPolicyFileName(
                    appliedPolicy.getPolicyName().replaceAll(APIConstants.POLICY_FILENAME_INVALID_CHARS_REGEX, ""),
                    appliedPolicy.getPolicyVersion(), policyType));
        }

        if (policySpec != null) {
            // if a policy specification is found, we need to validate the policy applied parameters.
            provider.validateAppliedPolicyWithSpecification(policySpec, appliedPolicy, apiType);
            // Process the secret type policy parameters
            provider.processSecretPolicyParameters(policySpec, appliedPolicy, existingPoliciesList);
            if (log.isDebugEnabled()) {
                log.debug("The applied policy " + appliedPolicy.getPolicyName()
                        + " has been validated properly with the policy parameters.");
            }
        } else {
            // If still the policy specification is not found, user has used a wrong policy name
            throw new APIManagementException("Invalid API policy added as " + policyFileName,
                    ExceptionCodes.INVALID_OPERATION_POLICY);
        }
    }

    /**
     * This method is used to drop any existing API endpoints of the API.
     *
     * @param api      API object
     * @param provider API Provider
     * @throws APIManagementException If an error occurs while dropping the API endpoints
     */
    private static void dropAPIEndpoints(API api, APIProvider provider) throws APIManagementException {
        provider.deleteAPIPrimaryEndpointMappings(api.getUuid());
        provider.deleteAPIEndpointsByApiUUID(api.getUuid());
    }

    /**
     * This method is used to populate the API with endpoints.
     *
     * @param api                 API object
     * @param provider            API Provider
     * @param extractedFolderPath Extracted folder path of the API project
     * @param organization        Organization
     * @throws APIManagementException If an error occurs while populating the API with endpoints
     */
    public static void populateAPIWithEndpoints(API api, APIProvider provider, String extractedFolderPath,
            String organization) throws APIManagementException {

        String apiUUID = api.getUuid();
        String tenantDomain = RestApiCommonUtil.getLoggedInUserTenantDomain();
        if (log.isDebugEnabled()) {
            log.debug("Populating API: " + apiUUID + " with endpoints");
        }
        try {
            // Retrieve endpoints from artifact
            String jsonContent = getFileContentAsJson(
                    extractedFolderPath + ImportExportConstants.API_ENDPOINTS_FILE_LOCATION);
            if (jsonContent == null) {
                return;
            } else {
                JsonElement endpointsJson = new JsonParser().parse(jsonContent).getAsJsonObject()
                        .get(APIConstants.DATA);
                if (endpointsJson == null || endpointsJson.isJsonNull()) {
                    if (log.isDebugEnabled()) {
                        log.debug("No API endpoints found in the API endpoints file");
                    }
                } else {
                    // Retrieving the field "data"
                    JsonArray endpoints = endpointsJson.getAsJsonArray();
                    for (JsonElement endpointElement : endpoints) {
                        JsonObject endpointObj = endpointElement.getAsJsonObject();
                        // Gson reads numbers in the endpoint config as decimals, which Synapse rejects as integers
                        JsonElement endpointConfigElement = endpointObj.get(ImportExportConstants.ENDPOINT_CONFIG);
                        if (endpointConfigElement != null && endpointConfigElement.isJsonObject()) {
                            convertNumericValuesInEndpoints(endpointConfigElement.getAsJsonObject());
                        }
                        APIEndpointInfo apiEndpointInfo = new Gson().fromJson(endpointObj, APIEndpointInfo.class);
                        String endpointUUID = apiEndpointInfo.getId();

                        // An imported archive must meet the same policy as an endpoint created through the API.
                        // Validated here so a rejection is not reported as an encryption failure.
                        validateRemoteEndpointURLs(apiEndpointInfo.getEndpointConfig(), tenantDomain);

                        try {
                            if (log.isDebugEnabled()) {
                                log.debug("Processing endpoint with UUID: " + endpointUUID + " for API: " + apiUUID);
                            }
                            Map endpointConfig = apiEndpointInfo.getEndpointConfig();
                            if (endpointConfig != null) {
                                // Encrypt endpoint security credentials
                                PublisherCommonUtils.encryptApiKeyInternal(endpointConfig,
                                        CryptoUtil.getDefaultCryptoUtil(), StringUtils.EMPTY, StringUtils.EMPTY,
                                        apiEndpointInfo::setEndpointConfig);
                                if (log.isDebugEnabled()) {
                                    log.debug(
                                            "Successfully encrypted endpoint security credentials for endpoint: " +
                                                    endpointUUID);
                                }
                            }
                        } catch (APIManagementException | CryptoException e) {
                            throw new APIManagementException(
                                    "Error while encrypting endpoint security credentials for endpoint: " +
                                            endpointUUID + " of API: " + apiUUID,
                                    e, ExceptionCodes.from(ExceptionCodes.ERROR_ENCRYPTING_ENDPOINT_SECURITY,
                                    endpointUUID));
                        }

                        try {
                            String createdEndpointUUID = provider.addAPIEndpoint(apiUUID, apiEndpointInfo,
                                    organization);
                            if (log.isDebugEnabled()) {
                                log.debug(
                                        "Successfully added endpoint with UUID: " + createdEndpointUUID +
                                                " for API: " + apiUUID);
                            }
                        } catch (APIManagementException e) {
                            throw new APIManagementException("Error while adding API Endpoint with ID: " + endpointUUID,
                                    e, ExceptionCodes.from(ExceptionCodes.ERROR_ADDING_API_ENDPOINT, endpointUUID));
                        }
                    }
                }

            }
        } catch (IOException e) {
            throw new APIManagementException("Error while reading API endpoints from path: " + extractedFolderPath, e,
                    ExceptionCodes.ERROR_READING_API_ENDPOINTS_FILE);
        } catch (APIManagementException e) {
            // Carry the original error handler forward. Otherwise every failure is reported as a generic
            // server error, hiding the actual reason (for example an endpoint URL refused by policy).
            ErrorHandler errorHandler = e.getErrorHandler() != null
                    ? e.getErrorHandler()
                    : ExceptionCodes.ERROR_ADDING_API_ENDPOINTS;
            throw new APIManagementException("Error while adding API endpoints to API: " + apiUUID, e, errorHandler);
        }
    }

    /**
     * Validates every production and sandbox URL in an endpoint configuration against the network access control
     * policy. Templated hosts and non-resolvable schemes are skipped inside
     * {@link APIUtil#validateRemoteURL(String, String)}.
     *
     * @param endpointConfig the endpoint configuration map, may be null
     * @param tenantDomain   tenant domain used to load tenant-level policy
     * @throws APIManagementException if a URL is malformed or blocked by an access control policy
     */
    private static void validateRemoteEndpointURLs(Map endpointConfig, String tenantDomain)
            throws APIManagementException {

        if (endpointConfig == null) {
            return;
        }
        org.json.JSONObject endpointConfigObj = new org.json.JSONObject(endpointConfig);
        if (APIConstants.ENDPOINT_TYPE_DEFAULT.equalsIgnoreCase(
                endpointConfigObj.optString(APIConstants.API_ENDPOINT_CONFIG_PROTOCOL_TYPE))) {
            return;
        }
        ArrayList<String> endpointURLs = new ArrayList<>();
        APIUtil.extractURLsFromEndpointConfig(endpointConfigObj, APIConstants.API_DATA_PRODUCTION_ENDPOINTS,
                endpointURLs);
        APIUtil.extractURLsFromEndpointConfig(endpointConfigObj, APIConstants.API_DATA_SANDBOX_ENDPOINTS,
                endpointURLs);
        APIUtil.extractURLsFromEndpointConfig(endpointConfigObj, APIConstants.ENDPOINT_PRODUCTION_FAILOVERS,
                endpointURLs);
        APIUtil.extractURLsFromEndpointConfig(endpointConfigObj, APIConstants.ENDPOINT_SANDBOX_FAILOVERS,
                endpointURLs);
        for (String endpointURL : endpointURLs) {
            APIUtil.validateRemoteURL(endpointURL, tenantDomain);
        }
    }

    /**
     * This method retrieves the MCP Server backends from the extracted folder path.
     *
     * @param extractedFolderPath The path where the API project is extracted
     * @return List of Backend objects representing the MCP Server backends
     * @throws APIManagementException If an error occurs while reading the API endpoints file
     */
    private static List<Backend> getMCPServerBackends(String extractedFolderPath) throws APIManagementException {

        List<Backend> backendList = new ArrayList<>();
        try {
            String jsonContent = getFileContentAsJson(
                    extractedFolderPath + ImportExportConstants.BACKENDS_FILE_LOCATION);
            if (jsonContent != null) {
                JsonElement backendJson = new JsonParser().parse(jsonContent).getAsJsonObject().get(APIConstants.DATA);
                if (backendJson == null || backendJson.isJsonNull()) {
                    if (log.isDebugEnabled()) {
                        log.debug("No API endpoints found in the API endpoints file");
                    }
                    return backendList;
                } else {
                    JsonArray backends = backendJson.getAsJsonArray();
                    for (JsonElement endpointElement : backends) {
                        JsonObject backendObj = endpointElement.getAsJsonObject();
                        Backend backend = new Gson().fromJson(backendObj, Backend.class);
                        backendList.add(backend);
                    }
                }
            }
        } catch (IOException e) {
            throw new APIManagementException("Error while reading API endpoints from path: " + extractedFolderPath, e,
                    ExceptionCodes.ERROR_READING_API_ENDPOINTS_FILE);
        }
        return backendList;
    }

    /**
     * Method is used to Update the Custom Backend of the API
     *
     * @param api                 API Object
     * @param extractedFolderPath Extracted folder path
     * @param apiProvider         API Provider
     * @throws APIManagementException Throws an error occurs while reading the sequence as an Input Stream
     */
    public static void updateAPIWithCustomBackend(API api, String extractedFolderPath, APIProvider apiProvider)
            throws APIManagementException {
        String customBackendDir = extractedFolderPath + File.separator + ImportExportConstants.CUSTOM_BACKEND_DIRECTORY;
        if (api != null && !StringUtils.isEmpty(api.getEndpointConfig())) {
            JsonObject endpointConfig = JsonParser.parseString(api.getEndpointConfig()).getAsJsonObject();

            if (endpointConfig != null) {
                if (endpointConfig.get("sandbox") != null) {
                    String seqFile = endpointConfig.get("sandbox").getAsString();
                    String seqId = UUID.randomUUID().toString();
                    String seq = APIUtil.getCustomBackendSequence(customBackendDir, seqFile, ".xml");
                    if (!StringUtils.isEmpty(seqFile) && !seqFile.contains(
                            APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION_XML)) {
                        seqFile = seqFile + APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION_XML;
                    }
                    if (seq != null) {
                        apiProvider.updateCustomBackend(api.getUuid(), APIConstants.API_KEY_TYPE_SANDBOX, seq, seqFile,
                                seqId);
                    }
                }
                if (endpointConfig.get("production") != null) {
                    String seqFile = endpointConfig.get("production").getAsString();
                    String seqId = UUID.randomUUID().toString();
                    String seq = APIUtil.getCustomBackendSequence(customBackendDir, seqFile, ".xml");
                    if (!StringUtils.isEmpty(seqFile) && !seqFile.contains(
                            APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION_XML)) {
                        seqFile = seqFile + APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION_XML;
                    }
                    if (seq != null) {
                        apiProvider.updateCustomBackend(api.getUuid(), APIConstants.API_KEY_TYPE_PRODUCTION, seq,
                                seqFile, seqId);
                    }
                }
            }
        }
    }

    /**
     * This method is used to populate uri template of the API with API Level Policies and Operation Level Policies.
     *
     * @param api                       The API object
     * @param provider                  Provider
     * @param extractedFolderPath       Folder path of the API project
     * @param operationLevelPoliciesMap Map of enforced operation level policies
     * @param apiLevelPoliciesList      Map of enforced API level policies
     * @param tenantDomain              Tenant domain
     * @throws APIManagementException If there is an error in validating applied policy
     */
    public static void populateAPIWithPolicies(API api, APIProvider provider, String extractedFolderPath,
                                               Map<String, List<OperationPolicy>> operationLevelPoliciesMap,
                                               List<OperationPolicy> apiLevelPoliciesList,
                                               String tenantDomain) throws APIManagementException {

        String policyDirectory = extractedFolderPath + File.separator + ImportExportConstants.POLICIES_DIRECTORY;
        Map<String, String> importedPolicies = new HashMap<>();
        Set<URITemplate> uriTemplates = api.getUriTemplates();
        for (URITemplate uriTemplate : uriTemplates) {
            String key = uriTemplate.getHTTPVerb() + ":" + uriTemplate.getUriTemplate();
            if (operationLevelPoliciesMap.containsKey(key)) {
                List<OperationPolicy> operationPolicies = operationLevelPoliciesMap.get(key);
                if (operationPolicies != null && !operationPolicies.isEmpty()) {
                    uriTemplate.setOperationPolicies(findOrImportPolicy(operationPolicies, importedPolicies,
                            policyDirectory, tenantDomain, api, provider));
                }
            } else {
                // If the imported API does not contain operation policies attached to this uriTemplate, we have to
                // remove any existing policies
                uriTemplate.setOperationPolicies(null);
            }
        }
        api.setUriTemplates(uriTemplates);

        if (!apiLevelPoliciesList.isEmpty()) {
            api.setApiPolicies(findOrImportPolicy(apiLevelPoliciesList, importedPolicies, policyDirectory,
                    tenantDomain, api, provider));
        }
    }

    /**
     * This method is used to validate the provided policy list and return the validated list.
     *
     * @param policiesList     List of policies
     * @param importedPolicies Imported policies
     * @param policyDirectory  Path of the policy directory
     * @param tenantDomain     Tenant domain
     * @param api              API object
     * @param provider         API provider
     * @return List of validated policies
     * @throws APIManagementException If an error occurs while validating the policies
     */
    public static List<OperationPolicy> findOrImportPolicy(List<OperationPolicy> policiesList,
                                                           Map<String, String> importedPolicies,
                                                           String policyDirectory, String tenantDomain, API api,
                                                           APIProvider provider) throws APIManagementException {

        List<OperationPolicy> validatedOperationPolicies = new ArrayList<>();
        for (OperationPolicy policy : policiesList) {
            boolean policyImported = false;
            String policyType = policy.getPolicyType();
            try {
                String policyFileName = APIUtil.getOperationPolicyFileName(policy.getPolicyName(),
                        policy.getPolicyVersion(), policyType);
                String policyID = null;
                if (!importedPolicies.containsKey(policyFileName)) {
                    OperationPolicySpecification policySpec =
                            getOperationPolicySpecificationFromFile(policyDirectory, policyFileName);
                    if (policySpec == null) {
                        policySpec = getOperationPolicySpecificationFromFile(policyDirectory,
                                APIUtil.getOperationPolicyFileName(policy.getPolicyName()
                                                .replaceAll(APIConstants.POLICY_FILENAME_INVALID_CHARS_REGEX, ""),
                                        policy.getPolicyVersion(), policyType));
                    }
                    if (policySpec != null) {
                        OperationPolicyData operationPolicyData = new OperationPolicyData();
                        operationPolicyData.setSpecification(policySpec);
                        operationPolicyData.setOrganization(tenantDomain);
                        operationPolicyData.setApiUUID(api.getUuid());

                        OperationPolicyDefinition synapseDefinition =
                                APIUtil.getOperationPolicyDefinitionFromFile(policyDirectory,
                                        policyFileName, APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION);
                        // Synapse definition files can be either in .j2 or .xml format
                        if (synapseDefinition == null) {
                            synapseDefinition = APIUtil.getOperationPolicyDefinitionFromFile(policyDirectory,
                                    policyFileName, APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION_XML);
                        }
                        // If the policy definition is still null, definition name is checked after removal of special
                        // characters
                        if (synapseDefinition == null) {
                            String sanitizedPolicyName = policyFileName
                                    .replaceAll(APIConstants.POLICY_FILENAME_INVALID_CHARS_REGEX, "");
                            synapseDefinition = APIUtil.getOperationPolicyDefinitionFromFile(policyDirectory,
                                    sanitizedPolicyName, APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION);
                            if (synapseDefinition == null) {
                                synapseDefinition = APIUtil.getOperationPolicyDefinitionFromFile(policyDirectory,
                                        sanitizedPolicyName, APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION_XML);
                            }
                        }
                        if (synapseDefinition != null) {
                            synapseDefinition.setGatewayType(OperationPolicyDefinition.GatewayType.Synapse);
                            operationPolicyData.setSynapsePolicyDefinition(synapseDefinition);
                        }
                        OperationPolicyDefinition ccDefinition =
                                APIUtil.getOperationPolicyDefinitionFromFile(policyDirectory,
                                        policyFileName, APIConstants.CC_POLICY_DEFINITION_EXTENSION);
                        if (ccDefinition != null) {
                            ccDefinition
                                    .setGatewayType(OperationPolicyDefinition.GatewayType.ChoreoConnect);
                            operationPolicyData.setCcPolicyDefinition(ccDefinition);
                        }
                        operationPolicyData.setMd5Hash(
                                APIUtil.getHashOfOperationPolicy(operationPolicyData));
                        policyID = provider.importOperationPolicyOfGivenType(operationPolicyData,
                                policyType, tenantDomain);
                        importedPolicies.put(policyFileName, policyID);
                        policyImported = true;
                    } else {
                        // Check whether the policy has been referenced
                        OperationPolicyData policyData = null;
                        if (policyType == null
                                || ImportExportConstants.POLICY_TYPE_API.equalsIgnoreCase(policyType)) {
                            policyData = provider.getAPISpecificOperationPolicyByPolicyName(policy.getPolicyName(),
                                    policy.getPolicyVersion(), api.getUuid(), null,
                                    tenantDomain, false);
                        }
                        if (policyData != null) {
                            OperationPolicySpecification policySpecification = policyData.
                                    getSpecification();
                            if (provider.validateAppliedPolicyWithSpecification(policySpecification,
                                    policy, api.getType())) {
                                policy.setPolicyId(policyData.getPolicyId());
                                validatedOperationPolicies.add(policy);
                                if (log.isDebugEnabled()) {
                                    log.debug("Policy was referenced and an API specific policy is" +
                                            " found for " + policy.getPolicyName() + "_"
                                            + policy.getPolicyName());
                                }
                            }
                        } else {
                            OperationPolicyData commonPolicyData = null;
                            if (policyType == null ||
                                    ImportExportConstants.POLICY_TYPE_COMMON.equalsIgnoreCase(policyType)) {
                                commonPolicyData = provider.getCommonOperationPolicyByPolicyName(policy.getPolicyName(),
                                        policy.getPolicyVersion(), tenantDomain,
                                        false);
                            }
                            if (commonPolicyData != null) {
                                log.info(commonPolicyData.getPolicyId());
                                // A common policy is found for specified policy. This will be validated
                                // according to the provided attributes and added to API policy list
                                OperationPolicySpecification commonPolicySpec = commonPolicyData.
                                        getSpecification();
                                if (provider.validateAppliedPolicyWithSpecification(commonPolicySpec,
                                        policy, api.getType())) {
                                    policy.setPolicyId(commonPolicyData.getPolicyId());
                                    validatedOperationPolicies.add(policy);
                                    if (log.isDebugEnabled()) {
                                        log.debug("Policy was referenced and a common policy is found " +
                                                "for " + policy.getPolicyName() + "_"
                                                + policy.getPolicyName());
                                    }
                                }
                            }
                        }
                    }
                } else {
                    policyID = importedPolicies.get(policyFileName);
                    policyImported = true;
                }
                if (policyImported && policyID != null) {
                    policy.setPolicyId(policyID);
                    validatedOperationPolicies.add(policy);
                }
            } catch (APIManagementException e) {
                log.error("An error occurred when validating the policy "
                        + policy.getPolicyName() + "_" + policy.getPolicyVersion(), e);

                throw new APIManagementException("An error occurred when validating the policy"
                        + policy.getPolicyName() + "_" + policy.getPolicyVersion(),
                        ExceptionCodes.ERROR_VALIDATING_API_POLICY);
            }
        }
        return validatedOperationPolicies;
    }

    public static OperationPolicySpecification getOperationPolicySpecificationFromFile(String extractedFolderPath,
                                                                                       String policyName)
            throws APIManagementException {

        try {
            String jsonContent = getFileContentAsJson(extractedFolderPath + File.separator + policyName);
            if (jsonContent == null) {
                return null;
            }
            // Retrieving the field "data" in deployment_environments.yaml
            JsonElement configElement = new JsonParser().parse(jsonContent).getAsJsonObject().get(APIConstants.DATA);
            return APIUtil.getValidatedOperationPolicySpecification(configElement.toString());
        } catch (IOException e) {
            throw new APIManagementException("Error while reading policy specification info from path: "
                    + extractedFolderPath, e, ExceptionCodes.ERROR_READING_META_DATA);
        }
    }

    /**
     * Check whether an advertise only API
     *
     * @param importedApiDTO API DTO to import
     */
    public static boolean isAdvertiseOnlyAPI(APIDTO importedApiDTO) {

        if (importedApiDTO.getAdvertiseInfo() != null && importedApiDTO.getAdvertiseInfo().isAdvertised() == null) {
            importedApiDTO.getAdvertiseInfo().setAdvertised(Boolean.FALSE);
        }
        return importedApiDTO.getAdvertiseInfo() != null && importedApiDTO.getAdvertiseInfo().isAdvertised();
    }

    /**
     * Check whether an advertise only API
     *
     * @param importedApiDTO API DTO to import
     */
    public static boolean isAdvertiseOnlyAPI(APIDTOTypeWrapper importedApiDTO) {

        if (importedApiDTO.getAdvertiseInfo() != null && importedApiDTO.getAdvertiseInfo().isAdvertised() == null) {
            importedApiDTO.getAdvertiseInfo().setAdvertised(Boolean.FALSE);
        }
        return importedApiDTO.getAdvertiseInfo() != null && importedApiDTO.getAdvertiseInfo().isAdvertised();
    }

    /**
     * Process the properties specific to advertise only APIs
     *
     * @param importedApiDTO API DTO to import
     * @param tokenScopes    Scopes of the token
     */
    private static void processAdvertiseOnlyPropertiesInDTO(APIDTO importedApiDTO, String[] tokenScopes) {
        // Only the users who has admin privileges (apim:admin scope) are allowed to set the original devportal URL.
        // Otherwise, someone can set a malicious URL here.
        if (!Arrays.asList(tokenScopes).contains(RestApiConstants.ADMIN_SCOPE)) {
            log.debug("Since the user does not have the required scope: " + RestApiConstants.ADMIN_SCOPE
                    + ". Original DevPortal URL (redirect URL):" + importedApiDTO.getAdvertiseInfo()
                    .getOriginalDevPortalUrl() + " of " + importedApiDTO.getName() + "-" + importedApiDTO.getVersion()
                    + " will be removed.");
            importedApiDTO.getAdvertiseInfo().setOriginalDevPortalUrl(null);
        }
    }

    /**
     * This method is used to validate the Gateway environments from the deployment environments file. Gateway
     * environments will be validated with a set of all the labels and environments of the tenant domain. If
     * environment is not found in this set, it will be skipped with an error message in the console. This method is
     * common to both APIs and API Products
     *
     * @param deploymentInfoArray Deployment environment array found in the import artifact
     * @param tenantDomain        Tenant domain
     * @param apiProvider         Provider of the API/ API Product
     * @return a list of API/API Product revision deployments ready to be deployed.
     * @throws APIManagementException If an error occurs when validating the deployments list
     */
    private static List<APIRevisionDeployment> getValidatedDeploymentsList(JsonArray deploymentInfoArray,
                                                                           String tenantDomain, APIProvider apiProvider,
                                                                           String organization)
            throws APIManagementException {

        List<APIRevisionDeployment> apiRevisionDeployments = new ArrayList<>();
        if (deploymentInfoArray != null && deploymentInfoArray.size() > 0) {
            Map<String, Environment> gatewayEnvironments = APIUtil.getEnvironments(organization);

            for (int i = 0; i < deploymentInfoArray.size(); i++) {
                JsonObject deploymentJson = deploymentInfoArray.get(i).getAsJsonObject();
                JsonElement deploymentNameElement = deploymentJson.get(ImportExportConstants.DEPLOYMENT_NAME);
                if (deploymentNameElement != null) {
                    String deploymentName = deploymentNameElement.getAsString();
                    Environment gatewayEnvironment = gatewayEnvironments.get(deploymentName);
                    if (gatewayEnvironment != null) {
                        JsonElement deploymentVhostElement = deploymentJson.get(ImportExportConstants.DEPLOYMENT_VHOST);
                        String deploymentVhost;
                        if (deploymentVhostElement != null) {
                            deploymentVhost = deploymentVhostElement.getAsString();
                        } else {
                            // set the default vhost of the given environment
                            if (gatewayEnvironment.getVhosts().isEmpty()) {
                                throw new APIManagementException(
                                        "No VHosts defined for the environment: " + deploymentName,
                                        ExceptionCodes.from(ExceptionCodes.NO_VHOSTS_DEFINED_FOR_ENVIRONMENT,
                                                deploymentName));
                            }
                            deploymentVhost = gatewayEnvironment.getVhosts().get(0).getHost();
                        }
                        // resolve vhost to null if it is the default vhost of read only environment
                        deploymentVhost = VHostUtils.resolveIfDefaultVhostToNull(deploymentName, deploymentVhost);
                        JsonElement displayOnDevportalElement =
                                deploymentJson.get(ImportExportConstants.DISPLAY_ON_DEVPORTAL_OPTION);
                        boolean displayOnDevportal =
                                displayOnDevportalElement == null || displayOnDevportalElement.getAsBoolean();
                        APIRevisionDeployment apiRevisionDeployment = new APIRevisionDeployment();
                        apiRevisionDeployment.setDeployment(deploymentName);
                        apiRevisionDeployment.setVhost(deploymentVhost);
                        apiRevisionDeployment.setDisplayOnDevportal(displayOnDevportal);
                        apiRevisionDeployments.add(apiRevisionDeployment);
                    } else {
                        throw new APIManagementException(
                                "Label " + deploymentName + " is not a defined gateway environment. Hence "
                                        + "skipped without deployment", ExceptionCodes
                                .from(ExceptionCodes.GATEWAY_ENVIRONMENT_NOT_FOUND,
                                        String.format("label '%s'", deploymentName)));
                    }
                }

            }
        }
        return apiRevisionDeployments;
    }

    /**
     * This method sets the operations which were retrieved from the swagger definition to the API DTO.
     *
     * @param apiDto   API DTO
     * @param response API Validation Response
     * @throws APIManagementException If an error occurs when retrieving the URI templates
     */
    private static void setOperationsToDTO(APIDTO apiDto, GraphQLValidationResponseDTO response)
            throws APIManagementException {

        List<APIOperationsDTO> apiOperationsDtos = response.getGraphQLInfo().getOperations();
        apiDto.setOperations(apiOperationsDtos);
    }

    /**
     * This method sets the operations which were retrieved from the swagger definition to the API DTO.
     *
     * @param apiDto   API DTO
     * @param response API Validation Response
     * @throws APIManagementException If an error occurs when retrieving the URI templates
     */
    private static void setOperationsToDTO(APIDTO apiDto, APIDefinitionValidationResponse response)
            throws APIManagementException {

        List<URITemplate> uriTemplates = new ArrayList<>();
        uriTemplates.addAll(response.getParser().getURITemplates(response.getJsonContent()));
        List<APIOperationsDTO> apiOperationsDtos = APIMappingUtil.fromURITemplateListToOprationList(uriTemplates);
        apiDto.setOperations(apiOperationsDtos);
    }

    /**
     * This method retrieves an API to overwrite in the current tenant domain.
     *
     * @param apiName             API Name
     * @param apiVersion          API Version
     * @param currentTenantDomain Current tenant domain
     * @param apiProvider         API Provider
     * @param ignoreAndImport     This should be true if the exception should be ignored
     * @param organization        Organization
     * @throws APIManagementException If an error occurs when retrieving the API to overwrite
     */
    private static API retrieveApiToOverwrite(String apiName, String apiVersion, String currentTenantDomain,
                                              APIProvider apiProvider, Boolean ignoreAndImport, String organization)
            throws APIManagementException {

        String provider = APIUtil.getAPIProviderFromAPINameVersionTenant(apiName, apiVersion, currentTenantDomain);
        APIIdentifier apiIdentifier = new APIIdentifier(APIUtil.replaceEmailDomain(provider), apiName, apiVersion);

        // Checking whether the API exists
        if (!apiProvider.isAPIAvailable(apiIdentifier, organization)) {
            if (ignoreAndImport) {
                return null;
            }
            throw new APIMgtResourceNotFoundException(
                    "Error occurred while retrieving the API. API: " + apiName + StringUtils.SPACE
                            + APIConstants.API_DATA_VERSION + ": " + apiVersion + " not found", ExceptionCodes
                    .from(ExceptionCodes.API_NOT_FOUND, apiIdentifier.getApiName() + "-" + apiIdentifier.getVersion()));
        }

        String uuid = APIUtil.getUUIDFromIdentifier(apiIdentifier, organization);
        return apiProvider.getAPIbyUUID(uuid, currentTenantDomain);
    }

    /**
     * Process the extracted temporary directory in order to detect the flow and alter the directory structure
     * according to the flow.
     *
     * @param tempDirectory String of the temporary directory path value
     * @return Path to the extracted directory
     * @throws APIImportExportException If an error occurs while creating the directory, transferring files or
     *                                  extracting the content
     */
    public static String preprocessImportedArtifact(String tempDirectory) throws APIImportExportException {

        String tempDirectoryAbsolutePath = tempDirectory + File.separator;
        String paramsFileName =
                ImportExportConstants.INTERMEDIATE_PARAMS_FILE_LOCATION + ImportExportConstants.YAML_EXTENSION;
        boolean isParamsFileAvailable = CommonUtil.checkFileExistence(tempDirectoryAbsolutePath + paramsFileName);
        boolean isDeploymentDirectoryAvailable = CommonUtil
                .checkFileExistence(tempDirectoryAbsolutePath + ImportExportConstants.DEPLOYMENT_DIRECTORY_NAME);

        // When API controller is provided with params file
        if (isParamsFileAvailable) {
            if (!CommonUtil
                    .checkFileExistence(tempDirectoryAbsolutePath + ImportExportConstants.SOURCE_ZIP_DIRECTORY_NAME)) {
                throw new APIImportExportException("The source artifact is not provided properly");
            } else {
                String newExtractedFolderName = CommonUtil.extractArchive(
                        new File(tempDirectoryAbsolutePath + ImportExportConstants.SOURCE_ZIP_DIRECTORY_NAME),
                        tempDirectoryAbsolutePath);

                // Copy the params file to working directory
                String srcParamsFilePath = tempDirectoryAbsolutePath + paramsFileName;
                String destParamsFilePath =
                        tempDirectoryAbsolutePath + newExtractedFolderName + File.separator + paramsFileName;
                CommonUtil.copyFile(srcParamsFilePath, destParamsFilePath);
                return tempDirectoryAbsolutePath + newExtractedFolderName;
            }
        }
        //When API controller is provided with the "Deployment" directory
        if (isDeploymentDirectoryAvailable) {
            if (!CommonUtil
                    .checkFileExistence(tempDirectoryAbsolutePath + ImportExportConstants.SOURCE_ZIP_DIRECTORY_NAME)) {
                throw new APIImportExportException("The source artifact is not provided properly");
            } else {
                String newExtractedFolderName = CommonUtil.extractArchive(
                        new File(tempDirectoryAbsolutePath + ImportExportConstants.SOURCE_ZIP_DIRECTORY_NAME),
                        tempDirectoryAbsolutePath);

                // Copy the params file to working directory
                String srcParamsFilePath =
                        tempDirectoryAbsolutePath + ImportExportConstants.DEPLOYMENT_DIRECTORY_NAME + File.separator
                                + paramsFileName;
                String destParamsFilePath =
                        tempDirectoryAbsolutePath + newExtractedFolderName + File.separator + paramsFileName;
                CommonUtil.copyFile(srcParamsFilePath, destParamsFilePath);

                //move deployment directory into working directory
                String srcDeploymentDirectoryPath =
                        tempDirectoryAbsolutePath + ImportExportConstants.DEPLOYMENT_DIRECTORY_NAME;
                String destDeploymentDirectoryPath = tempDirectoryAbsolutePath + newExtractedFolderName + File.separator
                        + ImportExportConstants.DEPLOYMENT_DIRECTORY_NAME;
                CommonUtil.copyDirectory(srcDeploymentDirectoryPath, destDeploymentDirectoryPath);

                return tempDirectoryAbsolutePath + newExtractedFolderName;
            }
        }
        return tempDirectory;
    }

    public static String getArchivePathOfExtractedDirectory(String baseDirectory, InputStream uploadedInputStream)
            throws APIImportExportException {

        String uploadFileName = ImportExportConstants.UPLOAD_API_FILE_NAME;
        String absolutePath = baseDirectory + File.separator;
        CommonUtil.transferFile(uploadedInputStream, uploadFileName, absolutePath);
        String extractedFolderName = CommonUtil.extractArchive(new File(absolutePath + uploadFileName), absolutePath);
        return preprocessImportedArtifact(absolutePath + extractedFolderName);
    }

    /**
     * Extract the imported archive to a temporary folder and return the folder path of it.
     *
     * @param uploadedInputStream Input stream from the REST request
     * @return Path to the extracted directory
     * @throws APIImportExportException If an error occurs while creating the directory, transferring files or
     *                                  extracting the content
     */
    public static String getArchivePathOfExtractedDirectory(InputStream uploadedInputStream)
            throws APIImportExportException {
        // Temporary directory is used to create the required folders
        File importFolder = CommonUtil.createTempDirectory(null);
        String uploadFileName = ImportExportConstants.UPLOAD_API_FILE_NAME;
        String absolutePath = importFolder.getAbsolutePath() + File.separator;
        CommonUtil.transferFile(uploadedInputStream, uploadFileName, absolutePath);
        String extractedFolderName = CommonUtil.extractArchive(new File(absolutePath + uploadFileName), absolutePath);
        return preprocessImportedArtifact(absolutePath + extractedFolderName);
    }

    /**
     * Extract the imported archive to a temporary folder and return the folder path of it.
     *
     * @param uploadedInputStream Input stream from the REST request
     * @return Path to the extracted directory
     * @throws APIManagementException If an error occurs while creating the directory, transferring files or
     *                                extracting the content
     */
    public static String getArchivePathOfPolicyExtractedDirectory(InputStream uploadedInputStream)
            throws APIManagementException {

        try {
            // Temporary directory is used to create the required folders
            File importFolder = CommonUtil.createTempDirectory(null);
            String uploadFileName = ImportExportConstants.UPLOAD_POLICY_FILE_NAME;
            String absolutePath = importFolder.getAbsolutePath() + File.separator;
            CommonUtil.transferFile(uploadedInputStream, uploadFileName, absolutePath);
            String extractedFolderName = CommonUtil.extractArchive(new File(absolutePath + uploadFileName),
                    absolutePath);
            return absolutePath + extractedFolderName;
        } catch (APIImportExportException e) {
            throw new APIManagementException(e.getMessage(), ExceptionCodes.from(ExceptionCodes.INTERNAL_ERROR));
        }
    }

    /**
     * Retrieve the validated API DTO object from the archive.
     *
     * @param pathToArchive            Path to the extracted folder
     * @param isDefaultProviderAllowed Whether the default provider is allowed
     * @param currentUser              Current user
     * @param type                     Type of the API (API, MCP Server, or API Product)
     * @return Validated JSON element of the API DTO
     * @throws IOException            If an error occurs while reading the file content
     * @throws APIManagementException If an error occurs while processing the API definition
     */
    private static JsonElement retrieveValidatedDTOObject(String pathToArchive, Boolean isDefaultProviderAllowed,
                                                          String currentUser, String type)
            throws IOException, APIManagementException {

        JsonObject configObject;

        if (StringUtils.equals(type, ImportExportConstants.TYPE_API)) {
            configObject = retrievedAPIDtoJson(pathToArchive);
        } else if (StringUtils.equals(type, ImportExportConstants.TYPE_MCP_SERVER)) {
            configObject = retrievedMCPDtoJson(pathToArchive);
        } else {
            configObject = retrievedAPIProductDtoJson(pathToArchive);
        }

        configObject = validatePreserveProvider(configObject, isDefaultProviderAllowed, currentUser);
        return configObject;
    }

    /**
     * Import Operation Policy as a zip.
     *
     * @param pathToArchive Path to the extracted folder
     * @param organization  Organization
     * @param apiProvider   API Provider
     * @throws APIManagementException If an error occurs while processing the policy files
     */
    public static OperationPolicyDataDTO importPolicy(String pathToArchive, String organization,
                                                      APIProvider apiProvider) throws APIManagementException {

        OperationPolicySpecification policySpecification = null;
        try {
            OperationPolicyDefinition synapseGatewayDefinition = null;
            OperationPolicyDefinition ccGatewayDefinition = null;

            String fileName = new File(pathToArchive).getName();
            policySpecification = getOperationPolicySpecificationFromFile(pathToArchive, fileName);
            if (policySpecification == null) {
                throw new APIManagementException("Policy Specification Cannot be null",
                        ExceptionCodes.MISSING_OPERATION_POLICY_PARAMETERS);
            }
            OperationPolicyData operationPolicyData = new OperationPolicyData();
            operationPolicyData.setOrganization(organization);
            operationPolicyData.setSpecification(policySpecification);

            OperationPolicyData existingPolicy = apiProvider.getCommonOperationPolicyByPolicyName(
                    policySpecification.getName(), policySpecification.getVersion(), organization, false);
            String policyID = null;
            if (existingPolicy == null) {
                synapseGatewayDefinition = APIUtil.getOperationPolicyDefinitionFromFile(pathToArchive, fileName,
                        APIConstants.SYNAPSE_POLICY_DEFINITION_EXTENSION);
                ccGatewayDefinition = APIUtil.getOperationPolicyDefinitionFromFile(pathToArchive, fileName,
                        APIConstants.CC_POLICY_DEFINITION_EXTENSION);

                if (synapseGatewayDefinition == null) {
                    List<String> supportedGateways = operationPolicyData.getSpecification().getSupportedGateways();
                    if (supportedGateways.contains(APIConstants.OPERATION_POLICY_SUPPORTED_GATEWAY_SYNAPSE)) {
                        throw new APIManagementException("Synpase Gateway Definition file should be present",
                                ExceptionCodes.OPERATION_POLICY_GATEWAY_ERROR);
                    }
                }

                if (ccGatewayDefinition != null) {
                    operationPolicyData.setCcPolicyDefinition(ccGatewayDefinition);
                }

                if (synapseGatewayDefinition != null) {
                    operationPolicyData.setSynapsePolicyDefinition(synapseGatewayDefinition);
                }

                operationPolicyData.setMd5Hash(APIUtil.getHashOfOperationPolicy(operationPolicyData));
                policyID = apiProvider.addCommonOperationPolicy(operationPolicyData, organization);
                if (log.isDebugEnabled()) {
                    log.debug("A common operation policy has been added with name " + policySpecification.getName());
                }
            } else {
                throw new APIMgtResourceNotFoundException("Existing common operation policy found for the same name.",
                        ExceptionCodes.from(ExceptionCodes.OPERATION_POLICY_ALREADY_EXISTS,
                                policySpecification.getName(), policySpecification.getVersion()));
            }

            operationPolicyData.setPolicyId(policyID);
            return OperationPolicyMappingUtil.fromOperationPolicyDataToDTO(operationPolicyData);

        } catch (APIMgtResourceNotFoundException e) {
            String errorMessage = "Error while adding a common operation policy." + e.getMessage();
            throw new APIManagementException(errorMessage,
                    ExceptionCodes.from(ExceptionCodes.OPERATION_POLICY_ALREADY_EXISTS, policySpecification.getName(),
                            policySpecification.getVersion()));
        } catch (APIManagementException e) {
            String errorMessage = "Error while adding a common operation policy." + e.getMessage();
            throw new APIManagementException(errorMessage,
                    ExceptionCodes.from(ExceptionCodes.INTERNAL_ERROR_WITH_SPECIFIC_MESSAGE, e.getMessage()));
        }
    }

    @NotNull
    private static JsonObject retrievedAPIDtoJson(String pathToArchive) throws IOException, APIManagementException {
        // Get API Definition as JSON
        String jsonContent =
                getFileContentAsJson(pathToArchive + ImportExportConstants.API_FILE_LOCATION);
        if (jsonContent == null) {
            throw new APIManagementException("Cannot find API definition. api.yaml or api.json should present",
                    ExceptionCodes.ERROR_FETCHING_DEFINITION_FILE);
        }
        return processRetrievedDefinition(jsonContent);
    }

    @NotNull
    private static JsonObject retrievedMCPDtoJson(String pathToArchive) throws IOException, APIManagementException {
        // Get MCP Server Definition as JSON
        String jsonContent =
                getFileContentAsJson(pathToArchive + ImportExportConstants.MCP_SERVER_FILE_LOCATION);
        if (jsonContent == null) {
            throw new APIManagementException("Cannot find API definition. api.yaml or api.json should present",
                    ExceptionCodes.ERROR_FETCHING_DEFINITION_FILE);
        }
        return processRetrievedDefinition(jsonContent);
    }

    @NotNull
    private static JsonObject retrieveBackendDtoJson(String pathToArchive) throws IOException,
            APIManagementException {
        // Get MCP Backend API Definition as JSON
        String jsonContent =
                getFileContentAsJson(pathToArchive + ImportExportConstants.BACKENDS_FILE_LOCATION);
        if (jsonContent == null) {
            throw new APIManagementException("Cannot find backend definition.",
                    ExceptionCodes.ERROR_FETCHING_DEFINITION_FILE);
        }
        return processRetrievedDefinition(jsonContent);
    }

    @NotNull
    private static JsonObject retrievedAPIProductDtoJson(String pathToArchive)
            throws IOException, APIManagementException {
        // Get API Product Definition as JSON
        String jsonContent = getFileContentAsJson(pathToArchive + ImportExportConstants.API_PRODUCT_FILE_LOCATION);
        if (jsonContent == null) {
            throw new APIManagementException(
                    "Cannot find API Product definition. api_product.yaml or api_product.json should present",
                    ExceptionCodes.ERROR_FETCHING_DEFINITION_FILE);
        }
        return processRetrievedDefinition(jsonContent);
    }

    /**
     * Process the retrieved api.yaml or api_product.yaml content.
     *
     * @param jsonContent Path to the extracted folder
     * @return JsonObject of processed api.yaml or api_product.yaml content
     * @throws IOException If an error occurs when the API/API Product name or version not provided
     */
    private static JsonObject processRetrievedDefinition(String jsonContent) throws IOException {

        String apiVersion;
        // Retrieving the field "data" in api.yaml/json or api_product.yaml/json and
        // convert it to a JSON object for further processing
        JsonElement configElement = new JsonParser().parse(jsonContent).getAsJsonObject().get(APIConstants.DATA);

        JsonObject configObject = new JsonObject();
        if (configElement.isJsonObject()) {
            configObject = configElement.getAsJsonObject();
        } else if (configElement.isJsonArray()) {
            //data object can be an array for MCP once we support creating MCPs with multiple backend endpoints. For now
            //we only consider the 1st element of the array
            configObject = configElement.getAsJsonArray().get(0).getAsJsonObject();
        }


        configObject = preProcessEndpointConfig(configObject);

        // Locate the "provider" within the "id" and set it as the current user

        // The "version" may not be available for an API Product
        if (configObject.has(ImportExportConstants.VERSION_ELEMENT)) {
            apiVersion = configObject.get(ImportExportConstants.VERSION_ELEMENT).getAsString();
        } else {
            apiVersion = ImportExportConstants.DEFAULT_API_PRODUCT_VERSION;
        }

        // Remove spaces of API/API Product name/version if present
        if (apiVersion != null) {
            if (configObject.has(ImportExportConstants.VERSION_ELEMENT)) {
                configObject.remove(ImportExportConstants.VERSION_ELEMENT);
                configObject.addProperty(ImportExportConstants.VERSION_ELEMENT, apiVersion.replace(" ", ""));
            }
        } else {
            throw new IOException("API/API Product name and version must be provided in API/API Product definition");
        }
        return configObject;
    }

    public static APIDTO retrievedAPIDto(String pathToArchive) throws IOException, APIManagementException {

        JsonObject jsonObject = retrievedAPIDtoJson(pathToArchive);
        return new Gson().fromJson(jsonObject, APIDTO.class);
    }

    public static MCPServerDTO retrievedMCPDto(String pathToArchive) throws IOException, APIManagementException,
            ParseException {

        JsonObject mcpServer = retrievedMCPDtoJson(pathToArchive);
        MCPServerDTO mcpServerDTO = new Gson().fromJson(mcpServer, MCPServerDTO.class);
        SubtypeConfigurationDTO subtypeConfigurationDTO = mcpServerDTO.getSubtypeConfiguration();
        if (subtypeConfigurationDTO != null) {
            String subtype = subtypeConfigurationDTO.getSubtype();
            if (!StringUtils.isBlank(subtype)) {
                if (backendAPIDefSupportedMCPSubtypes.contains(subtype)) {
                    JsonObject backends = retrieveBackendDtoJson(pathToArchive);
                    JSONParser parser = new JSONParser();
                    JsonElement endpointConfigElement = backends.get(ImportExportConstants.ENDPOINT_CONFIG);
                    if (endpointConfigElement != null && !endpointConfigElement.isJsonNull()) {
                        JSONObject endpointConfig = (JSONObject) parser.parse(endpointConfigElement.getAsString());
                        if (endpointConfig.get(APIConstants.ENDPOINT_SECURITY) instanceof JSONObject) {
                            JSONObject endpointSecurity =
                                    (JSONObject) endpointConfig.get(APIConstants.ENDPOINT_SECURITY);
                            handleCustomParams(endpointSecurity, APIConstants.ENDPOINT_SECURITY_PRODUCTION);
                            handleCustomParams(endpointSecurity, APIConstants.ENDPOINT_SECURITY_SANDBOX);
                        }
                        mcpServerDTO.endpointConfig(endpointConfig);
                    } else {
                        if (log.isDebugEnabled()) {
                            log.debug("No endpointConfig found in backend definition.");
                        }
                    }
                }
            }
        }

        return mcpServerDTO;
    }

    /**
     * Handle the custom parameters in endpoint security
     *
     * @param endpointSecurity endpoint security json object
     * @param deploymentStg    deployment stage (production/sandbox)
     */
    private static void handleCustomParams(JSONObject endpointSecurity, String deploymentStg) {

        if (endpointSecurity.get(deploymentStg) instanceof JSONObject) {
            JSONObject security = (JSONObject) endpointSecurity.get(deploymentStg);
            if (security.get(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS) instanceof JSONObject) {
                if (log.isDebugEnabled()) {
                    log.debug("Handling custom parameters in endpoint security for " + deploymentStg);
                }
                security.put(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS,
                        ((JSONObject) security.get(
                                APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS)).toJSONString());
            }
        }
    }

    public static APIProductDTO retrieveAPIProductDto(String pathToArchive) throws IOException, APIManagementException {

        JsonObject jsonObject = retrievedAPIProductDtoJson(pathToArchive);

        return new Gson().fromJson(jsonObject, APIProductDTO.class);
    }

    /**
     * This function will preprocess endpoint config security.
     *
     * @param configObject Data object from the API/API Product configuration
     * @return API config object with pre processed endpoint config
     */
    private static JsonObject preProcessEndpointConfig(JsonObject configObject) {

        //todo: added to skip endpoint config processing for Direct_EP MCP Apis
        if (configObject.has(ImportExportConstants.ENDPOINT_CONFIG) &&
                configObject.get(ImportExportConstants.ENDPOINT_CONFIG).isJsonObject()) {
            JsonObject endpointConfig = configObject.get(ImportExportConstants.ENDPOINT_CONFIG).getAsJsonObject();
            if (endpointConfig.has(APIConstants.ENDPOINT_SECURITY)) {
                JsonObject endpointSecurity = endpointConfig.get(APIConstants.ENDPOINT_SECURITY).getAsJsonObject();
                if (endpointSecurity.has(APIConstants.ENDPOINT_SECURITY_SANDBOX)) {
                    JsonObject endpointSecuritySandbox = endpointSecurity.get(APIConstants.ENDPOINT_SECURITY_SANDBOX)
                            .getAsJsonObject();
                    if (endpointSecuritySandbox.has(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS)) {
                        String customParameters = endpointSecuritySandbox
                                .get(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS).toString();
                        endpointSecuritySandbox.remove(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS);
                        endpointSecuritySandbox
                                .addProperty(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS, customParameters);
                    }
                }
                if (endpointSecurity.has(APIConstants.ENDPOINT_SECURITY_PRODUCTION)) {
                    JsonObject endpointSecuritySandbox = endpointSecurity.get(APIConstants.ENDPOINT_SECURITY_PRODUCTION)
                            .getAsJsonObject();
                    if (endpointSecuritySandbox.has(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS)) {
                        String customParameters = endpointSecuritySandbox
                                .get(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS).toString();
                        endpointSecuritySandbox.remove(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS);
                        endpointSecuritySandbox
                                .addProperty(APIConstants.OAuthConstants.OAUTH_CUSTOM_PARAMETERS, customParameters);
                    }
                }
            }
            if (endpointConfig.has(APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS)) {
                if (endpointConfig.get(APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS).isJsonObject()) {
                    JsonObject productionEndpoint = endpointConfig.get(APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS).
                            getAsJsonObject();
                    endpointConfig.add(APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS,
                            getUpdatedEndpointConfig(productionEndpoint));
                } else if (endpointConfig.get(APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS).isJsonArray()) {
                    JsonArray productionEndpointArray = endpointConfig.get(APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS).
                            getAsJsonArray();
                    JsonArray updatedArray = new JsonArray();
                    for (JsonElement endpoint : productionEndpointArray) {
                        updatedArray.add(getUpdatedEndpointConfig(endpoint.getAsJsonObject()));
                    }
                    endpointConfig.add(APIConstants.ENDPOINT_PRODUCTION_ENDPOINTS, updatedArray);
                }
            }
            if (endpointConfig.has(APIConstants.ENDPOINT_SANDBOX_ENDPOINTS)) {
                if (endpointConfig.get(APIConstants.ENDPOINT_SANDBOX_ENDPOINTS).isJsonObject()) {
                    JsonObject sandboxEndpoint = endpointConfig.get(APIConstants.ENDPOINT_SANDBOX_ENDPOINTS).
                            getAsJsonObject();
                    endpointConfig.add(APIConstants.ENDPOINT_SANDBOX_ENDPOINTS,
                            getUpdatedEndpointConfig(sandboxEndpoint));
                } else if (endpointConfig.get(APIConstants.ENDPOINT_SANDBOX_ENDPOINTS).isJsonArray()) {
                    JsonArray sandboxEndpointArray = endpointConfig.get(APIConstants.ENDPOINT_SANDBOX_ENDPOINTS).
                            getAsJsonArray();
                    JsonArray updatedArray = new JsonArray();
                    for (JsonElement endpoint : sandboxEndpointArray) {
                        updatedArray.add(getUpdatedEndpointConfig(endpoint.getAsJsonObject()));
                    }
                    endpointConfig.add(APIConstants.ENDPOINT_SANDBOX_ENDPOINTS, updatedArray);
                }
            }
            // Covers failover endpoints and the load balance session timeout, which are not handled above
            convertNumericValuesInEndpoints(endpointConfig);
        }
        return configObject;
    }

    /**
     * This function will preprocess and get the updated Endpoint Config object from the API/API Product configuration
     *
     * @param endpointConfigObject Endpoint Config object from the API/API Product configuration
     * @return JsonObject endpointConfigObject  with pre-processed endpoint config
     */
    public static JsonObject getUpdatedEndpointConfig(JsonObject endpointConfigObject) {

        if (endpointConfigObject.has(APIConstants.ENDPOINT_SPECIFIC_CONFIG)
                && endpointConfigObject.get(APIConstants.ENDPOINT_SPECIFIC_CONFIG).isJsonObject()) {
            JsonObject config = endpointConfigObject.get(APIConstants.ENDPOINT_SPECIFIC_CONFIG).
                    getAsJsonObject();
            JsonElement actionDuration = config.get(APIConstants.ENDPOINT_CONFIG_ACTION_DURATION);
            if (actionDuration != null) {
                String integralValue = toIntegralString(actionDuration, true);
                if (integralValue != null) {
                    config.addProperty(APIConstants.ENDPOINT_CONFIG_ACTION_DURATION, integralValue);
                } else if (actionDuration.getAsString().isEmpty()) {
                    config.remove(APIConstants.ENDPOINT_CONFIG_ACTION_DURATION);
                } else {
                    long value = Math.round(actionDuration.getAsDouble());
                    config.remove(APIConstants.ENDPOINT_CONFIG_ACTION_DURATION);
                    config.addProperty(APIConstants.ENDPOINT_CONFIG_ACTION_DURATION, String.valueOf(value));
                }
            }
        }
        convertNumericEndpointConfigValues(endpointConfigObject);
        return endpointConfigObject;
    }

    /**
     * Converts numeric values to integer strings in every endpoint of the given endpoint config (production, sandbox
     * and failover endpoints) and in the load balance session timeout. Only numeric values are changed; string
     * values are left as they are.
     *
     * @param endpointConfig Endpoint config of the API (the value of "endpointConfig")
     */
    private static void convertNumericValuesInEndpoints(JsonObject endpointConfig) {

        for (String endpointType : ENDPOINT_CONFIG_ENDPOINT_TYPES) {
            JsonElement endpoints = endpointConfig.get(endpointType);
            if (endpoints == null) {
                continue;
            }
            if (endpoints.isJsonObject()) {
                convertNumericEndpointConfigValues(endpoints.getAsJsonObject());
            } else if (endpoints.isJsonArray()) {
                for (JsonElement endpoint : endpoints.getAsJsonArray()) {
                    if (endpoint.isJsonObject()) {
                        convertNumericEndpointConfigValues(endpoint.getAsJsonObject());
                    }
                }
            }
        }
        convertIntegralValue(endpointConfig, ImportExportConstants.LOAD_BALANCE_SESSION_TIME_OUT_PROPERTY, true);
    }

    /**
     * Older APIM versions stored the advanced endpoint config values as JSON numbers. Once the API definition is
     * deserialized with Gson they become decimals (e.g. 100 -> 100.0), which Synapse rejects as integers. This
     * converts such numbers to integer strings, the same format the Publisher portal stores. Only integral values
     * within the range Synapse accepts for the field are converted, without rounding; any other value (such as a
     * fractional number) and string values are not changed.
     *
     * @param endpointConfigObject Endpoint Config object from the API/API Product configuration
     */
    private static void convertNumericEndpointConfigValues(JsonObject endpointConfigObject) {

        if (endpointConfigObject.has(APIConstants.ENDPOINT_SPECIFIC_CONFIG)
                && endpointConfigObject.get(APIConstants.ENDPOINT_SPECIFIC_CONFIG).isJsonObject()) {
            JsonObject config = endpointConfigObject.get(APIConstants.ENDPOINT_SPECIFIC_CONFIG).getAsJsonObject();
            for (String field : ENDPOINT_CONFIG_INTEGER_FIELDS) {
                convertIntegralValue(config, field, false);
            }
            for (String field : ENDPOINT_CONFIG_LONG_FIELDS) {
                convertIntegralValue(config, field, true);
            }
            for (String field : ENDPOINT_CONFIG_ERROR_CODE_FIELDS) {
                JsonElement errorCodes = config.get(field);
                if (errorCodes != null && errorCodes.isJsonArray()) {
                    JsonArray updatedErrorCodes = new JsonArray();
                    for (JsonElement errorCode : errorCodes.getAsJsonArray()) {
                        String integralErrorCode = toIntegralString(errorCode, false);
                        if (integralErrorCode != null) {
                            updatedErrorCodes.add(integralErrorCode);
                        } else {
                            updatedErrorCodes.add(errorCode);
                        }
                    }
                    config.add(field, updatedErrorCodes);
                }
            }
        }
    }

    private static void convertIntegralValue(JsonObject config, String field, boolean isLong) {

        String integralValue = toIntegralString(config.get(field), isLong);
        if (integralValue != null) {
            config.addProperty(field, integralValue);
        }
    }

    /**
     * Returns the given JSON number as an integer string when it is an integral value that fits in an int (or a long
     * when isLong is true). The value is converted exactly, without floating-point rounding.
     *
     * @param element JSON element to convert
     * @param isLong  whether the value may be in the long range instead of the int range
     * @return integer string, or null if the element is not an integral JSON number in the supported range
     */
    private static String toIntegralString(JsonElement element, boolean isLong) {

        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            return null;
        }
        try {
            BigDecimal number = new BigDecimal(element.getAsString());
            return isLong ? String.valueOf(number.longValueExact()) : String.valueOf(number.intValueExact());
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    /**
     * Validate the provider of the API and modify the provider based on the preserveProvider flag value.
     *
     * @param configObject             Data object from the API/API Product configuration
     * @param isDefaultProviderAllowed Preserve provider flag value
     * @throws APIMgtAuthorizationFailedException If an error occurs while authorizing the provider
     */
    private static JsonObject validatePreserveProvider(JsonObject configObject, Boolean isDefaultProviderAllowed,
                                                       String currentUser) throws APIMgtAuthorizationFailedException {

        String prevProvider = configObject.get(ImportExportConstants.PROVIDER_ELEMENT).getAsString();
        String prevTenantDomain = MultitenantUtils.getTenantDomain(APIUtil.replaceEmailDomainBack(prevProvider));
        String currentTenantDomain = MultitenantUtils.getTenantDomain(APIUtil.replaceEmailDomainBack(currentUser));

        if (isDefaultProviderAllowed) {
            if (!StringUtils.equals(prevTenantDomain, currentTenantDomain)) {
                throw new APIMgtAuthorizationFailedException(
                        "Tenant mismatch! Please enable preserveProvider property for cross tenant API Import.");
            }
        } else {
            String prevProviderWithDomain = APIUtil.replaceEmailDomain(prevProvider);
            String currentUserWithDomain = APIUtil.replaceEmailDomain(currentUser);
            configObject.remove(ImportExportConstants.PROVIDER_ELEMENT);
            configObject.addProperty(ImportExportConstants.PROVIDER_ELEMENT, currentUser);

            if (configObject.get(ImportExportConstants.WSDL_URL) != null) {
                // If original provider is not preserved, replace provider name in the wsdl URL
                // with the current user with domain name
                configObject.addProperty(ImportExportConstants.WSDL_URL,
                        configObject.get(ImportExportConstants.WSDL_URL).getAsString()
                                .replace(prevProviderWithDomain, currentUserWithDomain));
            }
            configObject = setCurrentProviderToContext(configObject, currentTenantDomain, prevTenantDomain);
        }
        return configObject;
    }

    /**
     * Replace original provider name from imported API/API Product context with the logged in username
     * This method is used when "preserveProvider" property is set to false.
     *
     * @param jsonObject     Imported API or API Product
     * @param currentDomain  Current domain name
     * @param previousDomain Original domain name
     */
    public static JsonObject setCurrentProviderToContext(JsonObject jsonObject, String currentDomain,
                                                         String previousDomain) {

        String context = jsonObject.get(APIConstants.API_DOMAIN_MAPPINGS_CONTEXT).getAsString();
        if (MultitenantConstants.SUPER_TENANT_DOMAIN_NAME.equalsIgnoreCase(currentDomain)
                && !MultitenantConstants.SUPER_TENANT_DOMAIN_NAME.equalsIgnoreCase(previousDomain)) {
            jsonObject.remove(APIConstants.API_DOMAIN_MAPPINGS_CONTEXT);
            jsonObject.addProperty(APIConstants.API_DOMAIN_MAPPINGS_CONTEXT,
                    context.replace(APIConstants.TENANT_PREFIX + previousDomain, StringUtils.EMPTY));
        } else if (!MultitenantConstants.SUPER_TENANT_DOMAIN_NAME.equalsIgnoreCase(currentDomain)
                && MultitenantConstants.SUPER_TENANT_DOMAIN_NAME.equalsIgnoreCase(previousDomain)) {
            jsonObject.remove(APIConstants.API_DOMAIN_MAPPINGS_CONTEXT);
            jsonObject.addProperty(APIConstants.API_DOMAIN_MAPPINGS_CONTEXT,
                    APIConstants.TENANT_PREFIX + currentDomain + context);
        } else if (!StringUtils.equalsIgnoreCase(currentDomain, previousDomain)) {
            jsonObject.remove(APIConstants.API_DOMAIN_MAPPINGS_CONTEXT);
            jsonObject.addProperty(APIConstants.API_DOMAIN_MAPPINGS_CONTEXT,
                    context.replace(previousDomain, currentDomain));
        }
        return jsonObject;
    }

    /**
     * Retrieve API Definition as JSON.
     *
     * @param pathToArchive Path to API or API Product archive
     * @throws IOException If an error occurs while reading the file
     */
    public static String getFileContentAsJson(String pathToArchive) throws IOException {

        String jsonContent = null;
        String pathToYamlFile = pathToArchive + ImportExportConstants.YAML_EXTENSION;
        String pathToJsonFile = pathToArchive + ImportExportConstants.JSON_EXTENSION;

        // Load yaml representation first if it is present
        if (CommonUtil.checkFileExistence(pathToYamlFile)) {
            if (log.isDebugEnabled()) {
                log.debug("Found api definition file " + pathToYamlFile);
            }
            String yamlContent = FileUtils.readFileToString(new File(pathToYamlFile));
            jsonContent = CommonUtil.yamlToJson(yamlContent);
        } else if (CommonUtil.checkFileExistence(pathToJsonFile)) {
            // load as a json fallback
            if (log.isDebugEnabled()) {
                log.debug("Found api definition file " + pathToJsonFile);
            }
            jsonContent = FileUtils.readFileToString(new File(pathToJsonFile));
        }
        return jsonContent;
    }

    /**
     * Validate Aysnc API definition from the archive directory and return it.
     *
     * @param pathToArchive Path to API archive
     * @return APIDefinitionValidationResponse of the Async API definition content
     * @throws APIManagementException If an error occurs while reading the file
     */
    public static APIDefinitionValidationResponse retrieveValidatedAsyncApiDefinitionFromArchive(String pathToArchive)
            throws APIManagementException {

        try {
            String asyncApiDefinition = loadAsyncApiDefinitionFromFile(pathToArchive);
            AsyncApiParseOptions options =  PublisherCommonUtils.getParserOptionsFromConfig();
            APIDefinitionValidationResponse validationResponse =
                    AsyncApiParserUtil.validateAsyncAPISpecification(asyncApiDefinition, true, options);
            if (!validationResponse.isValid()) {
                String errorMessage = "Error occurred while importing the API. Invalid AsyncAPI definition found. "
                        + validationResponse.getErrorItems();
                throw new APIManagementException(errorMessage,
                        ExceptionCodes.from(ExceptionCodes.IMPORT_ERROR_INVALID_ASYNC_API_SCHEMA,
                                StringUtils.join(validationResponse.getErrorItems(), ", ")));
            }
            return validationResponse;
        } catch (IOException e) {
            throw new APIManagementException("Error while reading API meta information from path: " + pathToArchive, e,
                    ExceptionCodes.ERROR_READING_META_DATA);
        }
    }

    public static String loadAsyncApiDefinitionFromFile(String pathToArchive) throws IOException {

        if (CommonUtil.checkFileExistence(pathToArchive + ImportExportConstants.JSON_ASYNCAPI_DEFINITION_LOCATION)) {
            if (log.isDebugEnabled()) {
                log.debug("Found AsyncAPI file " + pathToArchive
                        + ImportExportConstants.JSON_ASYNCAPI_DEFINITION_LOCATION);
            }
            return FileUtils
                    .readFileToString(new File(pathToArchive, ImportExportConstants.JSON_ASYNCAPI_DEFINITION_LOCATION));
        } else if (CommonUtil
                .checkFileExistence(pathToArchive + ImportExportConstants.YAML_ASYNCAPI_DEFINITION_LOCATION)) {
            if (log.isDebugEnabled()) {
                log.debug("Found AsyncAPI file " + pathToArchive
                        + ImportExportConstants.YAML_ASYNCAPI_DEFINITION_LOCATION);
            }
            return CommonUtil.yamlToJson(FileUtils.readFileToString(
                    new File(pathToArchive + ImportExportConstants.YAML_ASYNCAPI_DEFINITION_LOCATION)));
        }
        throw new IOException("Missing AsyncAPI definition file.");
    }

    /**
     * Validate GraphQL Schema definition from the archive directory and return it.
     *
     * @param pathToArchive Path to API archive
     * @throws APIImportExportException If an error occurs while reading the file
     */
    public static GraphQLValidationResponseDTO retrieveValidatedGraphqlSchemaFromArchive(String pathToArchive)
            throws APIManagementException {

        File file = new File(pathToArchive + ImportExportConstants.GRAPHQL_SCHEMA_DEFINITION_LOCATION);
        try {
            String schemaDefinition = loadGraphqlSDLFile(pathToArchive);
            GraphQLValidationResponseDTO graphQLValidationResponseDTO = PublisherCommonUtils
                    .validateGraphQLSchema(file.getName(), schemaDefinition, null, false);
            if (!graphQLValidationResponseDTO.isIsValid()) {
                String errorMessage = "Error occurred while importing the API. Invalid GraphQL schema definition "
                        + "found. " + graphQLValidationResponseDTO.getErrorMessage();
                throw new APIManagementException(errorMessage,
                        ExceptionCodes.from(ExceptionCodes.IMPORT_ERROR_INVALID_GRAPHQL_SCHEMA,
                                graphQLValidationResponseDTO.getErrorMessage()));
            }
            return graphQLValidationResponseDTO;
        } catch (IOException e) {
            throw new APIManagementException("Error while reading API meta information from path: " + pathToArchive, e,
                    ExceptionCodes.ERROR_READING_META_DATA);
        }
    }

    /**
     * Retrieve graphql complexity information from the file and validate it with the schema.
     *
     * @param pathToArchive Path to API archive
     * @param schema        GraphQL schema
     * @return GraphQL complexity info validated with the schema
     * @throws APIManagementException If an error occurs while reading the file
     */
    private static GraphqlComplexityInfo retrieveGraphqlComplexityInfoFromArchive(String pathToArchive, String schema)
            throws APIManagementException {

        try {
            String jsonContent =
                    getFileContentAsJson(pathToArchive + ImportExportConstants.GRAPHQL_COMPLEXITY_INFO_LOCATION);
            if (jsonContent == null) {
                return null;
            }
            JsonElement configElement = new JsonParser().parse(jsonContent).getAsJsonObject().get(APIConstants.DATA);
            GraphQLQueryComplexityInfoDTO complexityDTO = new Gson().fromJson(String.valueOf(configElement),
                    GraphQLQueryComplexityInfoDTO.class);
            GraphqlComplexityInfo graphqlComplexityInfo =
                    GraphqlQueryAnalysisMappingUtil.fromDTOtoValidatedGraphqlComplexityInfo(complexityDTO, schema);
            return graphqlComplexityInfo;
        } catch (IOException e) {
            throw new APIManagementException("Error while reading graphql complexity info from path: " + pathToArchive,
                    e, ExceptionCodes.ERROR_READING_META_DATA);
        }
    }

    /**
     * Retrieve the deployment information from the file.
     *
     * @param pathToArchive Path to API/API Product archive
     * @return a JsonArray of the deployed gateway environments
     * @throws APIManagementException If an error occurs while reading the file
     */
    private static JsonArray retrieveDeploymentLabelsFromArchive(String pathToArchive, boolean dependentAPIFromProduct)
            throws APIManagementException {

        try {
            //If the artifact is a dependent API from a API Product, instead of the artifact's deployment environments,
            //products deployment environments are used.
            String jsonContent = (dependentAPIFromProduct) ?
                    getFileContentAsJson(new File(pathToArchive).getParentFile().getParent()
                            + File.separator + ImportExportConstants.DEPLOYMENT_INFO_LOCATION) :
                    getFileContentAsJson(pathToArchive + ImportExportConstants.DEPLOYMENT_INFO_LOCATION);
            if (jsonContent == null) {
                return null;
            }
            // Retrieving the field "data" in deployment_environments.yaml
            JsonElement configElement = new JsonParser().parse(jsonContent).getAsJsonObject().get(APIConstants.DATA);
            return configElement.getAsJsonArray();
        } catch (IOException e) {
            throw new APIManagementException("Error while reading deployment environments info from path: "
                    + pathToArchive, e, ExceptionCodes.ERROR_READING_META_DATA);
        }
    }

    /**
     * Validate WSDL definition from the archive directory and return it.
     *
     * @param pathToArchive Path to API archive
     * @throws APIImportExportException If an error due to an invalid WSDL definition
     */
    private static void validateWSDLFromArchive(String pathToArchive, APIDTO apiDto) throws APIManagementException {

        try {
            byte[] wsdlDefinition = loadWsdlFile(pathToArchive, apiDto);
            WSDLInfoDTO wsdlInfo = apiDto.getWsdlInfo();
            WSDLValidationResponse wsdlValidationResponse;
            if (wsdlInfo != null && WSDLInfoDTO.TypeEnum.ZIP.equals(wsdlInfo.getType())) {
                // If the WSDL is a ZIP file, we need to extract it and validate the WSDL inside
                wsdlValidationResponse = APIMWSDLReader.extractAndValidateWSDLArchive(
                        new ByteArrayInputStream(wsdlDefinition));
            } else {
                wsdlValidationResponse = APIMWSDLReader.
                        getWsdlValidationResponse(APIMWSDLReader.getWSDLProcessor(wsdlDefinition));
            }

            if (!wsdlValidationResponse.isValid()) {
                throw new APIManagementException(
                        "Error occurred while importing the API. Invalid WSDL definition found. "
                                + wsdlValidationResponse.getError());
            }
        } catch (IOException | APIManagementException e) {
            throw new APIManagementException("Error while reading API meta information from path: " + pathToArchive, e,
                    ExceptionCodes.ERROR_READING_META_DATA);
        }
    }

    /**
     * Load the graphQL schema definition from archive.
     *
     * @param pathToArchive Path to archive
     * @return Schema definition content
     * @throws IOException When SDL file not found
     */
    public static String loadGraphqlSDLFile(String pathToArchive) throws IOException {

        if (CommonUtil.checkFileExistence(pathToArchive + ImportExportConstants.GRAPHQL_SCHEMA_DEFINITION_LOCATION)) {
            if (log.isDebugEnabled()) {
                log.debug("Found graphQL sdl file " + pathToArchive
                        + ImportExportConstants.GRAPHQL_SCHEMA_DEFINITION_LOCATION);
            }
            return FileUtils.readFileToString(
                    new File(pathToArchive, ImportExportConstants.GRAPHQL_SCHEMA_DEFINITION_LOCATION));
        }
        throw new IOException("Missing graphQL schema definition file. schema.graphql should be present.");
    }

    /**
     * Load the graphQL complexity info from archive.
     *
     * @param pathToArchive Path to archive
     * @return Schema definition content
     * @throws IOException When SDL file not found
     */
    private static String loadGraphqlComplexityInfoFile(String pathToArchive) throws IOException {

        if (CommonUtil.checkFileExistence(pathToArchive + ImportExportConstants.GRAPHQL_COMPLEXITY_INFO_LOCATION)) {
            if (log.isDebugEnabled()) {
                log.debug("Found graphQL complexity info file " + pathToArchive
                        + ImportExportConstants.GRAPHQL_COMPLEXITY_INFO_LOCATION);
            }
            return FileUtils.readFileToString(
                    new File(pathToArchive, ImportExportConstants.GRAPHQL_COMPLEXITY_INFO_LOCATION));
        }
        return null;
    }

    /**
     * Load the WSDL definition from archive.
     *
     * @param pathToArchive Path to archive
     * @param apiDto        API DTO to add
     * @return Schema definition content
     * @throws IOException When WSDL file not found
     */
    private static byte[] loadWsdlFile(String pathToArchive, APIDTO apiDto) throws IOException {

        String wsdlFileName = apiDto.getName() + "-" + apiDto.getVersion() + APIConstants.WSDL_FILE_EXTENSION;
        String wsdlArchiveName = apiDto.getName() + "-" + apiDto.getVersion() + APIConstants.ZIP_FILE_EXTENSION;
        String pathToWsdlFile = pathToArchive + ImportExportConstants.WSDL_LOCATION + wsdlFileName;
        String pathToWsdlArchive = pathToArchive + ImportExportConstants.WSDL_LOCATION + wsdlArchiveName;
        String pathToWsdl = null;

        if (CommonUtil.checkFileExistence(pathToWsdlFile)) {
            if (log.isDebugEnabled()) {
                log.debug("Found WSDL file " + pathToWsdlFile);
            }
            pathToWsdl = pathToWsdlFile;
        } else if (CommonUtil.checkFileExistence(pathToWsdlArchive)) {
            if (log.isDebugEnabled()) {
                log.debug("Found WSDL archive " + pathToWsdlArchive);
            }
            pathToWsdl = pathToWsdlArchive;
        }

        if (!StringUtils.isEmpty(pathToWsdl)) {
            // Check the Canonical paths
            File file = new File(pathToWsdl);
            String canonicalPath = file.getCanonicalPath();
            if (!canonicalPath.startsWith(new File(pathToArchive).getCanonicalPath())) {
                throw new IOException("Attempt to load invalid Wsdl File. File path is outside target directory");
            }
            return FileUtils.readFileToByteArray(file);
        }
        throw new IOException("Missing WSDL file. It should be present.");
    }

    /**
     * Validate swagger definition from the archive directory and return it.
     *
     * @param pathToArchive Path to API or API Product archive
     * @return APIDefinitionValidationResponse of the swagger content
     * @throws APIManagementException If an error occurs while reading the file
     */
    public static APIDefinitionValidationResponse retrieveValidatedSwaggerDefinitionFromArchive(String pathToArchive)
            throws APIManagementException {

        try {
            String swaggerContent = loadSwaggerFile(pathToArchive);
            return retrieveValidatedSwaggerDefinition(swaggerContent);
        } catch (IOException e) {
            throw new APIManagementException("Error while reading API meta information from path: " + pathToArchive, e,
                    ExceptionCodes.ERROR_READING_META_DATA);
        }
    }

    /**
     * Validate swagger definition from the content and return it.
     *
     * @param swaggerContent Swagger content as a String
     * @return APIDefinitionValidationResponse of the swagger content
     * @throws APIManagementException If an error occurs while reading the file
     */
    public static APIDefinitionValidationResponse retrieveValidatedSwaggerDefinition(String swaggerContent)
            throws APIManagementException {

        OASParserOptions baseParserOptions = ServiceReferenceHolder.getInstance()
                .getAPIMDependencyConfigurationService().getAPIMDependencyConfigurations().getOasParserOptions();
        OASParserOptions parserOptions = APIUtil.buildRefResolutionOptions(baseParserOptions,
                RestApiCommonUtil.getLoggedInUserTenantDomain());
        APIDefinitionValidationResponse validationResponse = OASParserUtil.validateAPIDefinition(swaggerContent,
                Boolean.TRUE, parserOptions);
        if (!validationResponse.isValid()) {
            String errorDescription = "";
            if (validationResponse.getErrorItems().size() > 0) {
                for (ErrorHandler errorHandler : validationResponse.getErrorItems()) {
                    if (StringUtils.isNotBlank(errorDescription)) {
                        errorDescription = errorDescription.concat(". ");
                    }
                    errorDescription = errorDescription.concat(errorHandler.getErrorDescription());
                }
            }
            throw new APIManagementException(
                    ExceptionCodes.from(ExceptionCodes.APICTL_OPENAPI_PARSE_EXCEPTION, errorDescription));
        }
        JsonObject swaggerContentJson = new JsonParser().parse(swaggerContent).getAsJsonObject();
        if (swaggerContentJson.has(APIConstants.SWAGGER_INFO)
                && swaggerContentJson.getAsJsonObject(APIConstants.SWAGGER_INFO)
                .has(ImportExportConstants.SWAGGER_X_WSO2_APICTL_INIT)
                && swaggerContentJson.getAsJsonObject(APIConstants.SWAGGER_INFO)
                .get(ImportExportConstants.SWAGGER_X_WSO2_APICTL_INIT).getAsBoolean()) {
            validationResponse.setInit(true);
        }
        return validationResponse;
    }

    /**
     * Load a swagger document from archive. This method lookup for swagger as YAML or JSON.
     *
     * @param pathToArchive Path to archive
     * @return Swagger content as a JSON
     * @throws IOException When swagger document not found
     */
    public static String loadSwaggerFile(String pathToArchive) throws IOException {

        if (CommonUtil.checkFileExistence(pathToArchive + ImportExportConstants.YAML_SWAGGER_DEFINITION_LOCATION)) {
            if (log.isDebugEnabled()) {
                log.debug(
                        "Found swagger file " + pathToArchive + ImportExportConstants.YAML_SWAGGER_DEFINITION_LOCATION);
            }
            String yamlContent = FileUtils
                    .readFileToString(new File(pathToArchive + ImportExportConstants.YAML_SWAGGER_DEFINITION_LOCATION));
            return CommonUtil.yamlToJson(yamlContent);
        } else if (CommonUtil
                .checkFileExistence(pathToArchive + ImportExportConstants.JSON_SWAGGER_DEFINITION_LOCATION)) {
            if (log.isDebugEnabled()) {
                log.debug(
                        "Found swagger file " + pathToArchive + ImportExportConstants.JSON_SWAGGER_DEFINITION_LOCATION);
            }
            return FileUtils
                    .readFileToString(new File(pathToArchive + ImportExportConstants.JSON_SWAGGER_DEFINITION_LOCATION));
        }
        throw new IOException("Missing swagger file. Either swagger.json or swagger.yaml should present");
    }

    /**
     * This method update the API or API Product with the icon to be displayed at the API store.
     *
     * @param pathToArchive  Location of the extracted folder of the API or API Product
     * @param apiTypeWrapper The imported API object
     * @throws APIManagementException If an error occurs when uploading the thumbnail of the API/API Product
     */
    private static void addThumbnailImage(String pathToArchive, ApiTypeWrapper apiTypeWrapper,
                                          APIProvider apiProvider) throws APIManagementException {

        //Adding image icon to the API if there is any
        File imageFolder = new File(pathToArchive + ImportExportConstants.IMAGE_FILE_LOCATION);
        File[] fileArray = imageFolder.listFiles();
        if (imageFolder.isDirectory() && fileArray != null) {
            //This loop locates the icon of the API
            for (File imageFile : fileArray) {
                if (imageFile != null && imageFile.isFile()
                        && updateWithThumbnail(imageFile, apiTypeWrapper, apiProvider)) {
                    //the loop is terminated after successfully locating the icon
                    break;
                }
            }
        }
    }

    /**
     * This method update the API Product with the thumbnail image from imported API Product.
     *
     * @param imageFile      Image file
     * @param apiTypeWrapper API or API Product to update
     * @param apiProvider    API Provider
     * @return true if the file was set as the thumbnail, false if it was skipped because it is too large or its
     * content is not a supported thumbnail type
     * @throws APIManagementException If an error occurs when uploading the thumbnail of the API/API Product
     */
    private static boolean updateWithThumbnail(File imageFile, ApiTypeWrapper apiTypeWrapper,
                                               APIProvider apiProvider) throws APIManagementException {

        Identifier identifier = apiTypeWrapper.getId();
        String tenantDomain = RestApiCommonUtil.getLoggedInUserTenantDomain();
        if (imageFile.length() > MAX_THUMBNAIL_BYTES) {
            log.warn("Skipping thumbnail file " + imageFile.getName() + " of API/API Product: "
                    + identifier.getName() + " as it exceeds the maximum allowed thumbnail size of "
                    + MAX_THUMBNAIL_BYTES + " bytes.");
            return false;
        }
        byte[] imageContent;
        try {
            imageContent = FileUtils.readFileToByteArray(imageFile);
        } catch (IOException e) {
            throw new APIManagementException(
                    "Failed to read the image file of API/API Product: " + identifier.getName() + " from the archive.",
                    e, ExceptionCodes
                    .from(ExceptionCodes.ERROR_UPLOADING_THUMBNAIL, identifier.getName(), identifier.getVersion()));
        }
        // The media type is taken from the file content rather than the file name, so the type stored with the
        // thumbnail always reflects what the file actually contains
        String mimeType = detectThumbnailMediaType(imageContent);
        if (mimeType == null) {
            log.warn("Skipping thumbnail file " + imageFile.getName() + " of API/API Product: "
                    + identifier.getName() + " as its content is not a supported image or icon type.");
            return false;
        }
        // A matching signature only shows how the file starts, so an image is also decoded in full to make sure
        // the whole file is a valid image of the detected type (for example not "BM" followed by HTML)
        if (!APIConstants.APPLICATION_JSON_MEDIA_TYPE.equals(mimeType)
                && !isValidThumbnailImage(imageContent, mimeType)) {
            log.warn("Skipping thumbnail file " + imageFile.getName() + " of API/API Product: "
                    + identifier.getName() + " as its content is not a valid " + mimeType + " image.");
            return false;
        }
        String apiOrApiProductId = (!apiTypeWrapper.isAPIProduct()) ?
                apiTypeWrapper.getApi().getUuid() :
                apiTypeWrapper.getApiProduct().getUuid();
        try (InputStream inputStream = new ByteArrayInputStream(imageContent)) {
            PublisherCommonUtils.updateThumbnail(inputStream, mimeType, apiProvider, apiOrApiProductId, tenantDomain);
        } catch (IOException e) {
            throw new APIManagementException(
                    "Failed to read the image file of API/API Product: " + identifier.getName() + " from the archive.",
                    e, ExceptionCodes
                    .from(ExceptionCodes.ERROR_UPLOADING_THUMBNAIL, identifier.getName(), identifier.getVersion()));
        }
        return true;
    }

    /**
     * Detects the media type of an imported thumbnail from its content. Only the raster image formats accepted as
     * thumbnails and the JSON format used for UI icons are recognised.
     *
     * @param content Content of the thumbnail file
     * @return Detected media type, or null if the content is not a supported thumbnail type
     */
    private static String detectThumbnailMediaType(byte[] content) {

        if (matchesSignature(content, PNG_SIGNATURE, 0)) {
            return "image/png";
        }
        if (matchesSignature(content, JPEG_SIGNATURE, 0)) {
            return "image/jpeg";
        }
        if (matchesSignature(content, GIF_SIGNATURE, 0)) {
            return "image/gif";
        }
        if (matchesSignature(content, BMP_SIGNATURE, 0)) {
            return "image/bmp";
        }
        if (matchesSignature(content, RIFF_SIGNATURE, 0)
                && matchesSignature(content, WEBP_SIGNATURE, WEBP_SIGNATURE_OFFSET)) {
            return "image/webp";
        }
        try {
            // UI icons are stored as .json objects
            JsonElement icon = JsonParser.parseString(new String(content, StandardCharsets.UTF_8));
            if (icon != null && icon.isJsonObject()) {
                return APIConstants.APPLICATION_JSON_MEDIA_TYPE;
            }
        } catch (JsonParseException e) {
            if (log.isDebugEnabled()) {
                log.debug("Thumbnail content could not be parsed as a JSON icon.", e);
            }
        }
        return null;
    }

    /**
     * Checks that the content of an imported thumbnail decodes as an image of the given media type, with a width
     * and height within the allowed limits. The dimensions are read from the image header before the image is
     * decoded, so an image that would decode to a very large bitmap is rejected without being decoded.
     *
     * @param content   Content of the thumbnail file
     * @param mediaType Media type detected from the content
     * @return true if the content is a valid image of the media type, false otherwise, including when no image
     * reader is available for the media type
     */
    private static boolean isValidThumbnailImage(byte[] content, String mediaType) {

        Iterator<ImageReader> readers = ImageIO.getImageReadersByMIMEType(mediaType);
        if (!readers.hasNext()) {
            if (log.isDebugEnabled()) {
                log.debug("No image reader is available to validate a thumbnail of type " + mediaType);
            }
            return false;
        }
        ImageReader reader = readers.next();
        try (ImageInputStream imageInputStream = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (imageInputStream == null) {
                return false;
            }
            reader.setInput(imageInputStream, true, true);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width <= 0 || height <= 0 || width > MAX_THUMBNAIL_DIMENSION || height > MAX_THUMBNAIL_DIMENSION) {
                if (log.isDebugEnabled()) {
                    log.debug("Thumbnail dimensions " + width + "x" + height + " are outside the allowed limits");
                }
                return false;
            }
            return reader.read(0) != null;
        } catch (IOException | RuntimeException e) {
            // Image readers report malformed content with IOException and, for some inputs, runtime exceptions
            if (log.isDebugEnabled()) {
                log.debug("Thumbnail content could not be decoded as " + mediaType, e);
            }
            return false;
        } finally {
            reader.dispose();
        }
    }

    /**
     * Checks whether the given content carries the given byte signature at the given offset.
     *
     * @param content   Content to check
     * @param signature Expected bytes
     * @param offset    Position in the content at which the signature is expected
     * @return true if the signature is present at the offset
     */
    private static boolean matchesSignature(byte[] content, byte[] signature, int offset) {

        if (content == null || content.length < offset + signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if (content[offset + i] != signature[i]) {
                return false;
            }
        }
        return true;
    }

    /**
     * This method adds the documents to the imported API or API Product.
     *
     * @param pathToArchive  Location of the extracted folder of the API or API Product
     * @param apiTypeWrapper Imported API or API Product
     * @param organization   Identifier of an Organization
     */
    private static void addDocumentation(String pathToArchive, ApiTypeWrapper apiTypeWrapper, APIProvider apiProvider,
                                         String organization) {

        String jsonContent = null;
        Identifier identifier = apiTypeWrapper.getId();
        String docDirectoryPath = pathToArchive + File.separator + ImportExportConstants.DOCUMENT_DIRECTORY;

        File documentsFolder = new File(docDirectoryPath);
        File[] fileArray = documentsFolder.listFiles();

        try {
            // Remove all documents associated with the API before update

            String uuidFromIdentifier = ApiMgtDAO.getInstance().getUUIDFromIdentifier(identifier, organization);
            List<Documentation> documents = apiProvider.getAllDocumentation(uuidFromIdentifier, organization);
            if (documents != null) {
                for (Documentation documentation : documents) {
                    apiProvider.removeDocumentation(uuidFromIdentifier, documentation.getId(), organization);
                }
            }

            if (documentsFolder.isDirectory() && fileArray != null) {
                //This loop locates the documents inside each repo
                for (File documentFile : fileArray) {
                    String folderName = documentFile.getName();
                    String individualDocumentFilePath = docDirectoryPath + File.separator + folderName;
                    String pathToYamlFile = individualDocumentFilePath + ImportExportConstants.DOCUMENT_FILE_NAME
                            + ImportExportConstants.YAML_EXTENSION;
                    String pathToJsonFile = individualDocumentFilePath + ImportExportConstants.DOCUMENT_FILE_NAME
                            + ImportExportConstants.JSON_EXTENSION;

                    // Load document file if exists
                    if (CommonUtil.checkFileExistence(pathToYamlFile)) {
                        if (log.isDebugEnabled()) {
                            log.debug("Found documents definition file " + pathToYamlFile);
                        }
                        String yamlContent = FileUtils.readFileToString(new File(pathToYamlFile));
                        jsonContent = CommonUtil.yamlToJson(yamlContent);
                    } else if (CommonUtil.checkFileExistence(pathToJsonFile)) {
                        //load as a json fallback
                        if (log.isDebugEnabled()) {
                            log.debug("Found documents definition file " + pathToJsonFile);
                        }
                        jsonContent = FileUtils.readFileToString(new File(pathToJsonFile));
                    } else {
                        // Handle no document files scenario
                        if (log.isDebugEnabled()) {
                            log.debug("No documents definition file found");
                        }
                        continue;
                    }

                    JsonElement configElement = new JsonParser().parse(jsonContent).getAsJsonObject()
                            .get(APIConstants.DATA);
                    DocumentDTO documentDTO = new Gson().fromJson(configElement.getAsJsonObject(), DocumentDTO.class);

                    // Adding doc content
                    String docSourceType = documentDTO.getSourceType().toString();
                    boolean docContentExists =
                            Documentation.DocumentSourceType.INLINE.toString().equalsIgnoreCase(docSourceType)
                                    || Documentation.DocumentSourceType.MARKDOWN.toString()
                                    .equalsIgnoreCase(docSourceType);
                    String apiOrApiProductId = (!apiTypeWrapper.isAPIProduct()) ?
                            apiTypeWrapper.getApi().getUuid() :
                            apiTypeWrapper.getApiProduct().getUuid();
                    String inlineContent = null;
                    String filePath = null;
                    if (docContentExists) {
                        try (FileInputStream inputStream = new FileInputStream(
                                individualDocumentFilePath + File.separator + folderName)) {
                            inlineContent = IOUtils.toString(inputStream, ImportExportConstants.CHARSET);
                        } catch (FileNotFoundException e) {
                            // For inline & Markdown docs, if the content file is not found, content will be a space.
                            inlineContent = " ";
                        }

                    } else if (ImportExportConstants.FILE_DOC_TYPE.equalsIgnoreCase(docSourceType)) {
                        filePath = documentDTO.getFileName();
                        if (StringUtils.isEmpty(filePath)) {
                            log.error("Document " + documentDTO.getName() + " not added due to missing fileName." +
                                    " API/API Product: " + identifier.getName());
                            continue;
                        }
                        try {
                            filePath = APIFileUtil.resolveFilePath(individualDocumentFilePath, filePath).toString();
                        } catch (APIManagementException e) {
                            log.error("Document " + documentDTO.getName() + " not added due to invalid file path." +
                                    " API/API Product: " + identifier.getName() + ". File path: " + filePath +
                                    ". File should reside in " + folderName);
                            continue;
                        }
                        if (!APIUtil.isSupportedFileType(filePath)) {
                            log.error("Document " + documentDTO.getName() + " not added due to unsupported file type." +
                                    " API/API Product: " + identifier.getName() + ". File path: " + filePath);
                            continue;
                        }
                    }

                    Documentation documentation = apiTypeWrapper.isAPIProduct() ?
                            PublisherCommonUtils
                                    .addDocumentationToAPI(documentDTO, apiTypeWrapper.getApiProduct().getUuid(),
                                            organization) :
                            PublisherCommonUtils.addDocumentationToAPI(documentDTO,
                                    apiTypeWrapper.getApi().getUuid(), organization);

                    if (docContentExists) {
                        PublisherCommonUtils.addDocumentationContent(documentation, apiProvider, apiOrApiProductId,
                                documentation.getId(), organization, inlineContent);
                    } else if (ImportExportConstants.FILE_DOC_TYPE.equalsIgnoreCase(docSourceType)) {
                        try (FileInputStream inputStream = new FileInputStream(filePath)) {
                            String docExtension = FilenameUtils.getExtension(filePath);
                            // Relativize the resolved path against the doc folder to get a clean relative path
                            String docFileName = Paths.get(individualDocumentFilePath)
                                    .relativize(Paths.get(filePath)).toString();
                            PublisherCommonUtils.addDocumentationContentForFile(inputStream, docExtension,
                                    docFileName, apiProvider, apiOrApiProductId, documentation.getId(),
                                    organization);
                        } catch (FileNotFoundException e) {
                            //this error is logged and ignored because documents are optional in an API
                            log.error("Failed to locate the document files of the API/API Product: " + apiTypeWrapper
                                    .getId().getName(), e);
                        }
                    }

                }
            }
        } catch (FileNotFoundException e) {
            //this error is logged and ignored because documents are optional in an API
            log.error("Failed to locate the document files of the API/API Product: " + identifier.getName(), e);
        } catch (APIManagementException | IOException e) {
            //this error is logged and ignored because documents are optional in an API
            log.error("Failed to add Documentations to API/API Product: " + identifier.getName(), e);
        }
    }

    public static String retrieveSequenceContent(String pathToArchive, boolean specific, String type,
                                                 String sequenceName) {

        String sequenceFileName = sequenceName + APIConstants.XML_EXTENSION;
        String sequenceFileLocation = null;
        if (APIConstants.API_CUSTOM_SEQUENCE_TYPE_IN.equals(type)) {
            sequenceFileLocation =
                    pathToArchive + ImportExportConstants.IN_SEQUENCE_LOCATION;
        } else if (APIConstants.API_CUSTOM_SEQUENCE_TYPE_OUT.equals(type)) {
            sequenceFileLocation =
                    pathToArchive + ImportExportConstants.OUT_SEQUENCE_LOCATION;

        } else if (APIConstants.API_CUSTOM_SEQUENCE_TYPE_FAULT.equals(type)) {
            sequenceFileLocation =
                    pathToArchive + ImportExportConstants.FAULT_SEQUENCE_LOCATION;
        }
        if (sequenceFileLocation != null) {
            if (specific) {
                if (sequenceFileLocation.endsWith(File.separator)) {
                    sequenceFileLocation = sequenceFileLocation + ImportExportConstants.CUSTOM_TYPE;
                } else {
                    sequenceFileLocation = sequenceFileLocation + File.separator + ImportExportConstants.CUSTOM_TYPE;
                }
            }
            sequenceFileLocation = sequenceFileLocation + File.separator + sequenceFileName;
            try {
                return retrieveSequenceContentFromLocation(sequenceFileLocation);
            } catch (IOException e) {
                log.error("Failed to add sequences into the registry : " + sequenceFileLocation, e);
            }
        }
        return null;
    }

    private static String retrieveSequenceContentFromLocation(String sequenceFileLocation)
            throws IOException {

        if (CommonUtil.checkFileExistence(sequenceFileLocation)) {
            File sequenceFile = new File(sequenceFileLocation);
            try (InputStream seqStream = new FileInputStream(sequenceFile)) {
                return IOUtils.toString(seqStream);
            }
        }
        return null;
    }

    /**
     * This method adds the WSDL to the registry, if there is a WSDL associated with the API.
     *
     * @param pathToArchive Location of the extracted folder of the API
     * @param importedApi   The imported API object
     * @param apiProvider   API Provider
     * @throws APIManagementException If an error occurs while adding WSDL
     */
    private static void addAPIWsdl(String pathToArchive, API importedApi, APIProvider apiProvider)
            throws APIManagementException {

        String wsdlFileName = importedApi.getId().getApiName() + "-" + importedApi.getId().getVersion()
                + APIConstants.WSDL_FILE_EXTENSION;
        String wsdlArchiveName = importedApi.getId().getApiName() + "-" + importedApi.getId().getVersion()
                + APIConstants.ZIP_FILE_EXTENSION;
        String wsdlFilePath = pathToArchive + ImportExportConstants.WSDL_LOCATION + wsdlFileName;
        String wsdlArchivePath = pathToArchive + ImportExportConstants.WSDL_LOCATION + wsdlArchiveName;

        String wsdlPath = null;
        String fileExtension = null;
        if (CommonUtil.checkFileExistence(wsdlFilePath)) {
            wsdlPath = wsdlFilePath;
            fileExtension = FilenameUtils.getExtension(wsdlPath);
        } else if (CommonUtil.checkFileExistence(wsdlArchivePath)) {
            wsdlPath = wsdlArchivePath;
            fileExtension = APIConstants.APPLICATION_ZIP;
        }

        if (!StringUtils.isEmpty(wsdlPath) && !StringUtils.isEmpty(fileExtension)) {
            try (FileInputStream inputStream = new FileInputStream(wsdlPath)) {
                String tenantDomain = RestApiCommonUtil.getLoggedInUserTenantDomain();
                PublisherCommonUtils.addWsdl(fileExtension, inputStream, importedApi, apiProvider, tenantDomain);

                //Update wsdl URL in importedAPI
                APIIdentifier apiIdentifier = importedApi.getId();
                if (apiIdentifier != null) {
                    String apiProviderName = apiIdentifier.getProviderName();
                    String apiName = apiIdentifier.getApiName();
                    String apiVersion = apiIdentifier.getVersion();
                    String apiSourcePath = RegistryPersistenceUtil.getAPIBasePath(apiProviderName, apiName, apiVersion);

                    String wsdlUrl;
                    if (APIConstants.APPLICATION_ZIP.equals(fileExtension)) {
                        wsdlUrl = apiSourcePath + RegistryConstants.PATH_SEPARATOR
                                + org.wso2.carbon.apimgt.persistence.APIConstants.API_WSDL_ARCHIVE_LOCATION
                                + apiProviderName
                                + org.wso2.carbon.apimgt.persistence.APIConstants.WSDL_PROVIDER_SEPERATOR
                                + apiName + apiVersion
                                + org.wso2.carbon.apimgt.persistence.APIConstants.ZIP_FILE_EXTENSION;
                    } else {
                        wsdlUrl = apiSourcePath + RegistryConstants.PATH_SEPARATOR
                                + RegistryPersistenceUtil.createWsdlFileName(apiProviderName, apiName, apiVersion);
                    }
                    String absoluteWSDLResourcePath = RegistryUtils.getAbsolutePath(RegistryContext.getBaseInstance(),
                            RegistryConstants.GOVERNANCE_REGISTRY_BASE_PATH) + wsdlUrl;

                    String wsdlRegistryPath;
                    if (MultitenantConstants.SUPER_TENANT_DOMAIN_NAME
                            .equalsIgnoreCase(tenantDomain)) {
                        wsdlRegistryPath =
                                RegistryConstants.PATH_SEPARATOR + "registry" + RegistryConstants.PATH_SEPARATOR +
                                        "resource" + absoluteWSDLResourcePath;
                    } else {
                        wsdlRegistryPath = "/t/" + tenantDomain + RegistryConstants.PATH_SEPARATOR + "registry"
                                + RegistryConstants.PATH_SEPARATOR + "resource" + absoluteWSDLResourcePath;
                    }
                    importedApi.setWsdlUrl(wsdlRegistryPath);
                }
            } catch (FileNotFoundException e) {
                throw new APIManagementException(
                        "WSDL file/archive of the API: " + importedApi.getId().getName() + " is not found.", e,
                        ExceptionCodes.NO_WSDL_FOUND_IN_WSDL_ARCHIVE);
            } catch (IOException e) {
                throw new APIManagementException(
                        "Error reading the WSDL file/archive of the API: " + importedApi.getId().getName(), e,
                        ExceptionCodes.CANNOT_PROCESS_WSDL_CONTENT);
            }
        }
    }

    /**
     * This method import endpoint certificate.
     *
     * @param pathToArchive location of the extracted folder of the API
     * @param importedApi   the imported API object
     * @throws APIImportExportException If an error occurs while importing endpoint certificates from file
     */
    private static void addEndpointCertificates(String pathToArchive, API importedApi, APIProvider apiProvider,
                                                int tenantId) throws APIManagementException {

        String jsonContent = null;
        String pathToEndpointsCertificatesDirectory =
                pathToArchive + File.separator + ImportExportConstants.ENDPOINT_CERTIFICATES_DIRECTORY;
        String pathToYamlFile = pathToEndpointsCertificatesDirectory + ImportExportConstants.ENDPOINTS_CERTIFICATE_FILE
                + ImportExportConstants.YAML_EXTENSION;
        String pathToJsonFile = pathToEndpointsCertificatesDirectory + ImportExportConstants.ENDPOINTS_CERTIFICATE_FILE
                + ImportExportConstants.JSON_EXTENSION;
        try {
            // try loading file as YAML
            if (CommonUtil.checkFileExistence(pathToYamlFile)) {
                if (log.isDebugEnabled()) {
                    log.debug("Found certificate file " + pathToYamlFile);
                }
                String yamlContent = FileUtils.readFileToString(new File(pathToYamlFile));
                jsonContent = CommonUtil.yamlToJson(yamlContent);
            } else if (CommonUtil.checkFileExistence(pathToJsonFile)) {
                // load as a json fallback
                if (log.isDebugEnabled()) {
                    log.debug("Found certificate file " + pathToJsonFile);
                }
                jsonContent = FileUtils.readFileToString(new File(pathToJsonFile));
            }
            if (jsonContent == null) {
                log.debug("No certificate file found to be added, skipping certificate import.");
                return;
            }
            JsonElement configElement = new JsonParser().parse(jsonContent).getAsJsonObject().get(APIConstants.DATA);
            JsonArray certificates = addFileContentToCertificates(configElement.getAsJsonArray(),
                    pathToEndpointsCertificatesDirectory);
            for (JsonElement certificate : certificates) {
                updateAPIWithCertificate(certificate, apiProvider, importedApi, tenantId);
            }
        } catch (IOException e) {
            throw new APIManagementException("Error in reading certificates file", e);
        }
    }

    /**
     * Add the certificate content to the object.
     *
     * @param certificates                Certificates array
     * @param pathToCertificatesDirectory File path to the certificates directory
     * @throws IOException If an error occurs while retrieving the certificate content from the file
     */
    private static JsonArray addFileContentToCertificates(JsonArray certificates, String pathToCertificatesDirectory)
            throws IOException {

        JsonArray modifiedCertificates = new JsonArray();
        for (JsonElement certificate : certificates) {
            JsonObject certificateObject = certificate.getAsJsonObject();
            String certificateFileName = certificateObject.get(ImportExportConstants.CERTIFICATE_FILE).getAsString();
            // Get the content of the certificate file from the relevant certificate file inside the certificates
            // directory and add it to the certificate
            String certificateContent = getFileContentOfCertificate(certificateFileName, pathToCertificatesDirectory);
            if (certificateObject.has(ImportExportConstants.CERTIFICATE_CONTENT_JSON_KEY)) {
                certificateObject.remove(ImportExportConstants.CERTIFICATE_CONTENT_JSON_KEY);
            }
            certificateObject.addProperty(ImportExportConstants.CERTIFICATE_CONTENT_JSON_KEY, certificateContent);
            modifiedCertificates.add(certificateObject);
        }
        return modifiedCertificates;
    }

    /**
     * Get the file content of a certificate in the Client-certificate directory.
     *
     * @param certificateFileName         Certificate file name
     * @param pathToCertificatesDirectory Path to client certificates directory
     * @return content of the certificate
     */
    private static String getFileContentOfCertificate(String certificateFileName, String pathToCertificatesDirectory)
            throws IOException {

        String certificateContent = null;
        File certificatesDirectory = new File(pathToCertificatesDirectory);
        File[] certificatesDirectoryListing = certificatesDirectory.listFiles();
        // Iterate the Endpoints certificates directory to get the relevant cert file
        if (certificatesDirectoryListing != null) {
            for (File endpointsCertificate : certificatesDirectoryListing) {
                if (StringUtils.equals(certificateFileName, endpointsCertificate.getName())) {
                    certificateContent = FileUtils.readFileToString(
                            new File(pathToCertificatesDirectory + File.separator + certificateFileName));
                    certificateContent = StringUtils.substringBetween(certificateContent,
                            APIConstants.BEGIN_CERTIFICATE_STRING, APIConstants.END_CERTIFICATE_STRING).trim();
                }
            }
        }
        return certificateContent;
    }

    /**
     * Update API with the certificate.
     * If certificate alias already exists for tenant in database, certificate content will be
     * updated in trust store. If cert alias does not exits in database for that tenant, add the certificate to
     * publisher and gateway nodes. In such case if alias already exits in the trust store, update the certificate
     * content for that alias.
     *
     * @param certificate Certificate JSON element
     * @param apiProvider API Provider
     * @param importedApi API to import
     * @param tenantId    Tenant Id
     */
    private static void updateAPIWithCertificate(JsonElement certificate, APIProvider apiProvider, API importedApi,
                                                 int tenantId) throws APIManagementException {

        String certificateFileName = certificate.getAsJsonObject().get(ImportExportConstants.CERTIFICATE_FILE)
                .getAsString();
        String certificateContent = certificate.getAsJsonObject()
                .get(ImportExportConstants.CERTIFICATE_CONTENT_JSON_KEY).getAsString();
        if (certificateContent == null) {
            throw new APIManagementException("Certificate " + certificateFileName + "is null");
        }
        String alias = certificate.getAsJsonObject().get(ImportExportConstants.ALIAS_JSON_KEY).getAsString();
        String endpoint = certificate.getAsJsonObject().get(ImportExportConstants.ENDPOINT_JSON_KEY).getAsString();
        try {
            if (apiProvider.isCertificatePresent(tenantId, alias) || (
                    ResponseCode.ALIAS_EXISTS_IN_TRUST_STORE.getResponseCode() == (apiProvider
                            .addCertificate(APIUtil.replaceEmailDomainBack(importedApi.getId().getProviderName()),
                                    certificateContent, alias, endpoint)))) {
                apiProvider.updateCertificate(certificateContent, alias);
            }
        } catch (APIManagementException e) {
            log.error("Error while importing certificate endpoint [" + endpoint + " ]" + "alias [" + alias +
                    " ] tenant user [" + APIUtil.replaceEmailDomainBack(importedApi.getId().getProviderName())
                    + "]", e);
        }
    }

    /**
     * Import client certificates for Mutual SSL related configuration.
     *
     * @param pathToArchive Location of the extracted folder of the API
     * @param apiProvider   API Provider
     * @param keyType       Key type of the certificate
     * @param organization  Identifier of the organization
     * @throws APIImportExportException
     */
    private static void addClientCertificates(String pathToArchive, APIProvider apiProvider,
                                              ApiTypeWrapper apiTypeWrapper, String keyType, String organization,
                                              boolean isOverwrite, int tenantId) throws APIManagementException {

        try {
            Identifier apiIdentifier = apiTypeWrapper.getId();
            List<ClientCertificateDTO> certificateMetadataDTOS = retrieveClientCertificates(pathToArchive, keyType);
            for (ClientCertificateDTO certDTO : certificateMetadataDTOS) {
                int certResponseCode = apiProvider.addClientCertificate(
                        APIUtil.replaceEmailDomainBack(apiIdentifier.getProviderName()), apiTypeWrapper,
                        certDTO.getCertificate(), certDTO.getAlias(), certDTO.getTierName(), keyType, organization);
                if (ResponseCode.ALIAS_EXISTS_IN_TRUST_STORE.getResponseCode() == certResponseCode) {
                    if (isOverwrite) {
                        apiProvider.updateClientCertificate(certDTO.getCertificate(), certDTO.getAlias(),
                                apiTypeWrapper, certDTO.getTierName(), keyType, tenantId, organization);
                    }
                } else if (ResponseCode.ALIAS_EXISTS_IN_API_REVISION.getResponseCode() == certResponseCode) {
                    /* The alias is reserved by a revision of a different API. There is no current API entry to
                       update, so the certificate cannot be imported for this API. Log it rather than failing the
                       whole import, but never drop it silently. */
                    log.warn("The client certificate with alias " + certDTO.getAlias() + " was not imported for "
                            + apiIdentifier + " because the alias is held by a revision of another API or API "
                            + "Product in this tenant. The API is imported without this client certificate.");
                }
            }
        } catch (APIManagementException e) {
            throw new APIManagementException("Error while importing client certificate", e);
        }
    }

    public static List<ClientCertificateDTO> retrieveClientCertificates(String pathToArchive, String keyType)
            throws APIManagementException {

        String jsonContent = null;
        String foundPath = null;
        // Need to check for certs in this path to preserve the behavior for migrating users
        String oldPathToClientCertificatesDirectory =
                pathToArchive + File.separator + ImportExportConstants.CLIENT_CERTIFICATES_DIRECTORY;
        /*
         since the certificate file is named by the alias, this also need to store in two separate directories
         considering the key type, to support same alias for production and sandbox
         */
        String pathToClientCertificatesDirectory = oldPathToClientCertificatesDirectory + File.separator + keyType;
        List<String> pathsToCheck = new ArrayList<>();
        pathsToCheck.add(pathToClientCertificatesDirectory);
        if (APIConstants.API_KEY_TYPE_PRODUCTION.equals(keyType)) {
            // check the old path in the production scenario only
            pathsToCheck.add(oldPathToClientCertificatesDirectory);
        }

        try {
            for (String path : pathsToCheck) {
                String content = getCertificateData(path);
                if (content != null) {
                    jsonContent = content;
                    foundPath = path;
                    break;
                }
            }
            if (jsonContent == null) {
                log.debug("No client certificate file found to be added, skipping");
                return new ArrayList<>();
            }
            JsonElement configElement = new JsonParser().parse(jsonContent).getAsJsonObject().get(APIConstants.DATA);
            JsonArray modifiedCertificatesData = addFileContentToCertificates(configElement.getAsJsonArray(),
                    foundPath);

            Gson gson = new Gson();
            return gson.fromJson(modifiedCertificatesData, new TypeToken<ArrayList<ClientCertificateDTO>>() {
            }.getType());
        } catch (IOException e) {
            throw new APIManagementException("Error in reading certificates file", e);
        }
    }

    /**
     * Get certificate data from the given path
     *
     * @param basePath base path to look for certs
     * @return certificate data in json format
     * @throws IOException when error occurs while reading the file
     */
    private static String getCertificateData(String basePath) throws IOException {
        String pathToYamlFile = basePath + ImportExportConstants.CLIENT_CERTIFICATE_FILE
                + ImportExportConstants.YAML_EXTENSION;
        String pathToJsonFile = basePath + ImportExportConstants.CLIENT_CERTIFICATE_FILE
                + ImportExportConstants.JSON_EXTENSION;
        String jsonContent = null;
        // try loading file as YAML
        if (CommonUtil.checkFileExistence(pathToYamlFile)) {
            if (log.isDebugEnabled()) {
                log.debug("Found client certificate file " + pathToYamlFile);
            }
            String yamlContent = FileUtils.readFileToString(new File(pathToYamlFile));
            jsonContent = CommonUtil.yamlToJson(yamlContent);
        } else if (CommonUtil.checkFileExistence(pathToJsonFile)) {
            // load as a json fallback
            if (log.isDebugEnabled()) {
                log.debug("Found client certificate file " + pathToJsonFile);
            }
            jsonContent = FileUtils.readFileToString(new File(pathToJsonFile));
        }
        return jsonContent;
    }

    /**
     * Retrieves endpoint configurations from a given archive path.
     * The method attempts to load the endpoint configurations from either a YAML or JSON file.
     *
     * @param pathToArchive The file path to the archive containing endpoint configuration files.
     * @return A list of EndpointDTO objects parsed from the retrieved configuration file.
     * @throws APIManagementException If an error occurs while reading the endpoint file.
     */
    public static List<EndpointDTO> retrieveEndpointConfigs(String pathToArchive)
            throws APIManagementException {

        String jsonContent = null;

        String pathToYamlFile = pathToArchive + File.separator + ImportExportConstants.ENDPOINTS_FILE
                + ImportExportConstants.YAML_EXTENSION;
        String pathToJsonFile = pathToArchive + File.separator + ImportExportConstants.ENDPOINTS_FILE
                + ImportExportConstants.JSON_EXTENSION;
        try {
            if (CommonUtil.checkFileExistence(pathToYamlFile)) {
                log.debug("Found endpoint file " + pathToYamlFile);
                String yamlContent = FileUtils.readFileToString(new File(pathToYamlFile));
                jsonContent = CommonUtil.yamlToJson(yamlContent);
            } else if (CommonUtil.checkFileExistence(pathToJsonFile)) {
                log.debug("Found endpoint file " + pathToJsonFile);
                jsonContent = FileUtils.readFileToString(new File(pathToJsonFile));
            }
            if (jsonContent == null) {
                log.debug("No endpoint file found to be added, skipping");
                return new ArrayList<>();
            }
            JsonElement endpointsElement = new JsonParser().parse(jsonContent).getAsJsonObject().get(APIConstants.DATA);
            JsonArray endpointsArray = endpointsElement.getAsJsonArray();
            return new Gson().fromJson(endpointsArray, new TypeToken<ArrayList<EndpointDTO>>() {
            }.getType());
        } catch (IOException e) {
            throw new APIManagementException("Error in reading endpoint file", e);
        }
    }

    /**
     * This method adds API sequences to the imported API. If the sequence is a newly defined one, it is added.
     *
     * @param importedApi    API
     * @param swaggerContent Swagger Content
     * @param apiProvider    API Provider
     * @throws APIManagementException If an error occurs while updating the API or generating the sequences
     * @throws FaultGatewaysException If an error occurs while updating the API
     */
    private static void addSOAPToREST(API importedApi, String swaggerContent, APIProvider apiProvider)
            throws APIManagementException, FaultGatewaysException {

        String tenantDomain = RestApiCommonUtil.getLoggedInUserTenantDomain();
        PublisherCommonUtils
                .updateAPIBySettingGenerateSequencesFromSwagger(swaggerContent, importedApi, apiProvider, tenantDomain);
    }
    
    /**
     * This method retrieve soap to rest sequences from the exported zip file.
     * 
     * @param extractedFolderPath folder path.
     * @return List<SOAPToRestSequence> list of soap to rest sequences
     * @throws APIManagementException
     */
    private static List<SOAPToRestSequence> getSOAPToRESTSequences(String extractedFolderPath)
            throws APIManagementException {

        List<SOAPToRestSequence> list = new ArrayList<SOAPToRestSequence>();
        try {
            String folderName = extractedFolderPath + File.separator + SOAPTOREST;
            String[] directions = { IN, OUT };
            if (APIUtil.checkFileExistence(folderName)) {
                for (int i = 0; i < directions.length; i++) {
                    String sequenceFolderName = folderName + File.separator + directions[i];
                    if (APIUtil.checkFileExistence(sequenceFolderName)) {
                        File sequenceFolder = new File(sequenceFolderName);
                        File[] listOfFiles = sequenceFolder.listFiles();
                        if (listOfFiles != null) {
                            for (File file : listOfFiles) {
                                if (file.isFile() && file.getName().endsWith(".xml")) {
                                    if (log.isDebugEnabled()) {
                                        log.debug("Found sequence " + file.getName() + " in " + sequenceFolder);
                                    }
                                    String operation = file.getName().replace(".xml", "");
                                    // Find the last underscore in the string
                                    int lastUnderscoreIndex = operation.lastIndexOf('_');
                                    // Split the string from the last underscore
                                    //String path = "/" + operation.substring(0, lastUnderscoreIndex);
                                    String path = operation.substring(0, lastUnderscoreIndex);
                                    String method = operation.substring(lastUnderscoreIndex + 1);
                                    String content = FileUtils.readFileToString(file);
                                    Direction direction = IN.equals(directions[i]) ? Direction.IN : Direction.OUT;
                                    SOAPToRestSequence seq = new SOAPToRestSequence(method, path, content, direction);
                                    list.add(seq);
                                }
                            }
                        }

                    }
                }
            }
        } catch (IOException e) {
            throw new APIManagementException("Error while reading sequences from path: " + extractedFolderPath, e,
                    ExceptionCodes.ERROR_READING_META_DATA);
        }
        return list;
    }
    
    public static List<SoapToRestMediationDto> retrieveSoapToRestFlowMediations(String pathToArchive, String type)
            throws APIManagementException {

        List<SoapToRestMediationDto> soapToRestMediationDtoList = new ArrayList<>();
        String fileLocation = null;
        if (IN.equals(type)) {
            fileLocation = pathToArchive + File.separator + SOAPTOREST + File.separator + IN;
        } else if (OUT.equals(type)) {
            fileLocation = pathToArchive + File.separator + SOAPTOREST + File.separator + OUT;
        }
        if (CommonUtil.checkFileExistence(fileLocation)) {
            Path flowDirectory = Paths.get(fileLocation);
            try (DirectoryStream<Path> stream = Files.newDirectoryStream(flowDirectory)) {
                for (Path file : stream) {
                    String fileName = file.getFileName().toString();
                    String method = "";
                    String resource = "";
                    if (fileName.split(".xml").length != 0) {
                        method =
                                fileName.split(".xml")[0].substring(file.getFileName().toString().lastIndexOf("_") + 1);
                        resource = fileName.substring(0, fileName.lastIndexOf("_"));
                    }
                    try (InputStream inputFlowStream = new FileInputStream(file.toFile())) {
                        String content = IOUtils.toString(inputFlowStream);
                        SoapToRestMediationDto soapToRestMediationDto = new SoapToRestMediationDto(resource, method,
                                content);
                        soapToRestMediationDtoList.add(soapToRestMediationDto);
                    }
                }
            } catch (IOException e) {
                throw new APIManagementException("Error while reading mediation content", e);
            }
        }
        return soapToRestMediationDtoList;
    }

    /**
     * Method created to add inflow and outflow mediation logic.
     *
     * @param sequenceData       Inflow and outflow directory
     * @param registry           Registry
     * @param soapToRestLocation Folder location
     * @throws APIImportExportException If an error occurs while importing/storing SOAP to REST mediation logic
     */
    private static void importMediationLogic(SoapToRestMediationDto sequenceData, Registry registry,
                                             String soapToRestLocation)
            throws APIManagementException {

        String fileName = sequenceData.getResource().concat("_").concat(sequenceData.getMethod()).concat(".xml");
        try {
            byte[] inSeqData = sequenceData.getContent().getBytes();
            Resource inSeqResource = registry.newResource();
            inSeqResource.setContent(inSeqData);
            inSeqResource.addProperty(SOAPToRESTConstants.METHOD, sequenceData.getMethod());
            inSeqResource.setMediaType("text/xml");
            registry.put(soapToRestLocation + RegistryConstants.PATH_SEPARATOR + fileName, inSeqResource);

        } catch (DirectoryIteratorException e) {
            throw new APIManagementException("Error in importing SOAP to REST mediation logic", e);
        } catch (RegistryException e) {
            throw new APIManagementException("Error in storing imported SOAP to REST mediation logic", e);
        }
    }

    /**
     * This method returns the life cycle actions which can be used to transit from currentStatus to targetStatus.
     *
     * @param currentStatus Current status to do status transition
     * @param targetStatus  Target status to do status transition
     * @return Life cycle actions or null if target is not reachable
     * @throws APIManagementException If getting lifecycle action failed
     */
    public static Map<String, String> getLifeCycleActions(String currentStatus, String targetStatus)
            throws APIManagementException {

        Map<String, String> lifeCycleActions = new LinkedHashMap<>();
        // No need to change the lifecycle if both the statuses are same
        if (!StringUtils.equalsIgnoreCase(currentStatus, targetStatus) && StringUtils.isNotEmpty(targetStatus)) {
            LCManager lcManager = LCManagerFactory.getInstance().getLCManager();
            if (StringUtils.equals(targetStatus, APIStatus.BLOCKED.toString()) || StringUtils.equals(targetStatus,
                    APIStatus.DEPRECATED.toString()) || StringUtils.equals(targetStatus,
                    APIStatus.RETIRED.toString())) {
                if (StringUtils.equals(currentStatus, APIStatus.CREATED.toString())) {
                    lifeCycleActions.put(APIStatus.PUBLISHED.toString(),
                            lcManager.getTransitionAction(currentStatus.toUpperCase(), APIStatus.PUBLISHED.toString()));
                    currentStatus = APIStatus.PUBLISHED.toString();
                }
                if (StringUtils.equals(targetStatus, APIStatus.RETIRED.toString())) {
                    // The API should be Deprecated prior Retiring the API
                    lifeCycleActions.put(APIStatus.DEPRECATED.toString(),
                            lcManager.getTransitionAction(currentStatus.toUpperCase(),
                                    APIStatus.DEPRECATED.toString()));
                    currentStatus = APIStatus.DEPRECATED.toString();
                }
            }
            lifeCycleActions.put(targetStatus,
                    lcManager.getTransitionAction(currentStatus.toUpperCase(), targetStatus.toUpperCase()));
        }
        return lifeCycleActions;
    }

    /**
     * This method changes the lifecycle status of an API
     *
     * @param lifecycleActions Life cycle actions map
     * @param currentStatus    Current lifecycle status
     * @param apiTypeWrapper   API or API Product
     * @throws APIManagementException if an error occurs while changing the lifecycle status
     */
    private static void changeLifeCycleStatus(Map<String, String> lifecycleActions, String currentStatus,
                                              ApiTypeWrapper apiTypeWrapper) throws APIManagementException {

        if (!lifecycleActions.isEmpty()) {
            for (Map.Entry<String, String> lifeCycleAction : lifecycleActions.entrySet()) {
                // Change API the life cycle if the state transition is required
                if (StringUtils.isNotEmpty(lifeCycleAction.getValue())) {
                    log.info("Changing lifecycle from " + currentStatus + " to " + lifeCycleAction.getKey());
                    String lcCheckList = "";
                    if (StringUtils.equals(lifeCycleAction.getValue(), APIConstants.LC_PUBLISH_LC_STATE)) {
                        lcCheckList = "Requires re-subscription when publishing the API:" + true;
                    }
                    PublisherCommonUtils.changeApiOrApiProductLifecycle(lifeCycleAction.getValue(), apiTypeWrapper,
                            lcCheckList, apiTypeWrapper.getOrganization());
                    currentStatus = lifeCycleAction.getKey();
                }
            }
        }
    }

    /**
     * This method imports an API Product.
     *
     * @param extractedFolderPath Location of the extracted folder of the API Product
     * @param preserveProvider    Decision to keep or replace the provider
     * @param overwriteAPIProduct Whether to update the API Product or not
     * @param overwriteAPIs       Whether to update the dependent APIs or not
     * @param organization        Organization Identifier
     * @param importAPIs          Whether to import the dependent APIs or not
     * @throws APIImportExportException If there is an error in importing an API
     */
    public static APIProduct importApiProduct(String extractedFolderPath, Boolean preserveProvider,
                                              Boolean rotateRevision, Boolean overwriteAPIProduct,
                                              Boolean overwriteAPIs, Boolean importAPIs,
                                              String[] tokenScopes, String organization) throws APIManagementException {

        String userName = RestApiCommonUtil.getLoggedInUsername();
        String currentTenantDomain = MultitenantUtils.getTenantDomain(APIUtil.replaceEmailDomainBack(userName));
        APIProduct importedApiProduct = null;
        JsonArray deploymentInfoArray = null;
        String currentStatus;
        String targetStatus;
        // Map to store the target life cycle state as key and life cycle action as the value
        Map<String, String> lifecycleActions;

        try {
            JsonElement jsonObject = retrieveValidatedDTOObject(extractedFolderPath, preserveProvider, userName,
                    ImportExportConstants.TYPE_API_PRODUCT);
            APIProductDTO importedApiProductDTO = new Gson().fromJson(jsonObject, APIProductDTO.class);

            // If the provided dependent APIs params config is null, it means this happening when importing an API (not
            // because when importing a dependent API of an API Product). Hence, try to retrieve the definition from
            // the API folder path
            JsonObject paramsConfigObject = APIControllerUtil.resolveAPIControllerEnvParams(extractedFolderPath);
            // If above the params configurations are not null, then resolve those
            if (paramsConfigObject != null) {
                importedApiProductDTO = APIControllerUtil
                        .injectEnvParamsToAPIProduct(importedApiProductDTO, paramsConfigObject, extractedFolderPath);
                JsonElement deploymentsParam = paramsConfigObject.get(ImportExportConstants.DEPLOYMENT_ENVIRONMENTS);
                if (deploymentsParam != null && !deploymentsParam.isJsonNull()) {
                    deploymentInfoArray = deploymentsParam.getAsJsonArray();
                }
            }

            // Validate API Product Context
            APIUtil.validateAPIContext(importedApiProductDTO.getContext(), importedApiProductDTO.getName());

            APIProvider apiProvider = RestApiCommonUtil.getLoggedInUserProvider();

            // Check whether the API resources are valid
            checkAPIProductResourcesValid(extractedFolderPath, userName, apiProvider, importedApiProductDTO,
                    preserveProvider, organization);

            targetStatus = importedApiProductDTO.getState().toString();

            if (importAPIs) {
                // Import dependent APIs only if it is asked (the UUIDs of the dependent APIs will be updated here if a
                // fresh import happens)
                importedApiProductDTO = importDependentAPIs(extractedFolderPath, userName, preserveProvider,
                        apiProvider, overwriteAPIs, rotateRevision, importedApiProductDTO, tokenScopes, organization);
            } else {
                // Even we do not import APIs, the UUIDs of the dependent APIs should be updated if the APIs are
                // already in the APIM
                importedApiProductDTO = updateDependentApiUuids(importedApiProductDTO, apiProvider,
                        currentTenantDomain, organization);
            }

            APIProduct targetApiProduct = retrieveApiProductToOverwrite(importedApiProductDTO.getName(),
                    importedApiProductDTO.getVersion(), currentTenantDomain, apiProvider, Boolean.TRUE, organization);

            // If the overwrite is set to true (which means an update), retrieve the existing API
            if (Boolean.TRUE.equals(overwriteAPIProduct) && targetApiProduct != null) {
                log.info("Existing API Product found, attempting to update it...");
                currentStatus = targetApiProduct.getState();
                importedApiProduct = PublisherCommonUtils.updateApiProduct(targetApiProduct, importedApiProductDTO,
                        RestApiCommonUtil.getLoggedInUserProvider(), userName, currentTenantDomain);
            } else {
                if (targetApiProduct == null && Boolean.TRUE.equals(overwriteAPIProduct)) {
                    log.info("Cannot find : " + importedApiProductDTO.getName() + ". Creating it.");
                }
                currentStatus = APIStatus.CREATED.toString();
                if (APIStatus.PUBLISHED.toString().equalsIgnoreCase(targetStatus)
                        && importedApiProductDTO.getPolicies() != null
                        && importedApiProductDTO.getPolicies().isEmpty()
                        && importedApiProductDTO.getSecurityScheme() != null
                        && (importedApiProductDTO.getSecurityScheme().contains(APIConstants.DEFAULT_API_SECURITY_OAUTH2)
                        || importedApiProductDTO.getSecurityScheme().contains(APIConstants.API_SECURITY_API_KEY))
                        && APIUtil.isSubscriptionValidationDisablingAllowed(organization)) {
                    importedApiProductDTO.setPolicies(Arrays
                                .asList(APIConstants.DEFAULT_SUB_POLICY_SUBSCRIPTIONLESS));

                }
                importedApiProduct = PublisherCommonUtils
                        .addAPIProductWithGeneratedSwaggerDefinition(importedApiProductDTO,
                                importedApiProductDTO.getProvider(), organization);
            }

            // Retrieving the life cycle actions to do the lifecycle state change explicitly later
            lifecycleActions = getLifeCycleActions(currentStatus, targetStatus);

            // Add/update swagger of API Product
            importedApiProduct = updateApiProductSwagger(extractedFolderPath, importedApiProduct.getUuid(),
                    importedApiProduct, apiProvider, currentTenantDomain);

            // Since Image, documents and client certificates are optional, exceptions are logged and ignored in
            // implementation
            ApiTypeWrapper apiTypeWrapperWithUpdatedApiProduct = new ApiTypeWrapper(importedApiProduct);
            addThumbnailImage(extractedFolderPath, apiTypeWrapperWithUpdatedApiProduct, apiProvider);
            addDocumentation(extractedFolderPath, apiTypeWrapperWithUpdatedApiProduct, apiProvider, organization);

            if (log.isDebugEnabled()) {
                log.debug("Mutual SSL enabled. Importing client certificates.");
            }
            int tenantId = APIUtil.getTenantId(RestApiCommonUtil.getLoggedInUsername());
            addClientCertificates(extractedFolderPath, apiProvider, apiTypeWrapperWithUpdatedApiProduct,
                    APIConstants.API_KEY_TYPE_PRODUCTION, organization, overwriteAPIProduct, tenantId);
            addClientCertificates(extractedFolderPath, apiProvider, apiTypeWrapperWithUpdatedApiProduct,
                    APIConstants.API_KEY_TYPE_SANDBOX, organization, overwriteAPIProduct, tenantId);

            // Change API Product lifecycle if state transition is required
            if (!lifecycleActions.isEmpty()) {
                changeLifeCycleStatus(lifecycleActions, currentStatus, new ApiTypeWrapper(importedApiProduct));
            }
            importedApiProduct.setState(targetStatus);

            if (deploymentInfoArray == null) {
                // If the params have not overwritten the deployment environments, yaml file will be read
                deploymentInfoArray = retrieveDeploymentLabelsFromArchive(extractedFolderPath, false);
            }
            List<APIRevisionDeployment> apiProductRevisionDeployments = getValidatedDeploymentsList(deploymentInfoArray,
                    currentTenantDomain, apiProvider, organization);
            if (apiProductRevisionDeployments.size() > 0) {
                String importedAPIUuid = importedApiProduct.getUuid();
                String revisionId;
                APIRevision apiProductRevision = new APIRevision();
                apiProductRevision.setApiUUID(importedAPIUuid);
                apiProductRevision.setDescription("Revision created after importing the API Product");
                try {
                    revisionId = apiProvider.addAPIProductRevision(apiProductRevision, organization);
                    if (log.isDebugEnabled()) {
                        log.debug("A new revision has been created for API Product " +
                                importedApiProduct.getId().getName() + "_"
                                + importedApiProduct.getId().getVersion() + " with ID: " + revisionId);
                    }
                } catch (APIManagementException e) {
                    //if the revision count is more than 5, addAPIProductRevision will throw an exception. If
                    // rotateRevision enabled, earliest revision will be deleted before creating a revision again
                    if (e.getErrorHandler().getErrorCode() ==
                            ExceptionCodes.from(ExceptionCodes.MAXIMUM_REVISIONS_REACHED).getErrorCode() &&
                            rotateRevision) {
                        String earliestRevisionUuid = apiProvider.getEarliestRevisionUUID(importedAPIUuid);
                        List<APIRevisionDeployment> deploymentsList =
                                apiProvider.getAPIRevisionDeploymentList(earliestRevisionUuid);
                        //if the earliest revision is already deployed in gateway environments, it will be undeployed
                        //before deleting
                        apiProvider
                                .undeployAPIProductRevisionDeployment(importedAPIUuid, earliestRevisionUuid,
                                        deploymentsList);
                        apiProvider.deleteAPIProductRevision(importedAPIUuid, earliestRevisionUuid, organization);
                        revisionId = apiProvider.addAPIProductRevision(apiProductRevision, organization);
                        if (log.isDebugEnabled()) {
                            log.debug("Revision ID: " + earliestRevisionUuid + " has been undeployed from " +
                                    deploymentsList.size() + " gateway environments and created a new revision ID: " +
                                    revisionId + " for API Product " + importedApiProduct.getId().getName() + "_" +
                                    importedApiProduct.getId().getVersion());
                        }
                    } else {
                        throw e;
                    }
                }

                //Once the new revision successfully created, artifacts will be deployed in mentioned gateway
                //environments
                Map<String, String> complianceResult = PublisherCommonUtils.
                        checkGovernanceComplianceSync(importedApiProduct.getUuid(),
                        APIMGovernableState.API_CREATE, ArtifactType.API, organization, revisionId, null);
                if (!complianceResult.isEmpty()
                        && complianceResult.get(APIConstants.GOVERNANCE_COMPLIANCE_KEY) != null
                        && !Boolean.parseBoolean(complianceResult.get(APIConstants.GOVERNANCE_COMPLIANCE_KEY))) {
                    throw new APIComplianceException(complianceResult
                            .get(APIConstants.GOVERNANCE_COMPLIANCE_ERROR_MESSAGE));

                }
                PublisherCommonUtils.checkGovernanceComplianceAsync(importedAPIUuid, APIMGovernableState.API_CREATE,
                        ArtifactType.API, organization);
                apiProvider.deployAPIProductRevision(importedAPIUuid, revisionId, apiProductRevisionDeployments);
            } else {
                log.info("Valid deployment environments were not found for the imported artifact. Hence not deployed" +
                        " in any of the gateway environments.");
            }

            return importedApiProduct;
        } catch (IOException e) {
            // Error is logged and APIImportExportException is thrown because adding API Product and swagger are
            // mandatory steps
            throw new APIManagementException(
                    "Error while reading API Product meta information from path: " + extractedFolderPath, e);
        } catch (FaultGatewaysException e) {
            throw new APIManagementException(
                    "Error while updating API Product: " + importedApiProduct.getId().getName(), e);
        } catch (APIManagementException e) {
            String errorMessage = "Error while importing API Product: ";
            if (importedApiProduct != null) {
                errorMessage +=
                        importedApiProduct.getId().getName() + StringUtils.SPACE + APIConstants.API_DATA_VERSION + ": "
                                + importedApiProduct.getId().getVersion();
            }
            throw new APIManagementException(errorMessage + " " + e.getMessage(), e);
        }
    }

    /**
     * This method checks whether the resources in the API Product are valid.
     *
     * @param path             Location of the extracted folder of the API Product
     * @param currentUser      The current logged in user
     * @param apiProvider      API provider
     * @param apiProductDto    API Product DTO
     * @param preserveProvider
     * @param organization
     * @throws IOException            If there is an error while reading an API file
     * @throws APIManagementException If failed to get the API Provider of an API,
     *                                or failed when checking the existence of an API
     */
    private static void checkAPIProductResourcesValid(String path, String currentUser, APIProvider apiProvider,
                                                      APIProductDTO apiProductDto, Boolean preserveProvider,
                                                      String organization)
            throws IOException, APIManagementException {

        // Get dependent APIs in the API Product
        List<ProductAPIDTO> apis = apiProductDto.getApis();

        String apisDirectoryPath = path + File.separator + ImportExportConstants.APIS_DIRECTORY;
        File apisDirectory = new File(apisDirectoryPath);
        File[] apisDirectoryListing = apisDirectory.listFiles();

        if (apisDirectoryListing != null) {
            for (File apiDirectory : apisDirectoryListing) {
                String apiDirectoryPath =
                        path + File.separator + ImportExportConstants.APIS_DIRECTORY + File.separator + apiDirectory
                                .getName();
                APIDTO apiDto = ImportUtils.getImportAPIDto(apiDirectoryPath, null,
                        preserveProvider, currentUser);
                String apiName = apiDto.getName();
                String apiVersion = apiDto.getVersion();

                String swaggerContent = loadSwaggerFile(apiDirectoryPath);
                APIDefinition apiDefinition = OASParserUtil.getOASParser(swaggerContent);
                Set<URITemplate> apiUriTemplates = apiDefinition.getURITemplates(swaggerContent);

                for (ProductAPIDTO apiFromProduct : apis) {
                    if (StringUtils.equals(apiFromProduct.getName(), apiName) && StringUtils
                            .equals(apiFromProduct.getVersion(), apiVersion)) {
                        List<APIOperationsDTO> invalidApiOperations = filterInvalidProductResources(
                                apiFromProduct.getOperations(), apiUriTemplates);

                        // If there are still product resources to be checked (which were not able to find in the
                        // dependent APIs inside the directory) check whether those are already inside APIM
                        if (!invalidApiOperations.isEmpty()) {
                            // Get the provider of the API if the API is in current user's tenant domain.
                            API api = retrieveApiToOverwrite(apiName, apiVersion,
                                    MultitenantUtils.getTenantDomain(APIUtil.replaceEmailDomainBack(currentUser)),
                                    apiProvider, Boolean.FALSE, organization);
                            invalidApiOperations = filterInvalidProductResources(invalidApiOperations,
                                    api.getUriTemplates());
                        }

                        // invalidApiOperations is not empty means, at least one of the resources of the API
                        // Product does not have corresponding API resources neither inside the importing directory nor
                        // inside the APIM
                        if (!invalidApiOperations.isEmpty()) {
                            List<String> invalidOperationList = new ArrayList();
                            for (APIOperationsDTO dto : invalidApiOperations) {
                                invalidOperationList.add(dto.getVerb() + ":" + dto.getTarget());
                            }
                            String errorMessage = "Cannot find API resources for some API Product resources.";
                            throw new APIMgtResourceNotFoundException(errorMessage,
                                        ExceptionCodes.from(ExceptionCodes.INVALID_API_RESOURCES_FOR_API_PRODUCT,
                                                StringUtils.join(invalidOperationList, ", ")));
                        }
                    }
                }
            }
        }
    }

    /**
     * This method filter the invalid resources in the API Product by matching with the URI Templates of a particular
     * dependent API.
     *
     * @param apiProductOperations Operations from API Product
     * @param apiUriTemplates      URI Templates of the dependent API
     *                             (either inside the import directory or already inside the APIM)
     * @return Invalid API operations
     */
    private static List<APIOperationsDTO> filterInvalidProductResources(List<APIOperationsDTO> apiProductOperations,
                                                                        Set<URITemplate> apiUriTemplates) {

        List<APIOperationsDTO> apiOperations = new ArrayList<>(apiProductOperations);
        for (URITemplate apiUriTemplate : apiUriTemplates) {
            // If the URI Template is Available in the API, remove it from the list since it is valid
            apiOperations.removeIf(
                    apiOperation -> StringUtils.equals(apiOperation.getVerb(), apiUriTemplate.getHTTPVerb())
                            && StringUtils.equals(apiOperation.getTarget(), apiUriTemplate.getUriTemplate()));
        }
        return apiOperations;
    }

    /**
     * This method imports dependent APIs of the API Product.
     *
     * @param path                     Location of the extracted folder of the API Product
     * @param currentUser              The current logged in user
     * @param isDefaultProviderAllowed Decision to keep or replace the provider
     * @param apiProvider              API provider
     * @param overwriteAPIs            Whether to overwrite the APIs or not
     * @param apiProductDto            API Product DTO
     * @param tokenScopes              Scopes of the token
     * @param organization             Organization Identifier
     * @return Modified API Product DTO with the correct API UUIDs
     * @throws IOException              If there is an error while reading an API file
     * @throws APIImportExportException If there is an error in importing an API
     * @throws APIManagementException   If failed to get the API Provider of an API, or failed when
     *                                  checking the existence of an API
     */
    private static APIProductDTO importDependentAPIs(String path, String currentUser, boolean isDefaultProviderAllowed,
                                                     APIProvider apiProvider, boolean overwriteAPIs,
                                                     Boolean rotateRevision, APIProductDTO apiProductDto,
                                                     String[] tokenScopes, String organization) throws IOException,
            APIManagementException {

        JsonObject dependentAPIParamsConfigObject = null;
        // Retrieve the dependent APIs param configurations from the params file of the API Product
        JsonObject dependentAPIsParams = APIControllerUtil.getDependentAPIsParams(path);
        String apisDirectoryPath = path + File.separator + ImportExportConstants.APIS_DIRECTORY;
        File apisDirectory = new File(apisDirectoryPath);
        File[] apisDirectoryListing = apisDirectory.listFiles();

        if (apisDirectoryListing != null) {
            for (File apiDirectory : apisDirectoryListing) {
                String apiDirectoryPath =
                        path + File.separator + ImportExportConstants.APIS_DIRECTORY + File.separator + apiDirectory
                                .getName();

                // If the param configurations of the dependent APIs are available, the configurations of the current
                // API in the API directory will be retrieved if available
                if (dependentAPIsParams != null) {
                    dependentAPIParamsConfigObject = APIControllerUtil
                            .getDependentAPIParams(dependentAPIsParams, apiDirectory.getName());
                    // If the "certificates" directory is specified, copy it inside Deployment directory of the
                    // dependent API since there may be certificates required for APIs
                    String deploymentCertificatesDirectoryPath = path + ImportExportConstants.DEPLOYMENT_DIRECTORY
                            + ImportExportConstants.CERTIFICATE_DIRECTORY;
                    if (CommonUtil.checkFileExistence(deploymentCertificatesDirectoryPath)) {
                        try {
                            CommonUtil.copyDirectory(deploymentCertificatesDirectoryPath,
                                    apiDirectoryPath + ImportExportConstants.DEPLOYMENT_DIRECTORY
                                            + ImportExportConstants.CERTIFICATE_DIRECTORY);
                        } catch (APIImportExportException e) {
                            throw new APIManagementException(
                                    "Error while copying the directory " + deploymentCertificatesDirectoryPath, e);
                        }
                    }
                }

                APIDTO apiDtoToImport = getImportAPIDto(apiDirectoryPath, null,
                        isDefaultProviderAllowed, currentUser);
                ImportedAPIDTO importedApi = null;
                String apiName = apiDtoToImport.getName();
                String apiVersion = apiDtoToImport.getVersion();

                if (isDefaultProviderAllowed) {
                    APIIdentifier apiIdentifier = new APIIdentifier(
                            APIUtil.replaceEmailDomain(apiDtoToImport.getProvider()), apiName, apiVersion);

                    // Checking whether the API exists
                    if (apiProvider.isAPIAvailable(apiIdentifier, organization)) {
                        // If the API is already imported, update it if the overWriteAPIs flag is specified,
                        // otherwise do not update the API. (Just skip it)
                        if (Boolean.TRUE.equals(overwriteAPIs)) {
                            importedApi = importApi(apiDirectoryPath, apiDtoToImport, isDefaultProviderAllowed,
                                    rotateRevision, Boolean.TRUE, Boolean.FALSE, Boolean.TRUE, tokenScopes,
                                    dependentAPIParamsConfigObject, organization);
                        }
                    } else {
                        // If the API is not already imported, import it
                        importedApi = importApi(apiDirectoryPath, apiDtoToImport, isDefaultProviderAllowed,
                                rotateRevision, Boolean.FALSE, Boolean.FALSE, Boolean.TRUE, tokenScopes,
                                dependentAPIParamsConfigObject, organization);
                    }
                } else {
                    // Retrieve the current tenant domain of the logged in user
                    String currentTenantDomain = MultitenantUtils
                            .getTenantDomain(APIUtil.replaceEmailDomainBack(currentUser));

                    // Get the provider of the API if the API is in current user's tenant domain.
                    String apiProviderInCurrentTenantDomain = APIUtil
                            .getAPIProviderFromAPINameVersionTenant(apiName, apiVersion, currentTenantDomain);

                    if (StringUtils.isBlank(apiProviderInCurrentTenantDomain)) {
                        // If there is no API in the current tenant domain (which means the provider name is blank)
                        // then the API should be imported freshly
                        importedApi = importApi(apiDirectoryPath, apiDtoToImport, isDefaultProviderAllowed,
                                rotateRevision, Boolean.FALSE, Boolean.FALSE, Boolean.TRUE, tokenScopes,
                                dependentAPIParamsConfigObject, organization);
                    } else {
                        // If there is an API already in the current tenant domain, update it if the overWriteAPIs
                        // flag is specified,
                        // otherwise do not import/update the API. (Just skip it)
                        if (Boolean.TRUE.equals(overwriteAPIs)) {
                            importedApi = importApi(apiDirectoryPath, apiDtoToImport, isDefaultProviderAllowed,
                                    rotateRevision, Boolean.TRUE, Boolean.FALSE, Boolean.TRUE, tokenScopes,
                                    dependentAPIParamsConfigObject, organization);
                        }
                    }
                }
                if (importedApi == null) {
                    // Retrieve the API from the environment (This happens when you have not specified
                    // the overwrite flag, so that we should retrieve the API from inside)
                    importedApi = new ImportedAPIDTO(retrieveApiToOverwrite(apiDtoToImport.getName(),
                            apiDtoToImport.getVersion(),
                            MultitenantUtils.getTenantDomain(APIUtil.replaceEmailDomainBack(currentUser)), apiProvider,
                            Boolean.FALSE, organization), null);
                }
                updateApiUuidInApiProduct(apiProductDto, importedApi.getApi());
            }
        } else {
            String msg = "No dependent APIs supplied. Continuing ...";
            log.info(msg);
        }
        return apiProductDto;
    }

    /**
     * This method updates the UUID of the dependent API in an API Product.
     *
     * @param apiProductDto API Product DTO
     * @param importedApi   Imported API
     */
    private static APIProductDTO updateApiUuidInApiProduct(APIProductDTO apiProductDto, API importedApi) {

        APIIdentifier importedApiIdentifier = importedApi.getId();
        List<ProductAPIDTO> apis = apiProductDto.getApis();
        for (ProductAPIDTO api : apis) {
            if (StringUtils.equals(api.getName(), importedApiIdentifier.getName()) && StringUtils
                    .equals(api.getVersion(), importedApiIdentifier.getVersion())) {
                api.setApiId(importedApi.getUuid());
                break;
            }
        }
        return apiProductDto;
    }

    /**
     * This method updates the UUIDs of dependent APIs, when the dependent APIs are already inside APIM.
     *
     * @param importedApiProductDtO API Product DTO
     * @param apiProvider           API Provider
     * @param currentTenantDomain   Current tenant domain
     * @param organization          organization
     * @throws APIManagementException If failed failed when checking the existence of an API
     */
    private static APIProductDTO updateDependentApiUuids(APIProductDTO importedApiProductDtO, APIProvider apiProvider,
                                                         String currentTenantDomain, String organization)
            throws APIManagementException {

        List<ProductAPIDTO> apis = importedApiProductDtO.getApis();
        for (ProductAPIDTO api : apis) {
            API targetApi = retrieveApiToOverwrite(api.getName(), api.getVersion(), currentTenantDomain, apiProvider,
                    Boolean.FALSE, organization);
            if (targetApi != null) {
                api.setApiId(targetApi.getUuid());
            }
        }
        return importedApiProductDtO;
    }

    /**
     * This method retrieves an API Product to overwrite in the current tenant domain.
     *
     * @param apiProductName      API Product Name
     * @param apiProductVersion   API Product Version
     * @param currentTenantDomain Current tenant domain
     * @param apiProvider         API Provider
     * @param ignoreAndImport     This should be true if the exception should be ignored
     * @param organization        Identifier of the organization
     * @throws APIManagementException If an error occurs when retrieving the API to overwrite
     */
    private static APIProduct retrieveApiProductToOverwrite(String apiProductName, String apiProductVersion,
                                                            String currentTenantDomain, APIProvider apiProvider,
        Boolean ignoreAndImport, String organization)
            throws APIManagementException {

        String version = StringUtils.isNotEmpty(apiProductVersion) ? apiProductVersion
                : ImportExportConstants.DEFAULT_API_PRODUCT_VERSION;
        String provider = APIUtil.getAPIProviderFromAPINameVersionTenant(apiProductName, version, currentTenantDomain);
        APIProductIdentifier apiProductIdentifier = new APIProductIdentifier(APIUtil.replaceEmailDomain(provider),
                apiProductName, version);

        // Checking whether the API exists
        if (!apiProvider.isAPIProductAvailable(apiProductIdentifier, organization)) {
            if (ignoreAndImport) {
                return null;
            }
            throw new APIMgtResourceNotFoundException(
                    "Error occurred while retrieving the API Product. API Product: " + apiProductName
                            + StringUtils.SPACE + APIConstants.API_DATA_VERSION + ": "
                            + version + " not found");
        }
        return apiProvider.getAPIProduct(apiProductIdentifier);
    }

    /**
     * This method updates the API Product and the swagger with the correct scopes.
     *
     * @param pathToArchive      Path to the extracted folder
     * @param importedApiProduct Imported API Product
     * @param apiProvider        API Provider
     * @throws APIManagementException If an error occurs when retrieving the parser and updating the API Product
     * @throws FaultGatewaysException If an error occurs when updating the API to overwrite
     * @throws IOException            If an error occurs when loading the swagger file
     */
    private static APIProduct updateApiProductSwagger(String pathToArchive, String apiProductId, APIProduct
            importedApiProduct, APIProvider apiProvider, String orgId)
            throws APIManagementException, FaultGatewaysException, IOException {

        String swaggerContent = loadSwaggerFile(pathToArchive);

        // Load required properties from swagger to the API Product
        APIDefinition apiDefinition = OASParserUtil.getOASParser(swaggerContent);
        Set<Scope> scopes = apiDefinition.getScopes(swaggerContent);
        importedApiProduct.setScopes(scopes);
        importedApiProduct.setOrganization(orgId);

        // This is required to make scopes get effected
        Map<API, List<APIProductResource>> apiToProductResourceMapping = apiProvider
                .updateAPIProduct(importedApiProduct);
        apiProvider.updateAPIProductSwagger(apiProductId, apiToProductResourceMapping, importedApiProduct, orgId);
        return importedApiProduct;
    }
}
