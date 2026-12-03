/*
 * Copyright (c) 2021, WSO2 Inc. (http://www.wso2.org) All Rights Reserved.
 *
 * WSO2 Inc. licenses this file to you under the Apache License,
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

package org.wso2.carbon.apimgt.api;

/**
 * This class contains common constants for APIs.
 */
public class APIConstants {
    public static final String GATEWAY_ENV_TYPE_HYBRID = "hybrid";
    public static final String GATEWAY_ENV_TYPE_PRODUCTION = "production";
    public static final String GATEWAY_ENV_TYPE_SANDBOX = "sandbox";

    public static final String HTTPS_PROTOCOL_URL_PREFIX = "https://";
    public static final String HTTP_PROTOCOL_URL_PREFIX = "http://";

    public static final String WS_PROTOCOL_URL_PREFIX = "ws://";
    public static final String WSS_PROTOCOL_URL_PREFIX = "wss://";

    public static final String EMAIL_DOMAIN_SEPARATOR = "@";
    public static final String EMAIL_DOMAIN_SEPARATOR_REPLACEMENT = "-AT-";
    public static final String DEFAULT_KEY_MANAGER_HOST = "https://localhost:9443";

    public static final String ENDPOINT_SECURITY_TYPE = "type";
    public static final String ENDPOINT_SECURITY_TYPE_BASIC = "BASIC";
    public static final String ENDPOINT_SECURITY_TYPE_DIGEST = "DIGEST";
    public static final String ENDPOINT_SECURITY_TYPE_OAUTH = "oauth";
    public static final String ENDPOINT_SECURITY = "endpoint_security";
    public static final String ENDPOINT_SECURITY_PRODUCTION = "production";
    public static final String ENDPOINT_SECURITY_SANDBOX = "sandbox";
    public static final String ENDPOINT_CONFIG_SESSION_TIMEOUT = "sessionTimeOut";
    public static final String API_PUBLISHER = "APIPublisher.";
    public static final String API_PUBLISHER_IMPORT_DEFINITION_FILE_SIZE_LIMIT = API_PUBLISHER + "ImportDefinitionFileSizeLimit.";
    public static final String API_PUBLISHER_IMPORT_OAS_FILE_SIZE_LIMIT = API_PUBLISHER_IMPORT_DEFINITION_FILE_SIZE_LIMIT + "OAS";
    public static final String API_PUBLISHER_IMPORT_OAS_FILE_SIZE_LIMIT_DEFAULT_MB = "10";
    public static final String API_PUBLISHER_IMPORT_ASYNC_FILE_SIZE_LIMIT = API_PUBLISHER_IMPORT_DEFINITION_FILE_SIZE_LIMIT + "ASYNC";
    public static final String API_PUBLISHER_IMPORT_ASYNC_FILE_SIZE_LIMIT_DEFAULT_MB = "10";
    public static final String API_PUBLISHER_IMPORT_WSDL_FILE_SIZE_LIMIT = API_PUBLISHER_IMPORT_DEFINITION_FILE_SIZE_LIMIT + "WSDL";
    public static final String API_PUBLISHER_IMPORT_WSDL_FILE_SIZE_LIMIT_DEFAULT_MB = "10";
    public static final String API_PUBLISHER_IMPORT_GRAPHQL_FILE_SIZE_LIMIT = API_PUBLISHER_IMPORT_DEFINITION_FILE_SIZE_LIMIT + "GRAPHQL";
    public static final String API_PUBLISHER_IMPORT_GRAPHQL_FILE_SIZE_LIMIT_DEFAULT_MB = "10";
    public static final String API_PUBLISHER_IMPORT_MCP_FILE_SIZE_LIMIT = API_PUBLISHER_IMPORT_DEFINITION_FILE_SIZE_LIMIT + "MCP";
    public static final String API_PUBLISHER_IMPORT_MCP_FILE_SIZE_LIMIT_DEFAULT_MB = "10";
    public static final String ENDPOINT_SECURITY_TYPE_AWS = "aws";
    public static final String ENDPOINT_SECURITY_TYPE_GCP = "gcp";
    public static final String ENDPOINT_SECURITY_TYPE_UMI = "umi";
    public static final String LLM_PROVIDER_SERVICE_AWS_BEDROCK_SERVICE_NAME = "bedrock";

    public enum SupportedHTTPVerbs {
        GET,
        POST,
        PUT,
        DELETE,
        PATCH,
        HEAD,
        OPTIONS,
        TOOL;

