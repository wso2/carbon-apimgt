/*
 * Copyright (c) 2019 WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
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

package org.wso2.carbon.apimgt.rest.api.store.v1.impl;

import org.apache.commons.io.FileUtils;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.cxf.jaxrs.ext.MessageContext;
import org.apache.cxf.phase.PhaseInterceptorChain;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.wso2.carbon.apimgt.api.APIConstants.UnifiedSearchConstants;
import org.wso2.carbon.apimgt.api.APIConsumer;
import org.wso2.carbon.apimgt.api.APIManagementException;
import org.wso2.carbon.apimgt.api.ExceptionCodes;
import org.wso2.carbon.apimgt.api.model.API;
import org.wso2.carbon.apimgt.api.model.APIChatAPISpec;
import org.wso2.carbon.apimgt.api.model.APIChatExecutionResponse;
import org.wso2.carbon.apimgt.api.model.APIChatTestExecutionInfo;
import org.wso2.carbon.apimgt.api.model.APIChatTestInitializerInfo;
import org.wso2.carbon.apimgt.api.model.APIIdentifier;
import org.wso2.carbon.apimgt.api.model.APIKeyInfo;
import org.wso2.carbon.apimgt.api.model.APIRating;
import org.wso2.carbon.apimgt.api.model.ApiTypeWrapper;
import org.wso2.carbon.apimgt.api.model.Application;
import org.wso2.carbon.apimgt.api.model.Comment;
import org.wso2.carbon.apimgt.api.model.CommentList;
import org.wso2.carbon.apimgt.api.model.Documentation;
import org.wso2.carbon.apimgt.api.model.DocumentationContent;
import org.wso2.carbon.apimgt.api.model.Environment;
import org.wso2.carbon.apimgt.api.model.OrganizationInfo;
import org.wso2.carbon.apimgt.api.model.ResourceFile;
import org.wso2.carbon.apimgt.api.model.Tier;
import org.wso2.carbon.apimgt.api.model.graphql.queryanalysis.GraphqlComplexityInfo;
import org.wso2.carbon.apimgt.api.model.graphql.queryanalysis.GraphqlSchemaType;
import org.wso2.carbon.apimgt.api.model.webhooks.Topic;
import org.wso2.carbon.apimgt.impl.APIClientGenerationException;
import org.wso2.carbon.apimgt.impl.APIClientGenerationManager;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.APIManagerFactory;
import org.wso2.carbon.apimgt.impl.dto.ai.ApiChatConfigurationDTO;
import org.wso2.carbon.apimgt.impl.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.impl.utils.APIUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiCommonUtil;
import org.wso2.carbon.apimgt.rest.api.store.v1.ApisApiService;
import org.wso2.carbon.apimgt.rest.api.store.v1.models.AllowedResourceType;
import org.wso2.carbon.apimgt.rest.api.store.v1.mappings.ApplicationKeyMappingUtil;
import org.wso2.carbon.apimgt.spec.parser.definitions.GraphQLSchemaDefinition;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import java.util.Arrays;
import java.util.stream.Collectors;

import org.wso2.carbon.apimgt.rest.api.store.v1.dto.*;
import org.wso2.carbon.apimgt.rest.api.store.v1.mappings.APIMappingUtil;
import org.wso2.carbon.apimgt.rest.api.store.v1.mappings.CommentMappingUtil;
import org.wso2.carbon.apimgt.rest.api.store.v1.mappings.DocumentationMappingUtil;
import org.wso2.carbon.apimgt.rest.api.store.v1.mappings.GraphqlQueryAnalysisMappingUtil;
import org.wso2.carbon.apimgt.rest.api.common.RestApiConstants;
import org.wso2.carbon.apimgt.rest.api.store.v1.mappings.AsyncAPIMappingUtil;
import org.wso2.carbon.apimgt.rest.api.util.utils.RestAPIStoreUtils;
import org.wso2.carbon.apimgt.rest.api.util.utils.RestApiUtil;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.StreamingOutput;

public class ApisApiServiceImpl implements ApisApiService {

    private static final Log log = LogFactory.getLog(ApisApiServiceImpl.class);

    @Override
    public Response apisGet(Integer limit, Integer offset, String xWSO2Tenant, String query, String ifNoneMatch,
            MessageContext messageContext) {
        limit = limit != null ? limit : RestApiConstants.PAGINATION_LIMIT_DEFAULT;
        offset = offset != null ? offset : RestApiConstants.PAGINATION_OFFSET_DEFAULT;
        if (query == null || query.isEmpty()) {
            query = UnifiedSearchConstants.QUERY_API_TYPE_APIS_DEVPORTAL;
        } else if (!query.contains(APIConstants.TYPE)) {
            query = query + " " + UnifiedSearchConstants.QUERY_API_TYPE_APIS_DEVPORTAL;
        }
        APIListDTO apiListDTO = new APIListDTO();
        try {
            String superOrganization = RestApiUtil.getValidatedOrganization(messageContext);
            OrganizationInfo orgInfo = RestApiUtil.getOrganizationInfo(messageContext);
            orgInfo.setSuperOrganization(superOrganization);
            
            String username = RestApiCommonUtil.getLoggedInUsername();
            APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username);

            //revert content search back to normal search by name to avoid doc result complexity and to comply with REST api practices
            if (query.startsWith(APIConstants.CONTENT_SEARCH_TYPE_PREFIX + ":")) {
                query = query
                        .replace(APIConstants.CONTENT_SEARCH_TYPE_PREFIX + ":", APIConstants.NAME_TYPE_PREFIX + ":");
            }

            Map allMatchedApisMap;
            if (APIUtil.isOrganizationAccessControlEnabled()) {
                allMatchedApisMap = apiConsumer.searchPaginatedAPIs(query, orgInfo, offset,
                        limit, null, null);
            } else {
                allMatchedApisMap = apiConsumer.searchPaginatedAPIs(query, superOrganization, offset,
                        limit);
            }

            Set<Object> sortedSet = (Set<Object>) allMatchedApisMap.get("apis"); // This is a SortedSet
            ArrayList<Object> allMatchedApis = new ArrayList<>(sortedSet);

            apiListDTO = APIMappingUtil.fromAPIListToDTO(allMatchedApis, superOrganization);
            //Add pagination section in the response
            Object totalLength = allMatchedApisMap.get("length");
            Integer totalAvailableAPis = 0;
            if (totalLength != null) {
                totalAvailableAPis = (Integer) totalLength;
            }

            APIMappingUtil
                    .setPaginationParams(apiListDTO, query, offset, limit, totalAvailableAPis);

            return Response.ok().entity(apiListDTO).build();
        } catch (APIManagementException e) {
            if (RestApiUtil.rootCauseMessageMatches(e, "start index seems to be greater than the limit count")) {
                //this is not an error of the user as he does not know the total number of apis available. Thus sends
                //  an empty response
                apiListDTO.setCount(0);
                apiListDTO.setPagination(new PaginationDTO());
                return Response.ok().entity(apiListDTO).build();
            } else {
                String errorMessage = "Error while retrieving APIs";
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        } 
        return null;
    }

    @Override
    public Response apisApiIdGet(String apiId, String xWSO2Tenant, String ifNoneMatch, MessageContext messageContext)
            throws APIManagementException {
        String superOrganization = RestApiUtil.getValidatedOrganization(messageContext);
        OrganizationInfo userOrgInfo = RestApiUtil.getOrganizationInfo(messageContext);
        userOrgInfo.setSuperOrganization(superOrganization);
        return Response.ok().entity(getAPIByAPIId(apiId, superOrganization, userOrgInfo)).build();
    }


    /**
     * Get complexity details of a given API
     *
     * @param apiId          apiId
     * @param messageContext message context
     * @return Response with complexity details of the GraphQL API
     */
    @Override
    public Response apisApiIdGraphqlPoliciesComplexityGet(String apiId, MessageContext messageContext) {
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            API api = apiConsumer.getLightweightAPIByUUID(apiId, organization);
            if (APIConstants.GRAPHQL_API.equals(api.getType())) {
                GraphqlComplexityInfo graphqlComplexityInfo = apiConsumer.getComplexityDetails(apiId);
                GraphQLQueryComplexityInfoDTO graphQLQueryComplexityInfoDTO =
                        GraphqlQueryAnalysisMappingUtil.fromGraphqlComplexityInfotoDTO(graphqlComplexityInfo);
                return Response.ok().entity(graphQLQueryComplexityInfoDTO).build();
            } else {
                throw new APIManagementException(ExceptionCodes.API_NOT_GRAPHQL);
            }
        } catch (APIManagementException e) {
            //Auth failure occurs when cross tenant accessing APIs. Sends 404, since we don't need
            // to expose the existence of the resource
            if (RestApiUtil.isDueToResourceNotFound(e) || RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (isAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(
                        "Authorization failure while retrieving complexity details of API : " + apiId, e, log);
            } else {
                String msg = "Error while retrieving complexity details of API " + apiId;
                RestApiUtil.handleInternalServerError(msg, e, log);
            }
        }
        return null;
    }

    @Override
    public Response apisApiIdGraphqlPoliciesComplexityTypesGet(String apiId, MessageContext messageContext) throws APIManagementException {
        GraphQLSchemaDefinition graphql = new GraphQLSchemaDefinition();
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            API api = apiConsumer.getLightweightAPIByUUID(apiId, organization);
            if (APIConstants.GRAPHQL_API.equals(api.getType())) {
                String schemaContent = apiConsumer.getGraphqlSchemaDefinition(apiId,organization);
                List<GraphqlSchemaType> typeList = graphql.extractGraphQLTypeList(schemaContent);
                GraphQLSchemaTypeListDTO graphQLSchemaTypeListDTO =
                        GraphqlQueryAnalysisMappingUtil.fromGraphqlSchemaTypeListtoDTO(typeList);
                return Response.ok().entity(graphQLSchemaTypeListDTO).build();
            } else {
                throw new APIManagementException(ExceptionCodes.API_NOT_GRAPHQL);
            }
        } catch (APIManagementException e) {
            //Auth failure occurs when cross tenant accessing APIs. Sends 404, since we don't need
            // to expose the existence of the resource
            if (RestApiUtil.isDueToResourceNotFound(e) || RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (isAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(
                        "Authorization failure while retrieving types and fields of API : " + apiId, e, log);
            } else {
                String msg = "Error while retrieving types and fields of the schema of API " + apiId;
                RestApiUtil.handleInternalServerError(msg, e, log);
            }
        }
        return null;
    }


    @Override
    public Response apisApiIdGraphqlSchemaGet(String apiId, String ifNoneMatch, String xWSO2Tenant, MessageContext messageContext) {
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            // keep this line to check the existence of the api
            apiConsumer.getLightweightAPIByUUID(apiId, organization);
            String graphQLSchema = apiConsumer.getGraphqlSchemaDefinition(apiId, organization);
            return Response.ok().entity(graphQLSchema).build();
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                String errorMessage = "Error while retrieving API : " + apiId;
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        }
        return null;
    }

    @Override
    public Response addCommentToAPI(String apiId, PostRequestBodyDTO postRequestBodyDTO, String replyTo,
                                    MessageContext messageContext) throws APIManagementException {
        String username = RestApiCommonUtil.getLoggedInUsername();
        String organization = RestApiUtil.getValidatedOrganization(messageContext);
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            ApiTypeWrapper apiTypeWrapper = apiConsumer.getAPIorAPIProductByUUID(apiId, organization,
                    APIConstants.API_IDENTIFIER_TYPE);
            Comment comment = new Comment();
            comment.setText(postRequestBodyDTO.getContent());
            comment.setCategory(postRequestBodyDTO.getCategory());
            comment.setParentCommentID(replyTo);
            comment.setEntryPoint("DEVPORTAL");
            comment.setUser(username);
            comment.setApiId(apiId);
            String createdCommentId = apiConsumer.addComment(apiId, comment, username);
            Comment createdComment = apiConsumer.getComment(apiTypeWrapper, createdCommentId, 0, 0);
            CommentDTO commentDTO = CommentMappingUtil.fromCommentToDTO(createdComment);

            String uriString = RestApiConstants.RESOURCE_PATH_APIS + "/" + apiId +
                    RestApiConstants.RESOURCE_PATH_COMMENTS + "/" + createdCommentId;
            URI uri = new URI(uriString);
            return Response.created(uri).entity(commentDTO).build();
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToResourceNotFound(e) || RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                RestApiUtil.handleInternalServerError("Failed to add comment to the API " + apiId, e, log);
            }
        } catch (URISyntaxException e) {
            throw new APIManagementException("Error while retrieving comment content location for API " + apiId);
        }
        return null;
    }

    @Override
    public Response apiChatPost(String apiId, String apiChatAction, ApiChatRequestDTO apiChatRequestDTO,
            MessageContext messageContext) throws APIManagementException {
        ApiChatConfigurationDTO configDto = ServiceReferenceHolder.getInstance().
                getAPIManagerConfigurationService().getAPIManagerConfiguration().getApiChatConfigurationDto();
        if (configDto.isAuthTokenProvided() || configDto.isKeyProvided()) {
            // Check the action
            if (apiChatAction.equals(APIConstants.AI.API_CHAT_ACTION_PREPARE)) {
                // Determine whether the request body is valid. Request body should have a request UUID.
                if (StringUtils.isEmpty(apiId) || StringUtils.isEmpty(apiChatRequestDTO.getApiChatRequestId())) {
                    String errorMessage = "Error while executing the prepare statement as request is badly formatted";
                    RestApiUtil.handleBadRequest(errorMessage, log);
                    return null;
                }

                try {
                    String organization = RestApiUtil.getValidatedOrganization(messageContext);
                    APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
                    String prepareResponse = apiConsumer.invokeApiChatPrepare(apiId,
                            apiChatRequestDTO.getApiChatRequestId(), organization);
                    ObjectMapper objectMapper = new ObjectMapper();
                    ApiChatResponseDTO preparationResponseDTO = objectMapper.readValue(prepareResponse,
                            ApiChatResponseDTO.class);
                    return Response.status(Response.Status.CREATED).entity(preparationResponseDTO).build();
                } catch (APIManagementException e) {
                    if (RestApiUtil.isDueToAIServiceNotAccessible(e)) {
                        return Response.status(Response.Status.UNAUTHORIZED).entity(e.getMessage()).build();
                    } else if (RestApiUtil.isDueToAIServiceThrottled(e)) {
                        return Response.status(Response.Status.TOO_MANY_REQUESTS).entity(e.getMessage()).build();
                    } else {
                        String errorMessage = "Error encountered while executing the prepare statement of API Chat.";
                        RestApiUtil.handleInternalServerError(errorMessage, e, log);
                    }
                } catch (IOException e) {
                    String errorMessage = "Error encountered while executing the prepare statement of API Chat.";
                    RestApiUtil.handleInternalServerError(errorMessage, e, log);
                }

            } else if (apiChatAction.equals(APIConstants.AI.API_CHAT_ACTION_EXECUTE)) {
                // Determine whether the request body is valid.

                // Request body should have a request UUID
                if (StringUtils.isEmpty(apiChatRequestDTO.getApiChatRequestId())) {
                    String errorMessage = "Error executing the API Chat service. Payload is missing apiChatRequestId " +
                            "value";
                    RestApiUtil.handleBadRequest(errorMessage, log);
                    return null;
                }

                try {
                    APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
                    String apiChatRequestId = apiChatRequestDTO.getApiChatRequestId();
                    boolean isTestInitializationRequest = !StringUtils.isEmpty(
                            apiChatRequestDTO.getCommand()) && apiChatRequestDTO.getApiSpec() != null;
                    boolean isTestExecutionRequest = apiChatRequestDTO.getResponse() != null;
                    String requestPayload; // Request payload for Choreo deployed API Chat Agent

                    if (isTestInitializationRequest) {
                        ApiChatRequestApiSpecDTO specDTO = apiChatRequestDTO.getApiSpec();
                        APIChatAPISpec apiSpec = new APIChatAPISpec();
                        apiSpec.setServiceUrl(specDTO.getServiceUrl());
                        apiSpec.setTools(specDTO.getTools());

                        APIChatTestInitializerInfo initializerInfo = new APIChatTestInitializerInfo();
                        initializerInfo.setCommand(apiChatRequestDTO.getCommand());
                        initializerInfo.setApiSpec(apiSpec);

                        // Generate the payload for Choreo deployed API Chat Agent
                        ObjectMapper payloadMapper = new ObjectMapper();
                        requestPayload = payloadMapper.writeValueAsString(initializerInfo);
                    } else if (isTestExecutionRequest) {
                        ApiChatRequestResponseDTO responseDTO = apiChatRequestDTO.getResponse();
                        APIChatExecutionResponse responseInfo = new APIChatExecutionResponse();
                        APIChatTestExecutionInfo executionInfo = new APIChatTestExecutionInfo();

                        responseInfo.setCode(responseDTO.getCode());
                        responseInfo.setPath(responseDTO.getPath());
                        responseInfo.setHeaders(responseDTO.getHeaders());
                        responseInfo.setBody(responseDTO.getBody());
                        executionInfo.setResponse(responseInfo);

                        // Generate the payload for Choreo deployed API Chat Agent
                        ObjectMapper payloadMapper = new ObjectMapper();
                        requestPayload = payloadMapper.writeValueAsString(executionInfo);
                    } else {
                        // Request should either initialize test or provide test execution progress
                        String errorMessage = "Payload is badly formatted. Expected to have either 'command' and " +
                                "'apiSpec' or 'response'";
                        RestApiUtil.handleBadRequest(errorMessage, log);
                        return null;
                    }

                    String executionResponse = apiConsumer.invokeApiChatExecute(apiChatRequestId, requestPayload);
                    ObjectMapper responseMapper = new ObjectMapper();
                    ApiChatResponseDTO responseDTO = responseMapper.readValue(executionResponse,
                            ApiChatResponseDTO.class);
                    return Response.status(Response.Status.CREATED).entity(responseDTO).build();
                } catch (APIManagementException e) {
                    if (RestApiUtil.isDueToAIServiceNotAccessible(e)) {
                        return Response.status(Response.Status.UNAUTHORIZED).entity(e.getMessage()).build();
                    } else if (RestApiUtil.isDueToAIServiceThrottled(e)) {
                        return Response.status(Response.Status.TOO_MANY_REQUESTS).entity(e.getMessage()).build();
                    } else {
                        String errorMessage = "Error encountered while executing the API Chat service to " +
                                "accommodate the specified testing requirement.";
                        RestApiUtil.handleInternalServerError(errorMessage, e, log);
                    }
                } catch (IOException e) {
                    String errorMessage = "Error encountered while executing the API Chat service to accommodate the " +
                            "specified testing requirement.";
                    RestApiUtil.handleInternalServerError(errorMessage, e, log);
                }
            } else {
                String errorMessage = "Invalid action detected. Action is expected to be either 'PREPARE' or 'EXECUTE'";
                RestApiUtil.handleBadRequest(errorMessage, log);
            }
        }
        return null;
    }

    @Override
    public Response generateApiBoundApiKey(String apiId, APIAPIKeyGenerateRequestDTO body,
                                                 String ifMatch, MessageContext messageContext) throws APIManagementException {
        String userName = RestApiCommonUtil.getLoggedInUsername();
        API api;
        long validityPeriod;
        String keyName = null;
        try {
            // Determine whether the request body is valid. Request body should have a request UUID.
            if (StringUtils.isEmpty(apiId) || body == null || StringUtils.isEmpty(body.getKeyName())) {
                String errorMessage = "Error while executing the prepare statement as request is badly formatted";
                RestApiUtil.handleBadRequest(errorMessage, log);
                return null;
            }
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            if ((api = apiConsumer.getLightweightAPIByUUID(apiId, organization)) == null) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, log);
            } else {
                if (!RestAPIStoreUtils.isUserAccessAllowedForAPIByUUID(apiId, organization)) {
                    RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, log);
                } else {
                    boolean isValidKeyType = APIConstants.API_KEY_TYPE_PRODUCTION.equalsIgnoreCase(String.valueOf(body.getKeyType()))
                            || APIConstants.API_KEY_TYPE_SANDBOX.equalsIgnoreCase(String.valueOf(body.getKeyType()));
                    if (!isValidKeyType) {
                        RestApiUtil.handleBadRequest("Invalid keyType. KeyType should be either PRODUCTION or SANDBOX", log);
                    }
                    if (body.getValidityPeriod() != null && body.getValidityPeriod() > 0) {
                        validityPeriod = body.getValidityPeriod();
                    } else {
                        validityPeriod = -1;
                    }
                    keyName = body.getKeyName();
                    String restrictedIP = null;
                    String restrictedReferer = null;

                    if (body.getAdditionalProperties() != null) {
                        Map additionalProperties = (HashMap) body.getAdditionalProperties();
                        if (additionalProperties.get(APIConstants.JwtTokenConstants.PERMITTED_IP) != null) {
                            restrictedIP = (String) additionalProperties.get(APIConstants.JwtTokenConstants.PERMITTED_IP);
                        }
                        if (additionalProperties.get(APIConstants.JwtTokenConstants.PERMITTED_REFERER) != null) {
                            restrictedReferer = (String) additionalProperties.get(APIConstants.JwtTokenConstants.PERMITTED_REFERER);
                        }
                    }
                    String apiKey = apiConsumer.generateApiApiKey(api, userName, validityPeriod,
                            restrictedIP, restrictedReferer, keyName, String.valueOf(body.getKeyType()));
                    APIKeyDTO apiKeyDto = ApplicationKeyMappingUtil.formApiKeyToDTO(apiKey, validityPeriod, keyName);
                    return Response.ok().entity(apiKeyDto).build();
                }
            }
        } catch (APIManagementException e) {
            RestApiUtil.handleInternalServerError("Error while generating API Keys for API " + apiId, e, log);
        }
        return null;
    }

    @Override
    public Response getAPIBoundAPIKeys(String apiId, String ifNoneMatch, MessageContext messageContext)
            throws APIManagementException {
        APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            if (apiConsumer.getLightweightAPIByUUID(apiId, organization) == null) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, log);
            } else {
                if (!RestAPIStoreUtils.isUserAccessAllowedForAPIByUUID(apiId, organization)) {
                    RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, log);
                } else {
                    List<APIKeyInfo> apiKeyList = apiConsumer.getApiApiKeys(apiId, RestApiCommonUtil.getLoggedInUsername());
                    List<APIAPIKeyInfoDTO> apiKeyInfoDTOList = ApplicationKeyMappingUtil.formApiApiKeyListToDTOList(apiKeyList);
                    return Response.ok().entity(apiKeyInfoDTOList).build();
                }
            }
        } catch (APIManagementException e) {
            RestApiUtil.handleInternalServerError("Error while retrieving API Keys for API " + apiId, e, log);
        }
        return null;
    }

    @Override
    public Response associateAPIKey(String apiUUId, APIAPIKeyAssociateRequestDTO body,
                                                                String ifMatch, MessageContext messageContext)
            throws APIManagementException {
        String username = RestApiCommonUtil.getLoggedInUsername();
        if (body == null || StringUtils.isEmpty(body.getKeyUUID())|| StringUtils.isEmpty(body.getApplicationUUID())) {
            String errorMessage =
                    " Error while associating API Key to the application. Required properties are missing in the " +
                            "request body.";
            RestApiUtil.handleBadRequest(errorMessage, log);
            return null;
        }
        String keyUUID = body.getKeyUUID();
        if (!StringUtils.isEmpty(keyUUID) && StringUtils.isNotEmpty(body.getApplicationUUID())) {
            try {
                APIConsumer apiConsumer = APIManagerFactory.getInstance().getAPIConsumer(username);
                String organization = RestApiUtil.getValidatedOrganization(messageContext);
                API api = apiConsumer.getLightweightAPIByUUID(apiUUId, organization);
                if (api == null) {
                    RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiUUId, log);
                    return null;
                }
                if (!RestAPIStoreUtils.isUserAccessAllowedForAPIByUUID(apiUUId, organization)) {
                    RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiUUId, log);
                    return null;
                }
                Application application =
                        apiConsumer.getLightweightApplicationByUUID(body.getApplicationUUID());
                if (application == null) {
                    RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_APPLICATION,
                            body.getApplicationUUID(), log);
                    return null;
                }
                if (!RestAPIStoreUtils.isUserAccessAllowedForApplication(application)) {
                    RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_APPLICATION,
                            body.getApplicationUUID(), log);
                    return null;
                }
                APIKeyInfo apiKeyInfo = apiConsumer.createAssociationToApp(api, keyUUID,
                        application, RestApiCommonUtil.getLoggedInUserTenantDomain(), username);
                APIKeyAssociationDTO apiKeyAssociationDTO =
                        ApplicationKeyMappingUtil.formApiAssociationToDTO(api.getDisplayName(),
                                apiKeyInfo.getApplicationName(), apiKeyInfo.getKeyName());
                return Response.ok().entity(apiKeyAssociationDTO).build();

            } catch (APIManagementException e) {
                String msg = "Error while creating an association to the API Key " + keyUUID;
                if(log.isDebugEnabled()) {
                    log.debug("Error while creating an association to the API " + apiUUId + " and API key " + keyUUID);
                }
                RestApiUtil.handleInternalServerError(msg, e, log);
            }
        } else {
            if (log.isDebugEnabled()) {
                log.debug("Provided API Key UUID " + keyUUID + " is not valid");
            }
            RestApiUtil.handleBadRequest("Application name, and key name are required", log);
        }
        return null;
    }

    @Override
    public Response revokeAPIBoundAPIKey(String apiId, APIAPIKeyRevokeRequestDTO body, String ifMatch,
                                               MessageContext messageContext) throws APIManagementException {
        String keyUUID = body.getKeyUUID();
        if (!StringUtils.isEmpty(keyUUID)) {
            try {
                String organization = RestApiUtil.getValidatedOrganization(messageContext);
                String username = RestApiCommonUtil.getLoggedInUsername();
                APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username, organization);
                if (apiConsumer.getLightweightAPIByUUID(apiId, organization) == null) {
                    RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, log);
                } else {
                    if (!RestAPIStoreUtils.isUserAccessAllowedForAPIByUUID(apiId, organization)) {
                        RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, log);
                    } else {
                        String tenantDomain = RestApiCommonUtil.getLoggedInUserTenantDomain();
                        apiConsumer.revokeApiKey(keyUUID, tenantDomain, username);
                        return Response.ok().build();
                    }
                }
            } catch (APIManagementException e) {
                String msg = "Error while revoking API Key of API " + apiId;
                if(log.isDebugEnabled()) {
                    log.debug("Error while revoking API Key of API " + apiId + " and api key UUID " + keyUUID);
                }
                RestApiUtil.handleInternalServerError(msg, e, log);
            }
        } else {
            if (log.isDebugEnabled()) {
                log.debug("Provided API Key UUID " + keyUUID + " is not valid");
            }
            RestApiUtil.handleBadRequest("Provided API Key isn't valid ", log);
        }
        return null;
    }

    @Override
    public Response dissociateAPIKey(String apiUUId, APIKeyDissociateRequestDTO body, String ifMatch,
                                                            MessageContext messageContext) throws APIManagementException {
        APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
        String keyUUID = body.getKeyUUID();
        if (!StringUtils.isEmpty(keyUUID)) {
            try {
                String organization = RestApiUtil.getValidatedOrganization(messageContext);
                if (apiConsumer.getLightweightAPIByUUID(apiUUId, organization) == null) {
                    RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiUUId, log);
                } else {
                    if (!RestAPIStoreUtils.isUserAccessAllowedForAPIByUUID(apiUUId, organization)) {
                        RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiUUId, log);
                    } else {
                        apiConsumer.removeApiKeyAssociation(apiUUId, keyUUID, RestApiCommonUtil.getLoggedInUserTenantDomain(),
                                RestApiCommonUtil.getLoggedInUsername());
                        return Response.ok().build();
                    }
                }
            } catch (APIManagementException e) {
                String msg = "Error while removing API Key association of API " + apiUUId;
                if(log.isDebugEnabled()) {
                    log.debug("Error while removing association of API " + apiUUId + " and api key " + keyUUID);
                }
                RestApiUtil.handleInternalServerError(msg, e, log);
            }
        } else {
            if (log.isDebugEnabled()) {
                log.debug("Provided API Key name " + keyUUID + " is not valid");
            }
            RestApiUtil.handleBadRequest("Provided API Key isn't valid ", log);
        }
        return null;
    }

    @Override
    public Response regenerateAPIBoundAPIKey(String apiId, APIKeyRenewRequestDTO body, String ifMatch,
                                             MessageContext messageContext) throws APIManagementException {
        String username = RestApiCommonUtil.getLoggedInUsername();
        String keyUUID = body.getKeyUUID();
        if (!StringUtils.isEmpty(keyUUID)) {
            try {
                String organization = RestApiUtil.getValidatedOrganization(messageContext);
                APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username, organization);
                API api = apiConsumer.getLightweightAPIByUUID(apiId, organization);
                if (api != null) {
                    if (!RestAPIStoreUtils.isUserAccessAllowedForAPIByUUID(apiId, organization)) {
                        RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, log);
                        return null;
                    }
                    String tenantDomain = RestApiCommonUtil.getLoggedInUserTenantDomain();
                    APIKeyInfo apiKeyInfo = apiConsumer.regenerateApiApiKey(api, keyUUID, tenantDomain,
                            organization, username);
                    APIKeyDTO apiKeyDto = ApplicationKeyMappingUtil.formApiKeyToDTO(apiKeyInfo.getApiKey(),
                            apiKeyInfo.getValidityPeriod(), apiKeyInfo.getKeyName());
                    return Response.ok().entity(apiKeyDto).build();

                } else {
                    if (log.isDebugEnabled()) {
                        log.debug("API with given id " + apiId + " doesn't exist ");
                    }
                    RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, log);
                }
            } catch (APIManagementException e) {
                String msg = "Error while regenerating API Key of API " + apiId;
                if (log.isDebugEnabled()) {
                    log.debug("Error while regenerating API Key of API " + apiId + " and API Key " + keyUUID);
                }
                RestApiUtil.handleInternalServerError(msg, e, log);
            }
        } else {
            if (log.isDebugEnabled()) {
                log.debug("Provided API Key name " + keyUUID + " is not valid");
            }
            RestApiUtil.handleBadRequest("Provided API Key isn't valid ", log);
        }
        return null;
    }

    /**
     * Retrieves the async api specification document of an API
     *
     * @param apiId           API identifier
     * @param environmentName Name of the gateway environment
     * @param ifNoneMatch     If-None-Match header value
     * @param xWSO2Tenant     Requested tenant domain for cross tenant invocations
     * @param messageContext  CXF message context
     * @return                Async API Specification document of the API for the given cluster or gateway environment
     */
    @Override
    public Response apisApiIdAsyncApiSpecificationGet(String apiId, String environmentName, String ifNoneMatch,
                                                      String xWSO2Tenant, MessageContext messageContext)
            throws APIManagementException {
            try {
                String organization = RestApiUtil.getValidatedOrganization(messageContext);
                APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
                String asyncApiSpecification = apiConsumer.getAsyncAPIDefinition(apiId, organization);

                return Response.ok().entity(asyncApiSpecification).header("Content-Disposition",
                        "attachment; filename=\"" + "async_api.json" + "\"" ).build();

            } catch (APIManagementException e) {
                if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                    RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, e, log);
                } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                    RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
                } else {
                    String errorMessage = "Error while retrieving Async API Specification of API : " + apiId;
                    RestApiUtil.handleInternalServerError(errorMessage, e, log);
                }
            }
            return null;
    }

    @Override
    public Response getAllCommentsOfAPI(String apiId, String xWSO2Tenant, Integer limit, Integer offset,
                                        Boolean includeCommenterInfo, MessageContext messageContext)
            throws APIManagementException {
        String organization = RestApiUtil.getValidatedOrganization(messageContext);
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            ApiTypeWrapper apiTypeWrapper = apiConsumer.getAPIorAPIProductByUUID(apiId, organization,
                    APIConstants.API_IDENTIFIER_TYPE);
            String parentCommentID = null;
            CommentList comments = apiConsumer.getComments(apiTypeWrapper, parentCommentID, limit, offset);
            CommentListDTO commentDTO = CommentMappingUtil.fromCommentListToDTO(comments, includeCommenterInfo);

            String uriString = RestApiConstants.RESOURCE_PATH_APIS + "/" + apiId +
                    RestApiConstants.RESOURCE_PATH_COMMENTS;
            URI uri = new URI(uriString);
            return Response.ok(uri).entity(commentDTO).build();

        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToResourceNotFound(e) || RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                RestApiUtil.handleInternalServerError("Failed to get comments of API " + apiId, e, log);
            }
        } catch (URISyntaxException e) {
            String errorMessage = "Error while retrieving comments content location for API " + apiId;
            RestApiUtil.handleInternalServerError(errorMessage, e, log);
        }
        return null;
    }

    @Override
    public Response getCommentOfAPI(String commentId, String apiId, String xWSO2Tenant, String ifNoneMatch,
                                    Boolean includeCommenterInfo, Integer replyLimit, Integer replyOffset,
                                    MessageContext messageContext) throws APIManagementException {
        String organization = RestApiUtil.getValidatedOrganization(messageContext);
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            ApiTypeWrapper apiTypeWrapper = apiConsumer.getAPIorAPIProductByUUID(apiId, organization,
                    APIConstants.API_IDENTIFIER_TYPE);
            Comment comment = apiConsumer.getComment(apiTypeWrapper, commentId, replyLimit, replyOffset);

            if (comment != null) {
                CommentDTO commentDTO;
                if (includeCommenterInfo) {
                    Map<String, Map<String, String>> userClaimsMap = CommentMappingUtil
                            .retrieveUserClaims(comment.getUser(), new HashMap<>());
                    commentDTO = CommentMappingUtil.fromCommentToDTOWithUserInfo(comment, userClaimsMap);
                } else {
                    commentDTO = CommentMappingUtil.fromCommentToDTO(comment);
                }
                String uriString = RestApiConstants.RESOURCE_PATH_APIS + "/" + apiId +
                        RestApiConstants.RESOURCE_PATH_COMMENTS + "/" + commentId;
                URI uri = new URI(uriString);
                return Response.ok(uri).entity(commentDTO).build();
            } else {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_COMMENTS,
                        String.valueOf(commentId), log);
            }
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                String errorMessage = "Error while retrieving comment for API : " + apiId + "with comment ID " + commentId;
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        } catch (URISyntaxException e) {
            String errorMessage = "Error while retrieving comment content location : " + apiId;
            RestApiUtil.handleInternalServerError(errorMessage, e, log);
        }
        return null;
    }

    @Override
    public Response getRepliesOfComment(String commentId, String apiId, String xWSO2Tenant, Integer limit,
                                        Integer offset, String ifNoneMatch, Boolean includeCommenterInfo,
                                        MessageContext messageContext) throws APIManagementException {
        String organization = RestApiUtil.getValidatedOrganization(messageContext);
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            ApiTypeWrapper apiTypeWrapper = apiConsumer.getAPIorAPIProductByUUID(apiId, organization,
                    APIConstants.API_IDENTIFIER_TYPE);
            CommentList comments = apiConsumer.getComments(apiTypeWrapper, commentId, limit, offset);
            CommentListDTO commentDTO = CommentMappingUtil.fromCommentListToDTO(comments, includeCommenterInfo);

            String uriString = RestApiConstants.RESOURCE_PATH_APIS + "/" + apiId +
                    RestApiConstants.RESOURCE_PATH_COMMENTS;
            URI uri = new URI(uriString);
            return Response.ok(uri).entity(commentDTO).build();

        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToResourceNotFound(e) || RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                RestApiUtil.handleInternalServerError("Failed to get comments of API " + apiId, e, log);
            }
        } catch (URISyntaxException e) {
            String errorMessage = "Error while retrieving comments content location for API " + apiId;
            RestApiUtil.handleInternalServerError(errorMessage, e, log);
        }
        return null;
    }

    @Override
    public Response editCommentOfAPI(String commentId, String apiId, PatchRequestBodyDTO patchRequestBodyDTO,
                                     MessageContext messageContext) throws APIManagementException {
        String username = RestApiCommonUtil.getLoggedInUsername();
        String organization = RestApiUtil.getValidatedOrganization(messageContext);
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            ApiTypeWrapper apiTypeWrapper = apiConsumer.getAPIorAPIProductByUUID(apiId, organization,
                    APIConstants.API_IDENTIFIER_TYPE);
            Comment comment = apiConsumer.getComment(apiTypeWrapper, commentId, 0, 0);
            if (comment != null) {
                if (comment.getUser().equals(username)) {
                    boolean commentEdited = false;
                    if (patchRequestBodyDTO.getCategory() != null && !(patchRequestBodyDTO.getCategory().equals(comment
                            .getCategory()))) {
                        comment.setCategory(patchRequestBodyDTO.getCategory());
                        commentEdited = true;
                    }
                    if (patchRequestBodyDTO.getContent() != null && !(patchRequestBodyDTO.getContent().equals(comment
                            .getText()))) {
                        comment.setText(patchRequestBodyDTO.getContent());
                        commentEdited = true;
                    }
                    if (commentEdited) {
                        if (apiConsumer.editComment(apiTypeWrapper, commentId, comment)) {
                            Comment editedComment = apiConsumer.getComment(apiTypeWrapper, commentId, 0, 0);
                            CommentDTO commentDTO = CommentMappingUtil.fromCommentToDTO(editedComment);

                            String uriString = RestApiConstants.RESOURCE_PATH_APIS + "/" + apiId +
                                    RestApiConstants.RESOURCE_PATH_COMMENTS + "/" + commentId;
                            URI uri = new URI(uriString);
                            return Response.ok(uri).entity(commentDTO).build();
                        }
                    } else {
                        return Response.ok().build();
                    }
                } else {
                    RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_COMMENTS, String.valueOf(commentId)
                            , log);
                }
            } else {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_COMMENTS,
                        String.valueOf(commentId), log);
            }
        } catch (URISyntaxException e) {
            String errorMessage = "Error while retrieving comment content location for API " + apiId;
            RestApiUtil.handleInternalServerError(errorMessage, e, log);
        }
        return null;
    }

    @Override
    public Response deleteComment(String commentId, String apiId, String ifMatch, MessageContext messageContext)
            throws APIManagementException {

        String organization = RestApiUtil.getValidatedOrganization(messageContext);
        String username = RestApiCommonUtil.getLoggedInUsername();
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            ApiTypeWrapper apiTypeWrapper = apiConsumer.getAPIorAPIProductByUUID(apiId, organization,
                    APIConstants.API_IDENTIFIER_TYPE);
            Comment comment = apiConsumer.getComment(apiTypeWrapper, commentId, 0, 0);
            if (comment != null) {
                String[] tokenScopes = (String[]) PhaseInterceptorChain.getCurrentMessage().getExchange()
                        .get(RestApiConstants.USER_REST_API_SCOPES);
                if (Arrays.asList(tokenScopes).contains("apim:admin") || comment.getUser().equals(username)) {
                    if (apiConsumer.deleteComment(apiTypeWrapper, commentId)) {
                        JSONObject obj = new JSONObject();
                        obj.put("id", commentId);
                        obj.put("message", "The comment has been deleted");
                        return Response.ok(obj).type(MediaType.APPLICATION_JSON).build();
                    } else {
                        return Response.status(405, "Method Not Allowed").type(MediaType
                                .APPLICATION_JSON).build();
                    }
                } else {
                    return Response.status(403, "Forbidden").type(MediaType.APPLICATION_JSON).build();
                }
            } else {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_COMMENTS,
                        String.valueOf(commentId), log);
            }
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                String errorMessage = "Error while deleting comment " + commentId + "for API " + apiId;
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        }
        return null;
    }

    @Override
    public Response apisApiIdDocumentsDocumentIdContentGet(String apiId, String documentId, String xWSO2Tenant,
            String ifNoneMatch, MessageContext messageContext) {
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();

            DocumentationContent docContent = apiConsumer.getDocumentationContent(apiId, documentId, organization);
            if (docContent == null) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_DOCUMENTATION, documentId);
                return null;
            }

            // gets the content depending on the type of the document
            if (docContent.getSourceType().equals(DocumentationContent.ContentSourceType.FILE)) {
                String contentType = docContent.getResourceFile().getContentType();
                contentType = contentType == null ? RestApiConstants.APPLICATION_OCTET_STREAM : contentType;
                String name = docContent.getResourceFile().getName();
                return Response.ok(docContent.getResourceFile().getContent())
                        .header(RestApiConstants.HEADER_CONTENT_TYPE, contentType)
                        .header(RestApiConstants.HEADER_CONTENT_DISPOSITION, "attachment; filename=\"" + name + "\"")
                        .build();
            } else if (docContent.getSourceType().equals(DocumentationContent.ContentSourceType.INLINE)
                    || docContent.getSourceType().equals(DocumentationContent.ContentSourceType.MARKDOWN)) {
                String content = docContent.getTextContent();
                return Response.ok(content)
                        .header(RestApiConstants.HEADER_CONTENT_TYPE, APIConstants.DOCUMENTATION_INLINE_CONTENT_TYPE)
                        .build();
            } else if (docContent.getSourceType().equals(DocumentationContent.ContentSourceType.URL)) {
                String sourceUrl = docContent.getTextContent();
                return Response.seeOther(new URI(sourceUrl)).build();
            }
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                String errorMessage = "Error while retrieving document " + documentId + " of the API " + apiId;
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        } catch (URISyntaxException e) {
            String errorMessage = "Error while retrieving source URI location of " + documentId;
            RestApiUtil.handleInternalServerError(errorMessage, e, log);
        }
        return null;
    }

    @Override
    public Response apisApiIdDocumentsDocumentIdGet(String apiId, String documentId, String xWSO2Tenant,
            String ifModifiedSince, MessageContext messageContext) {
        Documentation documentation;
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            String username = RestApiCommonUtil.getLoggedInUsername();
            APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username);

            if (!RestAPIStoreUtils.isUserAccessAllowedForAPIByUUID(apiId, organization)) {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, log);
            }

            documentation = apiConsumer.getDocumentation(apiId, documentId, organization);
            if (null != documentation) {
                DocumentDTO documentDTO = DocumentationMappingUtil.fromDocumentationToDTO(documentation);
                return Response.ok().entity(documentDTO).build();
            } else {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_DOCUMENTATION, documentId, log);
            }
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                RestApiUtil.handleInternalServerError("Error while getting API " + apiId, e, log);
            }
        }
        return null;
    }

    @Override
    public Response apisApiIdDocumentsGet(String apiId, Integer limit, Integer offset, String xWSO2Tenant,
            String ifNoneMatch, MessageContext messageContext) {
        //pre-processing
        //setting default limit and offset values if they are not set
        limit = limit != null ? limit : RestApiConstants.PAGINATION_LIMIT_DEFAULT;
        offset = offset != null ? offset : RestApiConstants.PAGINATION_OFFSET_DEFAULT;
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            String username = RestApiCommonUtil.getLoggedInUsername();
            APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username);

            //this will fail if user doesn't have access to the API or the API does not exist
            //APIIdentifier apiIdentifier = APIMappingUtil.getAPIIdentifierFromUUID(apiId, organization);

            //List<Documentation> documentationList = apiConsumer.getAllDocumentation(apiIdentifier, username);
            List<Documentation> documentationList = apiConsumer.getAllDocumentation(apiId, organization);
            DocumentListDTO documentListDTO = DocumentationMappingUtil
                    .fromDocumentationListToDTO(documentationList, offset, limit);

            //todo : set total count properly
            DocumentationMappingUtil
                    .setPaginationParams(documentListDTO, apiId, offset, limit, documentationList.size());
            return Response.ok().entity(documentListDTO).build();
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                RestApiUtil.handleInternalServerError("Error while getting API " + apiId, e, log);
            }
        } /*catch (UnsupportedEncodingException e) {
            String errorMessage = "Error while Decoding apiId" + apiId;
            RestApiUtil.handleInternalServerError(errorMessage, e, log);
        }*/
        return null;
    }

    @Override
    public Response apisApiIdRatingsGet(String id, Integer limit, Integer offset, String xWSO2Tenant,
            MessageContext messageContext) {
        //pre-processing
        //setting default limit and offset values if they are not set
        limit = limit != null ? limit : RestApiConstants.PAGINATION_LIMIT_DEFAULT;
        offset = offset != null ? offset : RestApiConstants.PAGINATION_OFFSET_DEFAULT;
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            String username = RestApiCommonUtil.getLoggedInUsername();
            APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username);
            apiConsumer.checkAPIVisibility(id, organization);
            float avgRating = apiConsumer.getAverageAPIRating(id);
            int userRating = 0;
            if (!APIConstants.WSO2_ANONYMOUS_USER.equals(username)) {
                userRating = apiConsumer.getUserRating(id, username);
            }
            List<RatingDTO> ratingDTOList = new ArrayList<>();
            JSONArray array = apiConsumer.getAPIRatings(id);
            for (int i = 0; i < array.size(); i++) {
                JSONObject obj = (JSONObject) array.get(i);
                RatingDTO ratingDTO = APIMappingUtil.fromJsonToRatingDTO(obj);
                ratingDTO.setApiId(id);
                ratingDTOList.add(ratingDTO);
            }
            RatingListDTO ratingListDTO = APIMappingUtil.fromRatingListToDTO(ratingDTOList, offset, limit);
            ratingListDTO.setUserRating(userRating);
            ratingListDTO.setAvgRating(String.valueOf(avgRating));
            APIMappingUtil.setRatingPaginationParams(ratingListDTO, id, offset, limit, ratingDTOList.size());
            return Response.ok().entity(ratingListDTO).build();
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(
                        RestApiConstants.RESOURCE_RATING + " for " + RestApiConstants.RESOURCE_API, id, e, log);
            } else {
                RestApiUtil.handleInternalServerError("Error while retrieving ratings for API " + id, e, log);
            }
        }
        return null;
    }

    /**
     * Rest api implementation to downloading the client sdk for given api in given sdk language.
     *
     * @param apiId : The id of the api.
     * @param language : Preferred sdk language.
     * @param messageContext : messageContext
     * @return : The sdk as a zip archive.
     */
    @Override
    public Response apisApiIdSdksLanguageGet(String apiId, String language, String xWSO2Tenant,
            MessageContext messageContext) throws APIManagementException {

        if (StringUtils.isEmpty(apiId) || StringUtils.isEmpty(language)) {
            String message = "Error generating the SDK. API id or language should not be empty";
            RestApiUtil.handleBadRequest(message, log);
        }
        String superOrganization = RestApiUtil.getValidatedOrganization(messageContext);
        OrganizationInfo userOrgInfo = RestApiUtil.getOrganizationInfo(messageContext);
        userOrgInfo.setSuperOrganization(superOrganization);
        APIDTO api = getAPIByAPIId(apiId, superOrganization, userOrgInfo);
        APIClientGenerationManager apiClientGenerationManager = new APIClientGenerationManager();
        Map<String, String> sdkArtifacts;
        String swaggerDefinition = api.getApiDefinition();
        if (api != null) {
            try {
                sdkArtifacts = apiClientGenerationManager.generateSDK(language, api.getName(), api.getVersion(),
                        swaggerDefinition);
                //Create the sdk response.
                File sdkFile = new File(sdkArtifacts.get("zipFilePath"));
                File sdkTempDirectory = new File(sdkArtifacts.get("tempDirectoryPath"));
                StreamingOutput sdkStream = streamAndRemoveSdk(sdkFile, sdkTempDirectory);
                return Response.ok(sdkStream, MediaType.APPLICATION_OCTET_STREAM_TYPE).header("Content-Disposition",
                        "attachment; filename=\"" + sdkArtifacts.get("zipFileName") + "\"" ).build();
            } catch (APIClientGenerationException e) {
                String message = "Error generating client sdk for api: " + api.getName() + " for language: " + language;
                RestApiUtil.handleInternalServerError(message, e, log);
            }
        }
        String message = "Could not find an API for ID " + apiId;
        RestApiUtil.handleResourceNotFoundError(message, log);
        return null;
    }

    /**
     * Creates the response body for a generated SDK. The archive is streamed to the client, and the temporary
     * directory holding the generated SDK is removed once the body has been written, so nothing is left behind on
     * disk even when the archive cannot be read.
     *
     * @param sdkArchive       Generated SDK archive
     * @param sdkTempDirectory Temporary directory the SDK was generated in
     * @return Response body that writes the archive
     */
    static StreamingOutput streamAndRemoveSdk(File sdkArchive, File sdkTempDirectory) {

        return output -> {
            try (InputStream sdkInputStream = Files.newInputStream(sdkArchive.toPath())) {
                IOUtils.copy(sdkInputStream, output);
            } finally {
                FileUtils.deleteQuietly(sdkTempDirectory);
            }
        };
    }

    /**
     * Retrieves the swagger document of an API
     *
     * @param apiId API identifier
     * @param environmentName name of the gateway environment
     * @param ifNoneMatch If-None-Match header value
     * @param xWSO2Tenant requested tenant domain for cross tenant invocations
     * @param messageContext CXF message context
     * @return Swagger document of the API for the given cluster or gateway environment
     */
    @Override
    public Response apisApiIdSwaggerGet(String apiId, String environmentName,
            String ifNoneMatch, String xWSO2Tenant, String xWSO2TenantQ, String query, MessageContext messageContext) {
        try {
            String organization;
            if (StringUtils.isNotEmpty(xWSO2TenantQ) && StringUtils.isEmpty(xWSO2Tenant)) {
                organization = RestApiUtil.getRequestedTenantDomain(xWSO2TenantQ);
            } else {
                organization = RestApiUtil.getValidatedOrganization(messageContext);
            }
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();

            API api = apiConsumer.getLightweightAPIByUUID(apiId, organization);
            if (api.getUuid() == null) {
                api.setUuid(apiId);
            }

            if (api.getSwaggerDefinition() != null) {
                api.setSwaggerDefinition(APIUtil.removeInterceptorsFromSwagger(
                        APIUtil.removeXMediationScriptsFromSwagger(api.getSwaggerDefinition())));
            } else {
                api.setSwaggerDefinition(apiConsumer.getOpenAPIDefinition(apiId, organization));
            }

            // gets the first available environment if environment is not provided
            if (StringUtils.isEmpty(environmentName)) {
                Map<String, Environment> existingEnvironments = APIUtil.getEnvironments(organization);
                Set<String> deployedEnvironments = APIUtil.getDeployedEnvironments(apiId);

                // get the intersection of existing environments and deployed environments to
                // find the valid environments of the API
                // there can be multiple environments that the api revision is deployed to.
                Set<String> validEnvironments = existingEnvironments.keySet().stream()
                        .filter(deployedEnvironments::contains)
                        .collect(Collectors.toSet());

                // find a valid environment name from API
                // gateway environment may be invalid due to inconsistent state of the API
                // example: publish an API and later rename gateway environment from configurations
                //          then the old gateway environment name becomes invalid
                for (String environmentNameOfApi : api.getEnvironments()) {
                    if (validEnvironments.contains(environmentNameOfApi)) {
                        environmentName = environmentNameOfApi;
                        break;
                    }
                }

                // if all environment of API are invalid or there are no environments (i.e. empty)
                if (StringUtils.isEmpty(environmentName)) {
                    // if there are no environments in the API, take a random environment from the existing ones.
                    // This is to make sure the swagger doesn't have invalid endpoints
                    if (!existingEnvironments.keySet().isEmpty()) {
                        environmentName = existingEnvironments.keySet().iterator().next();
                    }
                }
            }

            String apiSwagger = null;
            if (StringUtils.isNotEmpty(environmentName)) {
                try {
                    if (StringUtils.isNotEmpty(query)){
                        String kmId = APIMappingUtil.getKmIdValue(query);
                        if (StringUtils.isNotBlank(kmId)) {
                            apiSwagger = apiConsumer.getOpenAPIDefinitionForEnvironmentByKm(api, environmentName, kmId);
                        }
                    } else {
                        apiSwagger = apiConsumer.getOpenAPIDefinitionForEnvironment(api, environmentName);
                    }
                } catch (APIManagementException e) {
                    // handle gateway not found exception otherwise pass it
                    if (RestApiUtil.isDueToResourceNotFound(e)) {
                        RestApiUtil.handleResourceNotFoundError(
                                "Gateway environment '" + environmentName + "' not found", e, log);
                        return null;
                    }
                    throw e;
                }
            } else {
                apiSwagger = api.getSwaggerDefinition();
            }

            return Response.ok().entity(apiSwagger).header("Content-Disposition",
                    "attachment; filename=\"" + "swagger.json" + "\"" ).build();
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                String errorMessage = "Error while retrieving swagger of API : " + apiId;
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        }
        return null;
    }

    @Override
    public Response apisApiIdThumbnailGet(String apiId, String xWSO2Tenant, String ifNoneMatch, MessageContext messageContext) {
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();

            //this will fail if user does not have access to the API or the API does not exist
            apiConsumer.getLightweightAPIByUUID(apiId, organization);
            ResourceFile thumbnailResource = apiConsumer.getIcon(apiId, organization);

            if (thumbnailResource != null) {
                return Response
                        .ok(thumbnailResource.getContent(), MediaType.valueOf(thumbnailResource.getContentType()))
                        .build();
            } else {
                return Response.noContent().build();
            }
        } catch (APIManagementException e) {
            //Auth failure occurs when cross tenant accessing APIs. Sends 404, since we don't need to expose the
            // existence of the resource
            if (RestApiUtil.isDueToResourceNotFound(e) || RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                String errorMessage = "Error while retrieving thumbnail of API : " + apiId;
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        } 
        return null;
    }

    @Override
    public Response apisApiIdTopicsGet(String apiId, String xWSO2Tenant, MessageContext messageContext) throws APIManagementException {
        if (org.apache.commons.lang.StringUtils.isNotEmpty(apiId)) {
            String username = RestApiCommonUtil.getLoggedInUsername();
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            Set<Topic> topics;
            try {
                APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username);
                ApiTypeWrapper apiTypeWrapper = apiConsumer.getAPIorAPIProductByUUID(apiId, organization,
                        APIConstants.API_IDENTIFIER_TYPE);
                TopicListDTO topicListDTO;
                if (apiTypeWrapper.isAPIProduct()) {
                    topics = apiConsumer.getTopics(apiTypeWrapper.getApiProduct().getUuid());
                } else {
                    topics = apiConsumer.getTopics(apiTypeWrapper.getApi().getUuid());
                }
                topicListDTO = AsyncAPIMappingUtil.fromTopicListToDTO(topics);
                return Response.ok().entity(topicListDTO).build();
            } catch (APIManagementException e) {
                if (RestApiUtil.isDueToResourceNotFound(e) || RestApiUtil.isDueToAuthorizationFailure(e)) {
                    RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
                } else {
                    RestApiUtil.handleInternalServerError("Failed to get topics of Async API " + apiId, e, log);
                }
            }
        } else {
            RestApiUtil.handleBadRequest("API Id is missing in request", log);
        }
        return null;
    }

    @Override
    public Response apisApiIdUserRatingPut(String id, RatingDTO body, String xWSO2Tenant,
            MessageContext messageContext) {
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            int rating = 0;
            String username = RestApiCommonUtil.getLoggedInUsername();
            APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username);
            //this will fail if user doesn't have access to the API or the API does not exist
            apiConsumer.checkAPIVisibility(id, organization);

            if (body != null) {
                rating = body.getRating();
            }
            switch (rating) {
                //Below case 0[Rate 0] - is to remove ratings from a user
                case 0: {
                    apiConsumer.rateAPI(id, APIRating.RATING_ZERO, username);
                    break;
                }
                case 1: {
                    apiConsumer.rateAPI(id, APIRating.RATING_ONE, username);
                    break;
                }
                case 2: {
                    apiConsumer.rateAPI(id, APIRating.RATING_TWO, username);
                    break;
                }
                case 3: {
                    apiConsumer.rateAPI(id, APIRating.RATING_THREE, username);
                    break;
                }
                case 4: {
                    apiConsumer.rateAPI(id, APIRating.RATING_FOUR, username);
                    break;
                }
                case 5: {
                    apiConsumer.rateAPI(id, APIRating.RATING_FIVE, username);
                    break;
                }
                default: {
                    RestApiUtil.handleBadRequest("Provided API Rating is not in the range from 1 to 5", log);
                }
            }
            JSONObject obj = apiConsumer.getUserRatingInfo(id, username);
            RatingDTO ratingDTO = new RatingDTO();
            if (obj != null && !obj.isEmpty()) {
                ratingDTO = APIMappingUtil.fromJsonToRatingDTO(obj);
                ratingDTO.setApiId(id);
            }
            return Response.ok().entity(ratingDTO).build();
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(
                        RestApiConstants.RESOURCE_RATING + " for " + RestApiConstants.RESOURCE_API, id, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(
                        RestApiConstants.RESOURCE_RATING + " for " + RestApiConstants.RESOURCE_API, id, e, log);
            } else {
                RestApiUtil
                        .handleInternalServerError("Error while adding/updating user rating for API " + id, e, log);
            }
        }
        return null;
    }

    @Override
    public Response apisApiIdUserRatingGet(String id, String xWSO2Tenant, String ifNoneMatch,
            MessageContext messageContext) {
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            String username = RestApiCommonUtil.getLoggedInUsername();
            APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username);
            //this will fail if user doesn't have access to the API or the API does not exist
            apiConsumer.checkAPIVisibility(id, organization);
            JSONObject obj = apiConsumer.getUserRatingInfo(id, username);
            RatingDTO ratingDTO = new RatingDTO();
            if (obj != null && !obj.isEmpty()) {
                ratingDTO = APIMappingUtil.fromJsonToRatingDTO(obj);
                ratingDTO.setApiId(id);
            }
            return Response.ok().entity(ratingDTO).build();
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(
                        RestApiConstants.RESOURCE_RATING + " for " + RestApiConstants.RESOURCE_API, id, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(
                        RestApiConstants.RESOURCE_RATING + " for " + RestApiConstants.RESOURCE_API, id, e, log);
            } else {
                RestApiUtil.handleInternalServerError("Error while retrieving user rating for API " + id, e, log);
            }
        }
        return null;
    }

    @Override
    public Response apisApiIdUserRatingDelete(String apiId, String xWSO2Tenant, String ifMatch,
            MessageContext messageContext) {
        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            String username = RestApiCommonUtil.getLoggedInUsername();
            APIConsumer apiConsumer = RestApiCommonUtil.getConsumer(username);
            //this will fail if user doesn't have access to the API or the API does not exist
            apiConsumer.checkAPIVisibility(apiId, organization);
            apiConsumer.removeAPIRating(apiId, username);
            return Response.ok().build();
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(
                        RestApiConstants.RESOURCE_RATING + " for " + RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(
                        RestApiConstants.RESOURCE_RATING + " for " + RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                RestApiUtil.handleInternalServerError("Error while deleting user rating for API " + apiId, e, log);
            }
        }
        return null;
    }

    @Override
    public Response getWSDLOfAPI(String apiId, String fileFormat, String environmentName,
                                 String ifNoneMatch, String xWSO2Tenant, Long exp, String sig, String xWSO2TenantQ,
                                 MessageContext messageContext) throws APIManagementException {
        String organization;
        if (StringUtils.isNotEmpty(xWSO2TenantQ) && StringUtils.isEmpty(xWSO2Tenant)) {
            organization = RestApiUtil.getRequestedTenantDomain(xWSO2TenantQ);
        } else {
            organization = RestApiUtil.getValidatedOrganization(messageContext);
        }
        APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
        API api;
        if (exp != null && exp != 0L && StringUtils.isNotEmpty(sig)) {
            // private API path: validate signature and get the API bypassing normal visibility checks
            RestApiCommonUtil.validateSignedUrl(exp, sig, apiId);
            api = apiConsumer.getAPIWithoutPermissionCheck(apiId, organization);
        } else {
            // Public API path: visibility checks applied inside getLightweightAPIByUUID
            api = apiConsumer.getLightweightAPIByUUID(apiId, organization);
        }
        APIIdentifier apiIdentifier = api.getId();

        Map<String, Environment> environments = APIUtil.getEnvironments(organization);
        if (environments != null && environments.size() > 0) {
            if (StringUtils.isEmpty(environmentName)) {
                environmentName = api.getEnvironments().iterator().next();
            }

            Environment selectedEnvironment = null;
            for (Environment environment: environments.values()) {
               if (environment.getName().equals(environmentName)) {
                   selectedEnvironment = environment;
                   break;
               }
            }

            if (selectedEnvironment == null) {
                throw new APIManagementException(ExceptionCodes.from(ExceptionCodes.INVALID_GATEWAY_ENVIRONMENT,
                        environmentName));
            }
            ResourceFile wsdl = apiConsumer.getWSDL(api, fileFormat, selectedEnvironment.getName(), selectedEnvironment.getType(),
                    organization);

            return RestApiUtil.getResponseFromResourceFileForDevportal(apiIdentifier.toString(), wsdl);
        } else {
            throw new APIManagementException(ExceptionCodes.from(ExceptionCodes.NO_GATEWAY_ENVIRONMENTS_ADDED,
                    apiIdentifier.toString()));
        }
    }

    @Override
    public Response apisApiIdSubscriptionPoliciesGet(String apiId, String xWSO2Tenant, String ifNoneMatch,
                                                     MessageContext messageContext) throws APIManagementException {
        String superOrganization = RestApiUtil.getValidatedOrganization(messageContext);
        OrganizationInfo userOrgInfo = RestApiUtil.getOrganizationInfo(messageContext);
        userOrgInfo.setSuperOrganization(superOrganization);
        APIDTO apiInfo = getAPIByAPIId(apiId, superOrganization, userOrgInfo);
        List<Tier> availableThrottlingPolicyList = new ThrottlingPoliciesApiServiceImpl()
                .getThrottlingPolicyList(ThrottlingPolicyDTO.PolicyLevelEnum.SUBSCRIPTION.toString(), superOrganization);

        if (apiInfo != null ) {
            List<APITiersDTO> apiTiers = apiInfo.getTiers();
            if (apiTiers != null && !apiTiers.isEmpty()) {
                List<Tier> apiThrottlingPolicies = new ArrayList<>();
                for (Tier policy : availableThrottlingPolicyList) {
                    for (APITiersDTO apiTier :apiTiers) {
                        if (apiTier.getTierName().equalsIgnoreCase(policy.getName())) {
                            apiThrottlingPolicies.add(policy);
                        }
                    }
                }
                return Response.ok().entity(apiThrottlingPolicies).build();
            }
        }
        return null;
    }

    private APIDTO getAPIByAPIId(String apiId, String organization, OrganizationInfo userOrgInfo) {
        try {
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            ApiTypeWrapper api = apiConsumer.getAPIorAPIProductByUUID(apiId, organization,
                    APIConstants.API_IDENTIFIER_TYPE);
            String status = api.getStatus();
            String userOrg = userOrgInfo.getOrganizationId();

            String userName = RestApiCommonUtil.getLoggedInUsername();

            if (!api.isAPIProduct() && !RestApiUtil.isOrganizationVisibilityAllowed(userName,
                    api.getApi().getVisibleOrganizations(), userOrg)) {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, log);
            }

            if (!api.isAPIProduct() && !StringUtils.isEmpty(userOrgInfo.getOrganizationId())) {
                org.wso2.carbon.apimgt.rest.api.store.v1.utils.APIUtils.updateAvailableTiersByOrganization(
                        api.getApi(), userOrgInfo.getOrganizationId());
            }

            // Extracting clicked API name by the user, for the recommendation system
            apiConsumer.publishClickedAPI(api, userName, organization);

            if (APIConstants.PUBLISHED.equals(status) || APIConstants.PROTOTYPED.equals(status)
                            || APIConstants.DEPRECATED.equals(status)) {

                APIDTO apidto = APIMappingUtil.fromAPItoDTO(api, organization);
                long subscriptionCountOfAPI = apiConsumer.getSubscriptionCountOfAPI(apiId, organization);
                apidto.setSubscriptions(subscriptionCountOfAPI);
                return apidto;
            } else {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, log);
            }
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToAuthorizationFailure(e)) {
                RestApiUtil.handleAuthorizationFailure(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                String errorMessage = "Error while retrieving API : " + apiId;
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        }
        return null;
    }

    /**
     * To check whether a particular exception is due to access control restriction.
     *
     * @param e Exception object.
     * @return true if the the exception is caused due to authorization failure.
     */
    private boolean isAuthorizationFailure(Exception e) {
        String errorMessage = e.getMessage();
        return errorMessage != null && errorMessage.contains(APIConstants.UN_AUTHORIZED_ERROR_MESSAGE);
    }

    /**
     * Generates a URL to download API definition documents (WSDL, Swagger, OpenAPI) of an API for a given gateway
     * environment.
     *
     * @param resourceType    Type of the API definition document (wsdl, swagger, openapi)
     * @param apiId           API identifier
     * @param environmentName name of the gateway environment
     * @param xWSO2Tenant     requested tenant domain for cross tenant invocations
     * @param messageContext  CXF message context
     * @return URL to download the API definition document for the given gateway environment
     */
    @Override
    public Response generateDefinitionURL(String resourceType, String apiId, String environmentName,
            String xWSO2Tenant, MessageContext messageContext) throws APIManagementException {
        String generatedUrl = null;

        try {
            String organization = RestApiUtil.getValidatedOrganization(messageContext);
            if (StringUtils.isBlank(resourceType) ||
                    !AllowedResourceType.contains(resourceType.toLowerCase())) {
                throw new APIManagementException(
                        ExceptionCodes.from(ExceptionCodes.UNSUPPORTED_RESOURCE_TYPE, resourceType));
            }
            APIConsumer apiConsumer = RestApiCommonUtil.getLoggedInUserConsumer();
            API api = apiConsumer.getLightweightAPIByUUID(apiId, organization);
            APIIdentifier apiIdentifier = api.getId();
            // Validate resource type and API type compatibility
            if (APIConstants.WSDL_RESOURCE_TYPE.equalsIgnoreCase(resourceType)) {
                if (!APIConstants.API_TYPE_SOAP.equalsIgnoreCase(api.getType())) {
                    throw new APIManagementException(
                            ExceptionCodes.from(ExceptionCodes.API_TYPE_INCOMPATIBLE_WITH_RESOURCE, resourceType,
                                    api.getType()));
                }
            }
            Map<String, Environment> environments = APIUtil.getEnvironments(organization);
            if (environments != null && environments.size() > 0) {
                if (StringUtils.isEmpty(environmentName)) {
                    environmentName = api.getEnvironments().iterator().next();
                }
                Environment selectedEnvironment = environments.get(environmentName);
                if (selectedEnvironment == null) {
                    throw new APIManagementException(
                            ExceptionCodes.from(ExceptionCodes.INVALID_GATEWAY_ENVIRONMENT, environmentName));
                }

                if (APIConstants.WSDL_RESOURCE_TYPE.equalsIgnoreCase(resourceType)) {
                    URI baseUrl;
                    if (!APIConstants.SUPER_TENANT_DOMAIN.equalsIgnoreCase(organization)) {
                        baseUrl = messageContext.getUriInfo().getBaseUriBuilder().path(RestApiConstants.RESOURCE_PATH_APIS)
                                .path(apiId).path(resourceType.toLowerCase())
                                .queryParam(APIConstants.RestApiConstants.ENVIRONMENT_NAME,
                                        selectedEnvironment.getName())
                                .queryParam(RestApiConstants.QUERY_PARAM_X_WSO2_TENANT, organization).build();
                    } else {
                        baseUrl = messageContext.getUriInfo().getBaseUriBuilder().path(RestApiConstants.RESOURCE_PATH_APIS)
                                .path(apiId).path(resourceType.toLowerCase())
                                .queryParam(APIConstants.RestApiConstants.ENVIRONMENT_NAME,
                                        selectedEnvironment.getName()).build();
                    }
                    if (APIConstants.PERMISSION_NOT_RESTRICTED.equalsIgnoreCase(api.getVisibility())) {
                        generatedUrl = String.valueOf(baseUrl);
                    } else {
                        String separator = baseUrl.getQuery() == null ? "?" : "&";
                        generatedUrl = RestApiCommonUtil.generateSignedUrl(String.valueOf(baseUrl), separator, apiId);
                    }
                }
                return Response.ok(generatedUrl).build();
            } else {
                throw new APIManagementException(
                        ExceptionCodes.from(ExceptionCodes.NO_GATEWAY_ENVIRONMENTS_ADDED, apiIdentifier.toString()));
            }
        } catch (APIManagementException e) {
            if (RestApiUtil.isDueToResourceNotFound(e)) {
                RestApiUtil.handleResourceNotFoundError(RestApiConstants.RESOURCE_API, apiId, e, log);
            } else {
                String errorMessage = "Error while generating definition URL for API : " + apiId;
                RestApiUtil.handleInternalServerError(errorMessage, e, log);
            }
        }
        return null;
    }

}
