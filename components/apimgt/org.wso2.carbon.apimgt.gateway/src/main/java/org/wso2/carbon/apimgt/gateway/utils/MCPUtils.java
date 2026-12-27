/*
 * Copyright (c) 2025-2026, Choreo Labs LLC. (https://choreolabs.com).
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

package org.wso2.carbon.apimgt.gateway.utils;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.apache.axis2.AxisFault;
import org.apache.axis2.Constants;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.apache.http.HttpStatus;
import org.apache.synapse.Mediator;
import org.apache.synapse.MessageContext;
import org.apache.synapse.SynapseConstants;
import org.apache.synapse.commons.json.JsonUtil;
import org.apache.synapse.core.axis2.Axis2MessageContext;
import org.apache.synapse.transport.passthru.PassThroughConstants;
import org.apache.synapse.transport.passthru.util.RelayUtils;
import org.wso2.carbon.apimgt.api.model.APIOperationMapping;
import org.wso2.carbon.apimgt.api.model.BackendOperation;
import org.wso2.carbon.apimgt.api.model.BackendOperationMapping;
import org.wso2.carbon.apimgt.api.model.VHost;
import org.wso2.carbon.apimgt.api.model.subscription.URLMapping;
import org.wso2.carbon.apimgt.gateway.APIMgtGatewayConstants;
import org.wso2.carbon.apimgt.gateway.exception.McpException;
import org.wso2.carbon.apimgt.gateway.exception.McpExceptionWithId;
import org.wso2.carbon.apimgt.gateway.handlers.Utils;
import org.wso2.carbon.apimgt.gateway.handlers.security.APIKeyValidator;
import org.wso2.carbon.apimgt.gateway.handlers.security.APISecurityException;
import org.wso2.carbon.apimgt.gateway.internal.DataHolder;
import org.wso2.carbon.apimgt.gateway.internal.ServiceReferenceHolder;
import org.wso2.carbon.apimgt.gateway.mcp.request.McpRequest;
import org.wso2.carbon.apimgt.gateway.mcp.request.Params;
import org.wso2.carbon.apimgt.gateway.mcp.response.McpResponseDto;
import org.wso2.carbon.apimgt.impl.APIConstants;
import org.wso2.carbon.apimgt.impl.APIManagerConfiguration;
import org.wso2.carbon.apimgt.keymgt.model.entity.API;
import org.wso2.carbon.mcp.transformer.exception.MCPRequestResolverException;
import org.wso2.carbon.mcp.transformer.impl.PrefixBasedSchemaMappingParser;
import org.wso2.carbon.mcp.transformer.impl.RequestResolver;
import org.wso2.carbon.mcp.transformer.model.ResolvedRequest;
import org.wso2.carbon.mcp.transformer.model.SchemaMapping;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MCPUtils {
    private static final Log log = LogFactory.getLog(MCPUtils.class);
    private static final String CONTENT_ENCODING_HEADER = "Content-Encoding";

    /**
     * Validates the MCP request.
     *
     * @param request MCP request object
     * @return true if the request is valid, false otherwise
     * @throws McpException if the request is invalid
     */
    public static boolean validateRequest(McpRequest request) throws McpException {
        if (log.isDebugEnabled()) {
            log.debug("Validating MCP request");
        }
        String jsonRpcVersion = request.getJsonRpcVersion();
        if (StringUtils.isEmpty(jsonRpcVersion)) {
            throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                    APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing jsonrpc field");
        }
        if (!APIConstants.MCP.RpcConstants.JSON_RPC_VERSION.equals(jsonRpcVersion)) {
            throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                    APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Invalid JSON-RPC version");
        }

        String method = request.getMethod();
        if (StringUtils.isEmpty(method)) {
            throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                    APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing method field");
        }

        Object id = request.getId();
        if (id == null && !APIConstants.MCP.METHOD_NOTIFICATION_INITIALIZED.equals(method)) {
            throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                    APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing id field");
        }
        return true;
    }

    /**
     * Processes the MCP requests for existing APIs and direct backends.
     *
     * @param matchedMcpApi     matched API in the gateway
     * @param requestObject     MCP request payload
     * @param method            MCP JSON RPC method
     * @return the response payload as a String
     */
    public static McpResponseDto processInternalRequest(MessageContext messageContext, API matchedMcpApi,
            McpRequest requestObject, String method) {
        try {
            Object id = -1;
            if (!method.contains("notifications/")) {
                id = requestObject.getId();
            }

            switch (method) {
                case APIConstants.MCP.METHOD_INITIALIZE:
                    validateInitializeRequest(id, requestObject);
                    return handleMcpInitialize(id, matchedMcpApi);
                case APIConstants.MCP.METHOD_TOOL_LIST:
                    return handleMcpToolList(id, matchedMcpApi, false);
                case APIConstants.MCP.METHOD_TOOL_CALL:
                    validateToolsCallRequest(requestObject, matchedMcpApi);
                    return handleMcpToolsCall(messageContext, id, matchedMcpApi, requestObject);
                case APIConstants.MCP.METHOD_PING:
                    return handleMcpPing(id);
                case APIConstants.MCP.METHOD_RESOURCES_LIST:
                    return new McpResponseDto(MCPPayloadGenerator.generateResourceListResponse(id), 200, null);
                case APIConstants.MCP.METHOD_RESOURCE_TEMPLATE_LIST:
                    return new McpResponseDto(MCPPayloadGenerator.generateResourceTemplateListResponse(id), 200, null);
                case APIConstants.MCP.METHOD_PROMPTS_LIST:
                    return new McpResponseDto(MCPPayloadGenerator.generatePromptListResponse(id), 200, null);
                case APIConstants.MCP.METHOD_NOTIFICATION_INITIALIZED:
                    // We don't need to send a reply when it's a notification
                    return null;
                default:
                    throw new McpException(APIConstants.MCP.RpcConstants.METHOD_NOT_FOUND_CODE,
                            APIConstants.MCP.RpcConstants.METHOD_NOT_FOUND_MESSAGE, "Method not found");
            }
        } catch (McpException e) {
            return new McpResponseDto(e.toJsonRpcErrorPayload(), 200, null);
        }
    }

    /**
     * Validates the MCP initialize request.
     *
     * @param id            id of the request
     * @param requestObject MCP request object
     * @throws McpException if the request is invalid
     */
    public static void validateInitializeRequest(Object id, McpRequest requestObject) throws McpException {
        if (requestObject.getParams() != null) {
            Params params = requestObject.getParams();
            String protocolVersion = params.getProtocolVersion();
            if (StringUtils.isEmpty(protocolVersion)) {
                throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                        APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing or empty protocolVersion field");
            }
            if(log.isDebugEnabled()) {
                log.debug("Protocol version validation successful: {}"+ protocolVersion);
            }
        } else {
            throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                    APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing params field");
        }
    }

    /**
     * Validates the MCP tools/call request.
     *
     * @param mcpRequest   MCP request object
     * @param matchedApi   matched API in the gateway
     * @throws McpException if the request is invalid
     */
    private static void validateToolsCallRequest(McpRequest mcpRequest, API matchedApi) throws McpException {
        Params params = mcpRequest.getParams();
        if (params != null) {
            String toolName = params.getToolName();
            if (StringUtils.isEmpty(toolName)) {
                throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                        APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing toolName field");
            } else {
                if (!validateToolName(toolName, matchedApi)) {
                    throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                            APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "The requested tool does not exist");
                }
            }
        } else {
            throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                    APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing params field");
        }
    }

    private static boolean validateToolName(String toolName, API matchedApi) {
        return matchedApi.getUrlMappings()
                .stream()
                .anyMatch(operation -> toolName.equals(operation.getUrlPattern()));
    }


    /**
     * Handles the MCP initialize request.
     *
     * @param id          id of the request
     * @param matchedApi  matched API in the gateway
     * @return the response payload as a String
     */
    public static McpResponseDto handleMcpInitialize(Object id, API matchedApi) {
        String name = matchedApi.getName();
        String version = matchedApi.getVersion();
        String description = "This is an MCP Server";
        return new McpResponseDto(MCPPayloadGenerator
                .getInitializeResponse(id, name, version, description, false),
                200, null);
    }

    /**
     * Handles the MCP tools/list request.
     *
     * @param id          id of the request
     * @param matchedApi  matched API in the gateway
     * @param isThirdParty whether the request is from a third-party client
     * @return the response payload as a String
     */
    public static McpResponseDto handleMcpToolList(Object id, API matchedApi, boolean isThirdParty) {
        return new McpResponseDto(
                MCPPayloadGenerator.generateToolListPayload(id, matchedApi.getUrlMappings(),
                        isThirdParty), 200, null);
    }

    /**
     * Handles the MCP tools/call request.
     *
     * @param messageContext message context of the request
     * @param id             id of the request
     * @param matchedApi     matched API in the gateway
     * @param mcpRequest     MCP request object
     * @return the response payload as a String
     * @throws McpException if an error occurs while processing the request
     */
    private static McpResponseDto handleMcpToolsCall(MessageContext messageContext, Object id, API matchedApi,
        McpRequest mcpRequest) throws McpException {
        Params params = mcpRequest.getParams();
        if (params != null) {
            String toolName = params.getToolName();
            URLMapping extendedOperation = matchedApi.getUrlMappings()
                    .stream()
                    .filter(operation -> operation.getUrlPattern().equals(toolName))
                    .findFirst()
                    .orElse(null);
            String subType = matchedApi.getSubtype();
            transformMcpRequest(messageContext, id, extendedOperation, mcpRequest, subType);
        }
        return null;
    }

    /**
     * Handles the MCP ping request.
     *
     * @param id id of the request
     * @return the response payload as a String
     */
    private static McpResponseDto handleMcpPing(Object id) {
        return new McpResponseDto(MCPPayloadGenerator.generatePingResponse(id), 200, null);
    }

    /**
     * Transforms the MCP request to a standard REST request.
     *
     * @param messageContext    message context of the request
     * @param id                id of the request
     * @param extendedOperation matched operation in the API
     * @param mcpRequest        MCP request object
     * @param subType           subtype of the API (existing API or direct backend)
     * @throws McpException if an error occurs while transforming the request
     */
    private static void transformMcpRequest(MessageContext messageContext, Object id, URLMapping extendedOperation,
                                            McpRequest mcpRequest, String subType) throws McpException {
        if (extendedOperation != null) {
            BackendOperation backendOperation = null;
            if (APIConstants.API_SUBTYPE_EXISTING_API.equals(subType)) {
                APIOperationMapping apiOperationMapping = extendedOperation.getApiOperationMapping();
                if (apiOperationMapping != null) {
                    backendOperation = apiOperationMapping.getBackendOperation();
                }
            } else if (APIConstants.API_SUBTYPE_DIRECT_BACKEND.equals(subType)) {
                BackendOperationMapping backendOperationMapping = extendedOperation.getBackendOperationMapping();
                if (backendOperationMapping != null) {
                    backendOperation = backendOperationMapping.getBackendOperation();
                }
            }

            if (backendOperation != null) {
                //process schema
                String schemaDefinition = extendedOperation.getSchemaDefinition();
                if (StringUtils.isEmpty(schemaDefinition)) {
                    throw new McpException(APIConstants.MCP.RpcConstants.INTERNAL_ERROR_CODE,
                            APIConstants.MCP.RpcConstants.INTERNAL_ERROR_MESSAGE,
                            "No schema defined for the requested tool: " + extendedOperation.getUrlPattern());
                }

                PrefixBasedSchemaMappingParser parser = new PrefixBasedSchemaMappingParser();
                RequestResolver requestResolver = new RequestResolver(parser);
                Map<String, Object> arguments = new HashMap<>();
                if (mcpRequest.getParams() != null && mcpRequest.getParams().getArguments() != null) {
                    arguments = mcpRequest.getParams().getArguments();
                } else {
                    if (log.isDebugEnabled()) {
                        log.debug("No parameter arguments found in the MCP request");
                    }
                }

                try {
                    ResolvedRequest resolvedRequest = requestResolver.resolve(schemaDefinition, arguments);

                    //process resource path including query and path params
                    processResource(messageContext, resolvedRequest, backendOperation);

                    //process headers
                    processHeaders(messageContext, resolvedRequest);

                    //process request body
                    SchemaMapping parsedSchemaDefinition = parser.parse(schemaDefinition);
                    processRequestBody(messageContext, resolvedRequest, parsedSchemaDefinition.isHasBody(), parsedSchemaDefinition.getContentType());

                    //set received id to msg context
                    messageContext.setProperty(APIConstants.MCP.RECEIVED_MCP_ID, id);
                } catch (MCPRequestResolverException e) {
                    throw new McpExceptionWithId(id, APIConstants.MCP.RpcConstants.INTERNAL_ERROR_CODE,
                            APIConstants.MCP.RpcConstants.INTERNAL_ERROR_MESSAGE, e.getMessage());
                }
            } else {
                throw new McpExceptionWithId(id, APIConstants.MCP.RpcConstants.INTERNAL_ERROR_CODE,
                        APIConstants.MCP.RpcConstants.INTERNAL_ERROR_MESSAGE, "No matched tool found");
            }
        }
    }

    /**
     * Processes the resource path, query parameters, and path parameters.
     *
     * @param messageContext  message context of the request
     * @param resolvedRequest resolved request object
     * @param backendOperation backend operation object
     * @throws McpException if an error occurs while processing the resource
     */
    private static void processResource(MessageContext messageContext, ResolvedRequest resolvedRequest,
                                        BackendOperation backendOperation) throws McpException {
        //remove fully qualified path
        org.wso2.carbon.apimgt.api.APIConstants.SupportedHTTPVerbs httpMethod = backendOperation.getVerb();
        String target = backendOperation.getTarget();

        StringBuilder resourcePath = new StringBuilder();
        StringBuilder queryString = new StringBuilder();
        resourcePath.append(target);
        Map<String, Object> queryParams = resolvedRequest.getQueryParams();

        if (queryParams != null && !queryParams.isEmpty()) {
            for (Object key : queryParams.keySet()) {
                String paramName = key.toString();
                Object paramValueObj = queryParams.get(paramName);
                String paramValue = paramValueObj != null ? paramValueObj.toString() : "";
                if (!StringUtils.isEmpty(paramValue)) {
                    if (queryString.length() == 0) {
                        queryString.append(paramName).append("=").append(paramValue);
                    } else {
                        queryString.append("&").append(paramName).append("=").append(paramValue);
                    }
                } else {
                    if (log.isDebugEnabled()) {
                        log.debug("Query param " + paramName + " is defined but has no value, hence skipped");
                    }
                }
            }
        }

        if (queryString.length() > 0) {
            resourcePath.append("?").append(queryString);
        }

        Map<String, Object> pathParams = resolvedRequest.getPathParams();
        String resourcePathString = resourcePath.toString();

        if (pathParams != null && !pathParams.isEmpty()) {
            for (Object key : pathParams.keySet()) {
                Object paramValueObj = pathParams.get(key);
                if (paramValueObj == null) {
                    //param value obj cannot be null at this point
                    throw new McpException(APIConstants.MCP.RpcConstants.INVALID_PARAMS_CODE,
                            APIConstants.MCP.RpcConstants.INVALID_PARAMS_MESSAGE,
                            "Required path param " + key + " is not defined");
                }
                String paramValue = paramValueObj.toString();
                resourcePathString = resourcePathString.replace("{" + key + "}", paramValue);
            }
        }

        resourcePath.setLength(0);
        resourcePath.append(resourcePathString);

        org.apache.axis2.context.MessageContext axis2MessageContext =
                ((Axis2MessageContext) messageContext).getAxis2MessageContext();
        axis2MessageContext.setProperty(APIMgtGatewayConstants.REST_URL_POSTFIX, resourcePath.toString());
        axis2MessageContext.setProperty(APIConstants.RESOURCE_METHOD, httpMethod.toString().toUpperCase());
    }

    /**
     * Processes the headers of the request.
     *
     * @param messageContext  message context of the request
     * @param resolvedRequest resolved request object
     */
    public static void processHeaders(MessageContext messageContext, ResolvedRequest resolvedRequest) {
        Map<String, Object> headerParams = resolvedRequest.getHeaderParams();
        if (headerParams != null && !headerParams.isEmpty()) {
            org.apache.axis2.context.MessageContext axis2MessageContext =
                    ((Axis2MessageContext) messageContext).getAxis2MessageContext();
            Map headers = (Map) axis2MessageContext.getProperty(org.apache.axis2.context.MessageContext.TRANSPORT_HEADERS);
            for (Object key : headerParams.keySet()) {
                String paramName = (String) key;
                Object paramValueObj = headerParams.get(paramName);
                if (paramValueObj != null) {
                    String paramValue = paramValueObj.toString();
                    headers.put(paramName, paramValue);
                } else {
                    if (log.isDebugEnabled()) {
                        log.debug("Header param " + paramName + " is defined but has no value, hence skipped");
                    }
                }
            }
        }
    }

    /**
     * Processes the request body of the request.
     *
     * @param messageContext  message context of the request
     * @param resolvedRequest resolved request object
     * @param hasBody         whether the request has a body
     * @param contentType     content type of the request body
     * @throws McpException if an error occurs while processing the request body
     */
    public static void processRequestBody(MessageContext messageContext, ResolvedRequest resolvedRequest,
                                          boolean hasBody, String contentType) throws McpException {

        org.apache.axis2.context.MessageContext axis2MessageContext =
                ((Axis2MessageContext) messageContext).getAxis2MessageContext();

        if (hasBody) {
            JsonObject payload = resolvedRequest.getBody();

            String ct = contentType != null ? contentType : "";
            if (ct.startsWith(APIConstants.APPLICATION_JSON_MEDIA_TYPE)) {
                try {
                    JsonUtil.removeJsonPayload(axis2MessageContext);
                    JsonObject safePayload = (payload != null) ? payload : new JsonObject();
                    JsonUtil.getNewJsonPayload(axis2MessageContext, new Gson().toJson(safePayload), true, true);
                    axis2MessageContext.setProperty(Constants.Configuration.MESSAGE_TYPE,
                            APIConstants.APPLICATION_JSON_MEDIA_TYPE);
                    axis2MessageContext.setProperty(Constants.Configuration.CONTENT_TYPE,
                            APIConstants.APPLICATION_JSON_MEDIA_TYPE);
                } catch (AxisFault e) {
                    throw new McpException(APIConstants.MCP.RpcConstants.INTERNAL_ERROR_CODE,
                            APIConstants.MCP.RpcConstants.INTERNAL_ERROR_MESSAGE,
                            "Failed to process JSON request body: " + e.getMessage());
                }
            } else {
                throw new McpException(APIConstants.MCP.RpcConstants.INTERNAL_ERROR_CODE,
                        APIConstants.MCP.RpcConstants.INTERNAL_ERROR_MESSAGE,
                        "Unsupported content type: " + contentType);
            }
        } else {
            // No requestBody declared for this tool - strip the inbound MCP JSON-RPC envelope
            // instead of relaying it to the backend (RFC 9110: a POST body is optional). An empty
            // JSON object is set, rather than leaving no payload at all, so the outbound message
            // remains well-formed for the JSON message formatter.
            try {
                JsonUtil.removeJsonPayload(axis2MessageContext);
                JsonUtil.getNewJsonPayload(axis2MessageContext, new Gson().toJson(new JsonObject()), true, true);
                axis2MessageContext.setProperty(Constants.Configuration.MESSAGE_TYPE,
                        APIConstants.APPLICATION_JSON_MEDIA_TYPE);
                axis2MessageContext.setProperty(Constants.Configuration.CONTENT_TYPE,
                        APIConstants.APPLICATION_JSON_MEDIA_TYPE);
            } catch (AxisFault e) {
                throw new McpException(APIConstants.MCP.RpcConstants.INTERNAL_ERROR_CODE,
                        APIConstants.MCP.RpcConstants.INTERNAL_ERROR_MESSAGE,
                        "Failed to clear request body: " + e.getMessage());
            }
        }
    }

    /**
     * Throws an error for a missing jsonrpc field.
     *
     * @throws McpException always
     */
    private static void throwMissingJsonRpcError() throws McpException {
        throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing jsonrpc field");
    }

    /**
     * Throws an error for an invalid jsonrpc version.
     *
     * @throws McpException always
     */
    private static void throwMissingIdError() throws McpException {
        throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing id field");
    }

    /**
     * Throws an error for a missing method field.
     *
     * @throws McpException always
     */
    private static void throwMissingMethodError() throws McpException {
        throw new McpException(APIConstants.MCP.RpcConstants.INVALID_REQUEST_CODE,
                APIConstants.MCP.RpcConstants.INVALID_REQUEST_MESSAGE, "Missing method field");
    }

    /**
     * Removes the Content-Encoding header from the transport headers of the message. In the response flow these
     * headers still hold the backend's response headers. An MCP error replaces the body with a plain JSON-RPC
     * payload, so a stale Content-Encoding (e.g. br or zstd) would make clients fail to decode the error.
     *
     * @param messageContext message context of the request
     */
    private static void removeContentEncoding(MessageContext messageContext) {
        org.apache.axis2.context.MessageContext axis2MC =
                ((Axis2MessageContext) messageContext).getAxis2MessageContext();
        Object headers = axis2MC.getProperty(org.apache.axis2.context.MessageContext.TRANSPORT_HEADERS);
        if (headers instanceof Map) {
            ((Map<?, ?>) headers).keySet().removeIf(
                    name -> CONTENT_ENCODING_HEADER.equalsIgnoreCase(String.valueOf(name)));
        }
    }

    /**
     * This method handles failures
     *
     * @param messageContext    message context of the request
     * @param responseDto      payload of the error
     */
    public static void handleMCPFailure(MessageContext messageContext, McpResponseDto responseDto) {
        removeContentEncoding(messageContext);
        org.apache.axis2.context.MessageContext axis2MC =
                ((Axis2MessageContext) messageContext).getAxis2MessageContext();
        discardUnreadPayload(axis2MC);
        messageContext.setProperty("MCP_ID", null);
        messageContext.setProperty(SynapseConstants.ERROR_MESSAGE, responseDto.getResponse());
        messageContext.setProperty("MCP_ERROR_CODE", responseDto.getStatusCode());
        Mediator sequence = messageContext.getSequence(APIConstants.MCP.MCP_FAILURE_HANDLER);
        try {
            if (sequence != null && !sequence.mediate(messageContext)) {
                return;
            }
        } catch (RuntimeException e) {
            // A customised failure sequence must not replace the MCP error with a generic fault
            log.error("Error while mediating the MCP failure handler sequence", e);
        }

        // Fallback in case failure sequence is not defined or failed. It always writes a body, so a leftover
        // "no entity body" flag (for example from an empty backend response) must not make the sender skip it.
        axis2MC.removeProperty(APIConstants.NO_ENTITY_BODY);
        try {
            JsonUtil.removeJsonPayload(axis2MC);
            JsonUtil.getNewJsonPayload(axis2MC, MCPPayloadGenerator.getErrorResponse(null,
                    responseDto.getStatusCode(), "MCP Failure", responseDto.getResponse()), true, true);
            axis2MC.setProperty(Constants.Configuration.MESSAGE_TYPE, APIConstants.APPLICATION_JSON_MEDIA_TYPE);
            axis2MC.setProperty(Constants.Configuration.CONTENT_TYPE, APIConstants.APPLICATION_JSON_MEDIA_TYPE);
        } catch (AxisFault e) {
            log.warn("Failed to set MCP error JSON payload", e);
        }
        Utils.sendFault(messageContext, toHttpStatusCode(responseDto.getStatusCode()));
    }

    /**
     * Drops a backend response body that has not been read yet, because the error response replaces it. Without
     * this, the first mediator in the failure sequence that needs the body would try to build it, and a body that
     * cannot be built (for example a JSON body with an unsupported media type) would replace the MCP error with a
     * generic fault. Draining only the payload pipe leaves the transport headers untouched.
     *
     * @param axis2MC axis2 message context of the message being replaced
     */
    private static void discardUnreadPayload(org.apache.axis2.context.MessageContext axis2MC) {
        if (Boolean.TRUE.equals(axis2MC.getProperty(PassThroughConstants.MESSAGE_BUILDER_INVOKED))) {
            return;
        }
        axis2MC.setProperty(PassThroughConstants.MESSAGE_BUILDER_INVOKED, Boolean.TRUE);
        try {
            RelayUtils.discardMessage(axis2MC);
        } catch (AxisFault | RuntimeException e) {
            log.warn("Failed to discard the unread payload before sending the MCP error", e);
        }
    }

    /**
     * Maps a JSON-RPC error code to a valid HTTP status code, leaving real HTTP codes unchanged.
     *
     * @param errorCode the status code from the {@link McpResponseDto}
     * @return a valid HTTP status code
     */
    private static int toHttpStatusCode(int errorCode) {
        if (errorCode >= 100 && errorCode <= 599) {
            // Already a valid HTTP status code (e.g., 405, 500 set explicitly by McpMediator)
            return errorCode;
        }

        // JSON-RPC server errors -> HTTP 500
        if (errorCode == APIConstants.MCP.RpcConstants.INTERNAL_ERROR_CODE
                || errorCode == APIConstants.MCP.RpcConstants.CONNECTION_CLOSED) {
            return HttpStatus.SC_INTERNAL_SERVER_ERROR;
        }

        // JSON-RPC client errors (parse error, invalid request, method not found,
        // invalid params) -> HTTP 400
        return HttpStatus.SC_BAD_REQUEST;
    }

    /**
     * Get the Gateway server URL from the supported vhosts of the API, prioritizing the value passed in
     * host header of the request
     *
     * @param hostHeader  Host header of the request
     * @param contextPath Context path of the matched API
     * @return Gateway server URL
     */
    public static String getGatewayServerURL(String hostHeader, String contextPath) {
        String serverURL = null;
        String tenantDomain = GatewayUtils.getTenantDomain();
        Map<String, Map<String, API>> tenantAPIMap = DataHolder.getInstance().getTenantAPIMap();
        Map<String, API> contextApiMap = tenantAPIMap.get(tenantDomain);
        if (contextApiMap != null) {
            API api = contextApiMap.get(contextPath);
            if (api == null) {
                if (log.isDebugEnabled()) {
                    log.debug("No matching API found for context: " + contextPath + " in tenant: " + tenantDomain);
                }
                return null;
            }

            List<VHost> gwVhosts = api.getVhosts();
            if (gwVhosts == null || gwVhosts.isEmpty()) {
                    return null;
            }

            if (!StringUtils.isEmpty(hostHeader)) {
                String host = hostHeader.trim();
                // Remove port if present in the host header
                int colonIndex = host.indexOf(':');
                host = (colonIndex > -1) ? host.substring(0, colonIndex) : host;
                for (VHost vHost: gwVhosts) {
                    if (vHost.getHost() != null && vHost.getHost().equalsIgnoreCase(host)) {
                        serverURL = vHost.getHttpsUrl();
                        break;
                    }
                }
            }

            // If server URL is not resolved using host header, pick the first vhost as the resource endpoint
            if (StringUtils.isEmpty(serverURL)) {
                serverURL = gwVhosts.get(0).getHttpsUrl();
            }
        }
        return serverURL;
    }

    /**
     * Determines the appropriate authentication scheme for an MCP request based on the MCP method and other request properties.
     *
     * @param messageContext the message context of the incoming request
     * @param keyValidator   the APIKeyValidator instance to retrieve resource-level authentication scheme if needed
     * @return the determined authentication scheme as a String
     * @throws APISecurityException if an error occurs while determining the authentication scheme
     */
    public static String getResourceAuthenticationSchemeForMCP(MessageContext messageContext,
                                                               APIKeyValidator keyValidator) throws APISecurityException {
        String authenticationScheme;
        String mcpMethod = (String) messageContext.getProperty(APIMgtGatewayConstants.MCP_METHOD);

        boolean isMCPNoAuthRequest = false;
        if (messageContext.getProperty(APIMgtGatewayConstants.MCP_NO_AUTH_REQUEST) != null) {
            isMCPNoAuthRequest = (boolean) messageContext.getProperty(APIMgtGatewayConstants.MCP_NO_AUTH_REQUEST);
        }

        if (isMCPGetRequest(messageContext) || isMCPNoAuthRequest) {
            authenticationScheme = APIConstants.AUTH_NO_AUTHENTICATION;
        } else if (APIConstants.MCP.METHOD_TOOL_CALL.equals(mcpMethod)) {
            // tools/call: use resource-level authentication scheme
            authenticationScheme = keyValidator.getResourceAuthenticationScheme(messageContext);
        } else {
            // other MCP methods: enforce application or user level token
            authenticationScheme = APIConstants.AUTH_APPLICATION_OR_USER_LEVEL_TOKEN;
        }
        return authenticationScheme;
    }

    /**
     * Checks if the incoming MCP request is a GET request
     *
     * @param messageContext the message context of the incoming request
     * @return true if it's a GET request for fetching resource details, false otherwise
     */
    public static boolean isMCPGetRequest(MessageContext messageContext) {
        String path = (String) messageContext.getProperty(APIMgtGatewayConstants.API_ELECTED_RESOURCE);
        String httpMethod = (String) messageContext.getProperty(APIMgtGatewayConstants.HTTP_METHOD);
        return (APIConstants.MCP.MCP_RESOURCES_MCP.equals(path) && APIConstants.HTTP_GET.equalsIgnoreCase(httpMethod));
    }


}