        /**
         * Returns the SupportedHTTPVerbs enum constant corresponding to the given HTTP method string.
         *
         * @param method The HTTP method string (e.g., "GET", "POST").
         * @return The corresponding SupportedHTTPVerbs enum constant.
         * @throws IllegalArgumentException If the method does not match any of the enum constants.
         */
        public static SupportedHTTPVerbs fromValue(String method) {

            for (SupportedHTTPVerbs verb : values()) {
                if (verb.name().equalsIgnoreCase(method)) {
                    return verb;
                }
            }
            throw new IllegalArgumentException("Invalid HTTP verb: " + method);
        }
    }


    public static class AIAPIConstants {
        public static final String API_KEY_AUTHENTICATION_TYPE = "apikey";
        public static final String API_KEY_HEADER_ENABLED = "headerEnabled";
        public static final String API_KEY_QUERY_PARAMETER_ENABLED = "queryParameterEnabled";
        public static final String API_KEY_HEADER_NAME = "headerName";
        public static final String API_KEY_QUERY_PARAMETER_NAME = "queryParameterName";
        public static final String AWS_AUTHENTICATION_TYPE = "aws";
        public static final String AWS_AUTHENTICATION_ACCESS_KEY_ID = "accessKey";
        public static final String AWS_AUTHENTICATION_SECRET_KEY = "secretKey";
        public static final String AWS_AUTHENTICATION_REGION = "region";
        public static final String AWS_AUTHENTICATION_SERVICE_NAME = "service";
        public static final String AI_API_SUB_TYPE = "AIAPI";
        public static final int MILLISECONDS_IN_SECOND = 1000;
        public static final String LLM_PROVIDERS = "llmProviders";
        public static final String API_KEY_IDENTIFIER_TYPE_HEADER = "HEADER";
        public static final String API_KEY_IDENTIFIER_TYPE_QUERY_PARAMETER = "QUERY_PARAMETER";
        public static final String AI_API_REQUEST_METADATA = "AI_API_REQUEST_METADATA";
        public static final String AI_API_RESPONSE_METADATA = "AI_API_RESPONSE_METADATA";
        public static final String INPUT_SOURCE_PAYLOAD = "payload";
        public static final String INPUT_SOURCE_HEADER = "header";
        public static final String CONNECTOR_TYPE = "connectorType";
        public static final String ID = "id";
        public static final String NAME = "name";
        public static final String API_VERSION = "apiVersion";
        public static final String LLM_CONFIGS_ENDPOINT = "/llm-providers";
        public static final String CONFIGURATIONS = "configurations";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_NAME = "AzureOpenAI";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_VERSION = "1.0.0";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_VERSION_V2 = "2.0.0";
        public static final String LLM_PROVIDER_SERVICE_AWS_BEDROCK_VERSION = "1.0.0";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_CONNECTOR = "azureOpenAi_1.0.0";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_CONNECTOR_V2 = "azureOpenAi_2.0.0";
        public static final String LLM_PROVIDER_SERVICE_AWS_BEDROCK_CONNECTOR = "awsBedrock_1.0.0";
        public static final String LLM_PROVIDER_SERVICE_AWS_BEDROCK_NAME = "AWSBedrock";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_KEY = "api-key";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_API_DEFINITION_FILE_NAME = "azure_api.yaml";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_API_DEFINITION_FILE_NAME_V2 = "azure_openai_api_v2.yaml";
        public static final String LLM_PROVIDER_SERVICE_AZURE_OPENAI_DESCRIPTION = "Azure OpenAI service";
        public static final String LLM_PROVIDER_SERVICE_AWS_BEDROCK_DESCRIPTION = "AWS Bedrock service";
        public static final String LLM_PROVIDER_SERVICE_OPENAI_NAME = "OpenAI";
        public static final String LLM_PROVIDER_SERVICE_OPENAI_VERSION = "2.0.0";
        public static final String LLM_PROVIDER_SERVICE_OPENAI_CONNECTOR = "openAi_2.0.0";
        public static final String LLM_PROVIDER_SERVICE_OPENAI_KEY = "Authorization";
        public static final String LLM_PROVIDER_SERVICE_OPENAI_API_DEFINITION_FILE_NAME = "openai_api.yaml";
        public static final String LLM_PROVIDER_SERVICE_OPENAI_DESCRIPTION = "OpenAI service";
        public static final String LLM_PROVIDER_SERVICE_MISTRALAI_NAME = "MistralAI";
        public static final String LLM_PROVIDER_SERVICE_MISTRALAI_VERSION = "1.0.0";
        public static final String LLM_PROVIDER_SERVICE_MISTRALAI_CONNECTOR = "mistralAi_1.0.0";
        public static final String LLM_PROVIDER_SERVICE_MISTRALAI_KEY = "Authorization";
        public static final String LLM_PROVIDER_SERVICE_MISTRALAI_API_DEFINITION_FILE_NAME = "mistral_api.yaml";
        public static final String LLM_PROVIDER_SERVICE_MISTRALAI_DESCRIPTION = "Mistral AI service";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_CLAUDE_NAME = "Anthropic";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_CLAUDE_VERSION = "1.0.0";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_CLAUDE_CONNECTOR = "anthropic_1.0.0";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_CLAUDE_KEY = "x-api-key";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_CLAUDE_API_DEFINITION_FILE_NAME = "anthropic_api.yaml";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_CLAUDE_DESCRIPTION = "Anthropic Claude LLM Service";
        public static final String LLM_PROVIDER_SERVICE_AZURE_AI_FOUNDRY_NAME = "AzureAIFoundry";
        public static final String LLM_PROVIDER_SERVICE_AZURE_AI_FOUNDRY_VERSION = "1.0.0";
        public static final String LLM_PROVIDER_SERVICE_AZURE_AI_FOUNDRY_CONNECTOR = "azureAiFoundry_1.0.0";
        public static final String LLM_PROVIDER_SERVICE_AZURE_AI_FOUNDRY_DESCRIPTION = "Azure AI Foundry service";
        public static final String LLM_PROVIDER_SERVICE_AZURE_AI_FOUNDRY_API_DEFINITION_FILE_NAME = "azure_ai_foundry_api.yaml";
        public static final String LLM_PROVIDER_SERVICE_AZURE_AI_FOUNDRY_KEY = "api-key";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_NAME = "Gemini";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_VERSION = "1.0.0";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_VERSION_V1_1_0 = "1.1.0";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_CONNECTOR = "gemini_1.0.0";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_CONNECTOR_V1_1_0 = "gemini_1.1.0";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_DESCRIPTION = "Gemini service";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_API_DEFINITION_FILE_NAME = "gemini_api.yaml";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_API_DEFINITION_FILE_NAME_V1_1_0 = "gemini_api_v1.1.0.yaml";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_KEY = "X-goog-api-key";
        public static final String LLM_PROVIDER_SERVICE_METADATA_REQUEST_MODEL = "requestModel";
        public static final String LLM_PROVIDER_SERVICE_METADATA_RESPONSE_MODEL = "responseModel";
        public static final String LLM_PROVIDER_SERVICE_METADATA_MODEL = "model";
        public static final String LLM_PROVIDER_SERVICE_METADATA_PROMPT_TOKEN_COUNT = "promptTokenCount";
        public static final String LLM_PROVIDER_SERVICE_METADATA_COMPLETION_TOKEN_COUNT = "completionTokenCount";
        public static final String LLM_PROVIDER_SERVICE_METADATA_TOTAL_TOKEN_COUNT = "totalTokenCount";
        public static final String LLM_PROVIDER_SERVICE_METADATA_REMAINING_TOKEN_COUNT = "remainingTokenCount";
        public static final String LLM_PROVIDER_SERVICE_METADATA_CACHE_READ_TOKEN_COUNT = "cacheReadInputTokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_CACHE_WRITE_TOKEN_COUNT = "cacheWriteInputTokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_CACHE_WRITE_5M_TOKEN_COUNT =
                "cacheWrite5mInputTokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_CACHE_WRITE_1H_TOKEN_COUNT =
                "cacheWrite1hInputTokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_REASONING_TOKEN_COUNT = "reasoningTokens";

        // Marks an LLMProviderMetadata entry as a token-usage counter published to analytics (see
        // LLMProviderMetadata#analyticsCategory).
        public static final String ANALYTICS_CATEGORY_TOKEN_USAGE = "TOKEN_USAGE";
        public static final String LLM_PROVIDER_SERVICE_METADATA_TOOL_USE_PROMPT_TOKEN_COUNT =
                "toolUsePromptTokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_MODEL = "$.model";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_PROMPT_TOKEN_COUNT = "$.usage" +
                ".prompt_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_INPUT_TOKEN = "$.usage" +
                ".input_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_OUTPUT_TOKEN = "$.usage" +
                ".output_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_ANTHROPIC_REMAINING_TOKEN_COUNT = "anthropic-ratelimit-tokens-remaining";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_COMPLETION_TOKEN_COUNT = "$.usage" +
                ".completion_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_TOTAL_TOKEN_COUNT = "$.usage.total_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_REMAINING_TOKEN_COUNT = "x-ratelimit-remaining-tokens";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_REQUEST_METADATA_IDENTIFIER_MODEL =
                "(?<=models/)[a-zA-Z0-9.\\-]+";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_METADATA_IDENTIFIER_PROMPT_TOKEN_COUNT =
                "$.usageMetadata.promptTokenCount";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_METADATA_IDENTIFIER_CANDIDATES_TOKEN_COUNT =
                "$.usageMetadata.candidatesTokenCount";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_METADATA_IDENTIFIER_TOTAL_TOKEN_COUNT =
                "$.usageMetadata.totalTokenCount";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_RESPONSE_METADATA_IDENTIFIER_MODEL =
                "$.modelVersion";

        // Google Vertex AI - shared. Vertex fronts multiple publishers (Google, Anthropic, ...) behind a
        // single OAuth2 (gcp) auth scheme. The project/location/publisher portion is baked into the backend
        // endpoint URL (so consumers never see it); the gateway resource path is just "/{model}:{operation}".
        // This regex extracts the model as the path segment immediately preceding the ":<operation>" custom
        // method, for every publisher. Token-usage JSONPaths differ per publisher, hence the separate
        // provider services below.
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_VERSION = "1.0.0";
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_SCOPE =
                "https://www.googleapis.com/auth/cloud-platform";
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_METADATA_IDENTIFIER_MODEL =
                "[a-zA-Z0-9.@\\-]+(?=:[a-zA-Z])";
        // Max characters per secure-vault chunk of the GCP service-account key. The key is base64-encoded
        // (ASCII, 1 byte/char) before chunking, so a chunk's plaintext is <= this many bytes - under the
        // RSA-2048 secure-vault block limit (~214 B) and, once encrypted+base64'd, under
        // REG_PROPERTY.REG_VALUE (VARCHAR(1000)).
        public static final int GCP_SERVICE_ACCOUNT_KEY_VAULT_CHUNK_LENGTH = 180;

        // Google Vertex AI - Gemini (publishers/google, :generateContent, usageMetadata.* token counts)
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_GEMINI_NAME = "VertexAI-Gemini";
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_GEMINI_CONNECTOR = "vertexAiGemini_1.0.0";
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_GEMINI_DESCRIPTION =
                "Google Vertex AI - Gemini service";
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_GEMINI_API_DEFINITION_FILE_NAME =
                "vertex_ai_gemini_api.yaml";

        // Google Vertex AI - Anthropic Claude (publishers/anthropic, :rawPredict, usage.input/output_tokens)
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_ANTHROPIC_NAME = "VertexAI-Anthropic";
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_ANTHROPIC_CONNECTOR = "vertexAiAnthropic_1.0.0";
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_ANTHROPIC_DESCRIPTION =
                "Google Vertex AI - Anthropic Claude service";
        public static final String LLM_PROVIDER_SERVICE_VERTEX_AI_ANTHROPIC_API_DEFINITION_FILE_NAME =
                "vertex_ai_anthropic_api.yaml";

        // GCP endpoint-security parameter keys (service-account key supplied per-API as endpoint security)
        public static final String GCP_SERVICE_ACCOUNT_KEY = "serviceAccountKey";

        public static final String LLM_PROVIDER_SERVICE_DEFAULT = "default";
        public static final String LLM_PROVIDER_DEPRECATED = "deprecated";
        public static final String NULL = "null";
        public static final String LLM_PROVIDER = "LLM_PROVIDER";
        public static final String LLM_PROVIDER_TENANT_ALL = "ALL";

        public static final String TRAFFIC_FLOW_DIRECTION_IN = "IN";
        public static final String TRAFFIC_FLOW_DIRECTION_OUT = "OUT";
        public static final String API_LLM_ENDPOINT = "_API_LLMEndpoint_";
        // New generic property name for passing target model configurations between mediators.
        public static final String TARGET_MODEL_CONFIGS = "TARGET_MODEL_CONFIGS";
        // Backward compatible constant name. New code should use TARGET_MODEL_CONFIGS.
        public static final String ROUND_ROBIN_CONFIGS = "ROUND_ROBIN_CONFIGS";
        public static final String INTELLIGENT_MODEL_ROUTING_CONFIGS = "INTELLIGENT_MODEL_ROUTING_CONFIGS";
        public static final String SEMANTIC_ROUTING_CONFIGS = "SEMANTIC_ROUTING_CONFIGS";
        public static final String FAILOVER_CONFIGS = "FAILOVER_CONFIGS";
        public static final String TARGET_MODEL_ENDPOINT = "TARGET_MODEL_ENDPOINT";
        public static final String TARGET_ENDPOINT = "TARGET_ENDPOINT";
        public static final String FAILOVER_TARGET_MODEL_ENDPOINT = "FAILOVER_TARGET_MODEL_ENDPOINT";
        public static final String FAILOVER_CONFIG_MAP = "FAILOVER_CONFIG_MAP";
        public static final String SUSPEND_DURATION = "SUSPEND_DURATION";
        public static final String FAILOVER_ENDPOINTS = "FAILOVER_ENDPOINTS";
        public static final String REJECT_ENDPOINT = "REJECT";
        public static final String DEFAULT_ENDPOINT = "DEFAULT";
        public static final String EXIT_ENDPOINT = "EXIT";
        public static final String REQUEST_PAYLOAD = "REQUEST_PAYLOAD";
        public static final String REQUEST_HEADERS = "REQUEST_HEADERS";
        public static final String REQUEST_HTTP_METHOD = "REQUEST_HTTP_METHOD";
        public static final String REQUEST_REST_URL_POSTFIX = "REQUEST_REST_URL_POSTFIX";
        public static final String CURRENT_ENDPOINT_INDEX = "CURRENT_ENDPOINT_INDEX";
        public static final String DEFAULT_PRODUCTION_ENDPOINT_NAME = "DEFAULT PRODUCTION ENDPOINT";
        public static final String DEFAULT_SANDBOX_ENDPOINT_NAME = "DEFAULT SANDBOX ENDPOINT";
        public static final String ENDPOINT_SEQUENCE = "_EndpointsSeq";
        public static final String REQUEST_TIMEOUT = "REQUEST_TIMEOUT";
        public static final String TRAFFIC_FLOW_DIRECTION_FAULT = "FAULT";
        public static final String ENDPOINT_FAULT_SEQUENCE = "_EndpointsFaultSeq";
        public static final String MODEL_FAILOVER_POLICY_NAME = "modelFailover";
        public static final String FAULT_FAILOVER_ACTION = "AI_FAULT_FAILOVER_ACTION";
        public static final String FAULT_FAILOVER_ACTION_RETRY = "RETRY";
        public static final String FAULT_FAILOVER_ACTION_DELEGATE = "DELEGATE";
        public static final String FAILOVER_REQUEST_TIMEOUT = "FAILOVER_REQUEST_TIMEOUT";
        public static final String LLM_CALL_SENT = "LLM_CALL_SENT";
        public static final String LLM_CALL_SENT_FALSE = "false";
        public static final String HTTP_PROTOCOL_TYPE = "HTTP";
        public static final String LLM_PROVIDER_SERVICE_AWSBEDROCK_OPENAI_API_DEFINITION_FILE_NAME =
                "aws_bedrock_api.yaml";
        public static final String INPUT_SOURCE_PATH = "pathParams";
        public static final String LLM_PROVIDER_SERVICE_AWS_BEDROCK_METADATA_IDENTIFIER_MODEL =
                "(?<=model/)[a-zA-Z0-9.:-]+(?=/)";
        public static final String LLM_PROVIDER_SERVICE_AWS_METADATA_IDENTIFIER_PROMPT_TOKEN_COUNT =
                "$.usage.inputTokens";
        public static final String LLM_PROVIDER_SERVICE_AWS_METADATA_IDENTIFIER_COMPLETION_TOKEN_COUNT =
                "$.usage.outputTokens";
        public static final String LLM_PROVIDER_SERVICE_AWS_METADATA_IDENTIFIER_TOTAL_TOKEN_COUNT =
                "$.usage.totalTokens";
        public static final String LLM_PROVIDER_SERVICE_AWS_METADATA_IDENTIFIER_CACHE_READ_TOKEN_COUNT =
                "$.usage.cacheReadInputTokens";
        public static final String LLM_PROVIDER_SERVICE_AWS_METADATA_IDENTIFIER_CACHE_WRITE_TOKEN_COUNT =
                "$.usage.cacheWriteInputTokens";

        // Cache / reasoning usage identifiers - OpenAI-compatible responses (OpenAI, Azure OpenAI, Azure AI
        // Foundry, Mistral). cached_tokens is a subset of prompt_tokens; reasoning_tokens is a subset of
        // completion_tokens.
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_CACHE_READ_TOKEN_COUNT =
                "$.usage.prompt_tokens_details.cached_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_CACHE_WRITE_TOKEN_COUNT =
                "$.usage.prompt_tokens_details.cache_write_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_REASONING_TOKEN_COUNT =
                "$.usage.completion_tokens_details.reasoning_tokens";

        // Cache / reasoning usage identifiers - OpenAI Responses API shape (Azure OpenAI v2). cached_tokens is a
        // subset of input_tokens; reasoning_tokens is a subset of output_tokens.
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_RESPONSES_CACHE_READ_TOKEN_COUNT =
                "$.usage.input_tokens_details.cached_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_RESPONSES_REASONING_TOKEN_COUNT =
                "$.usage.output_tokens_details.reasoning_tokens";
        public static final String LLM_PROVIDER_SERVICE_METADATA_IDENTIFIER_RESPONSES_CACHE_WRITE_TOKEN_COUNT =
                "$.usage.input_tokens_details.cache_write_tokens";

        // Cache / reasoning usage identifiers - Anthropic Messages responses (Anthropic, Vertex AI Anthropic).
        // input_tokens excludes cache read/creation tokens; they are reported separately.
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_IDENTIFIER_CACHE_READ_TOKEN_COUNT =
                "$.usage.cache_read_input_tokens";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_IDENTIFIER_CACHE_WRITE_TOKEN_COUNT =
                "$.usage.cache_creation_input_tokens";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_IDENTIFIER_CACHE_WRITE_5M_TOKEN_COUNT =
                "$.usage.cache_creation.ephemeral_5m_input_tokens";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_IDENTIFIER_CACHE_WRITE_1H_TOKEN_COUNT =
                "$.usage.cache_creation.ephemeral_1h_input_tokens";
        public static final String LLM_PROVIDER_SERVICE_ANTHROPIC_IDENTIFIER_REASONING_TOKEN_COUNT =
                "$.usage.output_tokens_details.thinking_tokens";

        // Cache / reasoning usage identifiers - Gemini. cachedContentTokenCount is a subset of
        // promptTokenCount; thoughtsTokenCount is NOT included in candidatesTokenCount.
        public static final String LLM_PROVIDER_SERVICE_GEMINI_METADATA_IDENTIFIER_CACHE_READ_TOKEN_COUNT =
                "$.usageMetadata.cachedContentTokenCount";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_METADATA_IDENTIFIER_REASONING_TOKEN_COUNT =
                "$.usageMetadata.thoughtsTokenCount";
        public static final String LLM_PROVIDER_SERVICE_GEMINI_METADATA_IDENTIFIER_TOOL_USE_PROMPT_TOKEN_COUNT =
                "$.usageMetadata.toolUsePromptTokenCount";
        public static final String LLM_MODEL_PROVIDER_AWS_BEDROCK_ANTHROPIC = "Anthropic";
        public static final String LLM_MODEL_PROVIDER_AWS_BEDROCK_DEEPSEEK = "DeepSeek";
        public static final String LLM_MODEL_PROVIDER_AWS_BEDROCK_META = "Meta";
        public static final String LLM_MODEL_PROVIDER_AZURE_FOUNDRY_OPENAI = "OpenAI";
        public static final String LLM_MODEL_PROVIDER_AZURE_FOUNDRY_COHERE = "Cohere";
        public static final String LLM_MODEL_PROVIDER_AZURE_FOUNDRY_XAI = "xAI";
    }

    public static class UnifiedSearchConstants {
        public static final String QUERY_API_TYPE_APIS_PUBLISHER = "type:HTTP type:WS type:SOAPTOREST type:GRAPHQL " +
                "type:SOAP type:SSE type:WEBSUB type:WEBHOOK type:ASYNC";
        public static final String QUERY_API_TYPE_APIS_DEVPORTAL = "type:HTTP type:WS type:SOAPTOREST type:GRAPHQL " +
                "type:SOAP type:SSE type:WEBSUB type:WEBHOOK type:ASYNC type:APIProduct";
        public static final String QUERY_API_TYPE_MCP = "type:MCP";
    }
}
